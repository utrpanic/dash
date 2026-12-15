import ComposableArchitecture
import DashDomain
import Foundation
import Testing
@testable import DashFeature

@Suite struct LiveArrivalsTests {
  private let start = Date(timeIntervalSinceReferenceDate: 1_000)
  private let point = BoardingPoint.theHyundaiSeoul

  private func home(_ offsets: [TimeInterval]) -> CurrentBoardingPointFeature.State {
    var state = CurrentBoardingPointFeature.State()
    state.boardingPoints = [point, .yeongdeungpoStation]
    state.boardingPointSelection = .selected(point.id)
    state.hasLoadedConfiguration = true
    state.lastUpdatedAt = start
    state.upcomingBuses = offsets.map {
      UpcomingBus(
        boardingPoint: point, busStop: .theHyundaiSeoul, busRoute: .route662,
        timeIntervalUntilArrival: $0
      )
    }
    return state
  }

  @Test func keepsThreeVehiclesAndAbsoluteTimesAcrossChanges() throws {
    let snapshot = try #require(LiveArrivals(home: home([420, 180, 0, 30.5, 120])))
    let content = snapshot.content
    #expect(content.updatedAt == start)
    #expect(content.arrivals.map(\.id) == [0, 1, 2])
    #expect(content.arrivals.map(\.routeNumber) == ["662", "662", "662"])
    #expect(content.arrivals.map(\.arrivalAt) == [30.5, 120, 180].map { start.addingTimeInterval($0) })
    #expect(content.expiresAt == start.addingTimeInterval(180))
    #expect(snapshot.transitions == [30.5, 60.001, 120, 120.001].map { start.addingTimeInterval($0) })
    #expect(snapshot.state(at: start).asOf == nil)
    let resumed = snapshot.state(at: start.addingTimeInterval(125))
    #expect(resumed.asOf == start.addingTimeInterval(120.001))
    #expect(resumed.arrivals == content.arrivals)
    #expect(resumed.expiresAt == content.expiresAt)
  }

  @Test func expiresAtTenMinutesOrFinalArrivalAndDeduplicatesTransitions() throws {
    let snapshot = try #require(LiveArrivals(home: home([80, 80, 1_000])))
    #expect(snapshot.content.expiresAt == start.addingTimeInterval(600))
    #expect(snapshot.transitions == [20.001, 80].map { start.addingTimeInterval($0) })
    let single = try #require(LiveArrivals(home: home([18])))
    #expect(single.transitions.isEmpty)
    #expect(single.content.expiresAt == start.addingTimeInterval(18))
  }

  @Test func removesEachVehicleAtItsDeadlineWithoutBackfilling() throws {
    let snapshot = try #require(LiveArrivals(home: home([15.5, 60, 90, 120])))
    let content = snapshot.content
    let before = content.remainingArrivals(at: start.addingTimeInterval(15.499))
    #expect(before.map(\.id) == [0, 1, 2])
    let two = content.remainingArrivals(at: start.addingTimeInterval(15.5))
    #expect(two.first?.id == 1)
    #expect(two.dropFirst().map(\.id) == [2])
    let single = content.remainingArrivals(at: start.addingTimeInterval(60))
    #expect(single.first?.id == 2)
    #expect(single.dropFirst().isEmpty)
    #expect(content.remainingArrivals(at: start.addingTimeInterval(90)).isEmpty)
    #expect(content.remainingArrivals(at: start.addingTimeInterval(91)).isEmpty)
    #expect(content.arrivals.map(\.id) == [0, 1, 2])
  }

  @Test func simultaneousArrivalsLeaveTogetherAndExpiredSessionsStayEmpty() throws {
    let snapshot = try #require(LiveArrivals(home: home([45, 45, 900])))
    let boundary = start.addingTimeInterval(45)
    let content = snapshot.state(at: boundary)
    #expect(content.remainingArrivals(at: boundary).map(\.id) == [2])
    #expect(content.remainingArrivals(at: start).map(\.id) == [2])
    #expect(content.remainingArrivals(at: boundary, isStale: true).isEmpty)
    #expect(content.remainingArrivals(at: start.addingTimeInterval(599.999)).count == 1)
    #expect(content.remainingArrivals(at: start.addingTimeInterval(600)).isEmpty)
    let tied = try #require(LiveArrivals(home: home([45, 45])))
    #expect(tied.content.remainingArrivals(at: boundary).isEmpty)
  }

  @Test func followingVehicleSwitchesToSoonJustBelowOneMinute() throws {
    let snapshot = try #require(LiveArrivals(home: home([30, 70])))
    let arrival = snapshot.content.arrivals[1].arrivalAt
    #expect(snapshot.state(at: arrival.addingTimeInterval(-60)).asOf == nil)
    let threshold = arrival.addingTimeInterval(-59.999)
    #expect(snapshot.state(at: threshold).asOf == threshold)
    #expect(snapshot.state(at: arrival.addingTimeInterval(-59.001)).asOf == threshold)
  }

  @Test func onlyMostRecentlyActiveWindowMayChangeTheCard() throws {
    var windows = LiveArrivalsWindows()
    let first = UUID()
    let second = UUID()
    let old = try #require(LiveArrivals(home: home([30])))
    let fresh = try #require(LiveArrivals(home: home([60])))
    let firstOwner = windows.setActive(true, id: first, snapshot: old)
    #expect(firstOwner?.id == first)
    let secondOwner = windows.setActive(true, id: second, snapshot: old)
    #expect(secondOwner?.id == second)
    let olderChanged = windows.update(id: first, snapshot: fresh)
    #expect(!olderChanged)
    let ownerChanged = windows.update(id: second, snapshot: nil)
    #expect(ownerChanged)
    let restored = windows.setActive(false, id: second, snapshot: nil)
    #expect(restored == LiveArrivalsWindows.Window(id: first, snapshot: fresh))
    let background = windows.setActive(false, id: first, snapshot: fresh)
    #expect(background == nil)
    let staleChanged = windows.update(id: second, snapshot: nil)
    #expect(!staleChanged)
    let latestChanged = windows.update(id: first, snapshot: fresh)
    #expect(latestChanged)
  }

  @Test func excludesInvalidOrMismatchedResultsAndPreservesExistingFetchWhileRefreshing() {
    #expect(LiveArrivals(home: home([])) == nil)
    #expect(LiveArrivals(home: home([.nan, .infinity, -1, 0])) == nil)
    var state = home([20])
    let snapshot = LiveArrivals(home: state)
    state.isLoadingUpcomingBuses = true
    #expect(LiveArrivals(home: state) == snapshot)
    state.upcomingBusesErrorMessage = "실패"
    #expect(LiveArrivals(home: state) == nil)
    state.upcomingBusesErrorMessage = nil
    state.boardingPointSelection = .selected(BoardingPoint.yeongdeungpoStation.id)
    #expect(LiveArrivals(home: state) == nil)
  }

  @Test func onlyAcceptsSingleBoardingPointLinks() {
    let attributes = LiveArrivalsAttributes(boardingPointID: "A/B & C", boardingPointName: "집")
    #expect(LiveArrivalsAttributes.pointID(from: attributes.url) == attributes.boardingPointID)
    for invalid in [
      "https://live-arrivals?point=one",
      "dash-utrpanic://other?point=one",
      "dash-utrpanic://live-arrivals?point=",
      "dash-utrpanic://live-arrivals?point=one&point=two"
    ] {
      #expect(LiveArrivalsAttributes.pointID(from: URL(string: invalid)!) == nil)
    }
  }

  @MainActor
  @Test func coldLaunchDefersSelectionUntilConfigurationAndSkipsLocation() {
    let feature = CurrentBoardingPointFeature()
    var state = CurrentBoardingPointFeature.State()
    state.isLoadingConfiguration = true
    _ = feature.reduce(into: &state, action: .liveArrivalsOpened(point.id))
    #expect(state.pendingLiveArrivalsPointID == point.id)
    let configuration = BoardingPointConfiguration(
      boardingPoints: [point, .yeongdeungpoStation],
      currentBoardingPointID: BoardingPoint.yeongdeungpoStation.id
    )
    _ = feature.reduce(into: &state, action: .configurationLoadResponse(.success(configuration)))
    #expect(state.pendingLiveArrivalsPointID == nil)
    #expect(state.selectedBoardingPointID == point.id)
    #expect(state.configurationSaveInFlight?.currentBoardingPointID == point.id)
    #expect(state.hasRequestedInitialLocation)
    _ = feature.reduce(into: &state, action: .task)
    #expect(!state.isRequestingUserLocation)
  }

  @MainActor
  @Test func warmLaunchIgnoresDeletedPointsAndRejectsLateLocation() {
    let feature = CurrentBoardingPointFeature()
    var state = home([90])
    state.isRequestingUserLocation = true
    let original = state
    _ = feature.reduce(into: &state, action: .liveArrivalsOpened("deleted"))
    #expect(state == original)
    let target = BoardingPoint.yeongdeungpoStation
    _ = feature.reduce(into: &state, action: .liveArrivalsOpened(target.id))
    #expect(state.selectedBoardingPointID == target.id)
    #expect(state.upcomingBuses.isEmpty)
    #expect(!state.isRequestingUserLocation)
    let selected = state
    _ = feature.reduce(into: &state, action: .userLocationResponse(.success(
      UserLocation(latitude: point.centerLatitude!, longitude: point.centerLongitude!)
    )))
    #expect(state == selected)
  }
}
