import ActivityKit
import DashDomain
import Foundation

struct LiveArrivals: Equatable, Sendable {
  let attributes: LiveArrivalsAttributes
  let content: LiveArrivalsAttributes.ContentState

  init?(home: CurrentBoardingPointFeature.State) {
    guard let id = home.selectedBoardingPointID,
          let point = home.boardingPoints.first(where: { $0.id == id }),
          let updatedAt = home.lastUpdatedAt, home.upcomingBusesErrorMessage == nil
    else { return nil }
    let arrivals = home.upcomingBuses.filter {
      $0.boardingPoint == point && $0.timeIntervalUntilArrival.isFinite && $0.timeIntervalUntilArrival > 0
    }.sortedByArrival.prefix(3).enumerated().map { index, bus in
      LiveArrivalsAttributes.Arrival(
        id: index,
        routeNumber: bus.busRoute.number,
        arrivalAt: updatedAt.addingTimeInterval(bus.timeIntervalUntilArrival)
      )
    }
    guard let last = arrivals.last else { return nil }
    attributes = LiveArrivalsAttributes(boardingPointID: id, boardingPointName: point.name)
    content = LiveArrivalsAttributes.ContentState(
      updatedAt: updatedAt,
      expiresAt: min(updatedAt.addingTimeInterval(600), last.arrivalAt),
      arrivals: arrivals
    )
  }

  // Only transitions that change the layout need an update. WidgetKit renders
  // the countdown between them. Duplicate predictions share one transition.
  var transitions: [Date] {
    let arrivals = content.arrivals.map(\.arrivalAt)
    let soon = arrivals.dropFirst().map { $0.addingTimeInterval(-59.999) }
    return Set(arrivals + soon).filter { $0 > content.updatedAt && $0 < content.expiresAt }.sorted()
  }

  func state(at now: Date) -> LiveArrivalsAttributes.ContentState {
    var state = content
    state.asOf = transitions.last { $0 <= now }
    return state
  }
}

// Only activation changes ownership. A delayed response from an older visible
// window may update its own snapshot but must not replace the current card.
struct LiveArrivalsWindows {
  struct Window: Equatable {
    let id: UUID
    var snapshot: LiveArrivals?
  }

  private var active: [Window] = []
  private var lastActiveID: UUID?

  mutating func setActive(_ isActive: Bool, id: UUID, snapshot: LiveArrivals?) -> Window? {
    let wasOwner = active.last?.id == id
    active.removeAll { $0.id == id }
    if isActive {
      active.append(Window(id: id, snapshot: snapshot))
    } else if !wasOwner {
      return nil
    }
    // With all windows backgrounded the last card keeps its existing schedule.
    lastActiveID = active.last?.id ?? id
    return active.last
  }

  mutating func update(id: UUID, snapshot: LiveArrivals?) -> Bool {
    if let index = active.firstIndex(where: { $0.id == id }) {
      active[index].snapshot = snapshot
    }
    return id == lastActiveID
  }
}

// ActivityKit can suspend our process. staleDate is authoritative even if the
// app cannot end a session until the next foreground transition.
@MainActor
final class LiveArrivalsController {
  static let shared = LiveArrivalsController()
  private init() {}

  private var windows = LiveArrivalsWindows()
  private typealias Session = Activity<LiveArrivalsAttributes>
  private var lastPublished: LiveArrivals?
  private var work: Task<Void, Never>?
  private var transitions: Task<Void, Never>?

  func setActive(_ active: Bool, id: UUID, snapshot: LiveArrivals?) {
    if let owner = windows.setActive(active, id: id, snapshot: snapshot) {
      synchronize(owner.snapshot, active: true)
    }
  }

  func update(id: UUID, snapshot: LiveArrivals?, active: Bool) {
    guard windows.update(id: id, snapshot: snapshot) else { return }
    synchronize(snapshot, active: active)
  }

  private func synchronize(_ snapshot: LiveArrivals?, active: Bool) {
    let previous = work
    work?.cancel()
    work = Task { [weak self] in
      await previous?.value
      guard !Task.isCancelled, let self else { return }
      await self.apply(snapshot, active: active)
    }
  }

  // Activity handles are not Sendable. Resolve a fresh handle on the executor
  // that performs each asynchronous ActivityKit operation.
  nonisolated private static func end(id: String) async {
    guard let session = Session.activities.first(where: { $0.id == id }) else { return }
    await session.end(nil, dismissalPolicy: .immediate)
  }

  nonisolated private static func update(id: String, state: LiveArrivalsAttributes.ContentState) async {
    guard let session = Session.activities.first(where: { $0.id == id }) else { return }
    await session.update(ActivityContent(state: state, staleDate: state.expiresAt))
  }

  private func apply(_ snapshot: LiveArrivals?, active: Bool) async {
    transitions?.cancel()
    await transitions?.value
    guard !Task.isCancelled else { return }
    guard let snapshot, snapshot.content.expiresAt > .now,
          ActivityAuthorizationInfo().areActivitiesEnabled else {
      lastPublished = nil
      for session in Session.activities {
        await Self.end(id: session.id)
      }
      return
    }

    let sessions = Session.activities
    let matching = sessions.first {
      $0.attributes == snapshot.attributes && $0.activityState == .active
    }
    for session in sessions where session.id != matching?.id {
      await Self.end(id: session.id)
    }
    guard !Task.isCancelled, snapshot.content.expiresAt > .now else { return }
    let current = snapshot.state(at: .now)
    let content = ActivityContent(state: current, staleDate: current.expiresAt)
    let session: Session
    if let matching {
      session = matching
      if matching.content.state != current {
        await Self.update(id: matching.id, state: current)
      }
    } else {
      // Don't recreate a dismissed activity for the same successful fetch.
      guard active, lastPublished != snapshot else { return }
      do {
        session = try Session.request(attributes: snapshot.attributes, content: content)
      } catch {
        // System limits and authorization changes must never block the home screen.
        return
      }
    }
    lastPublished = snapshot
    transitions = Task {
      var published = current
      for boundary in snapshot.transitions + [current.expiresAt] {
        guard boundary > (published.asOf ?? published.updatedAt) else { continue }
        try? await Task.sleep(for: .seconds(max(0, boundary.timeIntervalSinceNow)))
        guard !Task.isCancelled,
              session.content.state.updatedAt == current.updatedAt else { return }
        let now = Date.now
        if now >= current.expiresAt || boundary == current.expiresAt {
          await Self.end(id: session.id)
          return
        }
        guard session.activityState == .active else { return }
        published = snapshot.state(at: max(now, boundary))
        await Self.update(id: session.id, state: published)
      }
    }
  }
}
