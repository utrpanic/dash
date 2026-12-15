import ActivityKit
import Foundation
import SwiftUI
import WidgetKit

@main
struct DashLiveArrivalsWidget: Widget {
  var body: some WidgetConfiguration {
    ActivityConfiguration(for: LiveArrivalsAttributes.self) { context in
      DashLiveArrivalsCard(state: context.state, isStale: context.isStale)
        .activityBackgroundTint(LivePalette.surface)
        .widgetURL(context.attributes.url)
    } dynamicIsland: { context in
      let snapshot = LiveSnapshot(state: context.state, now: .now, isStale: context.isStale)
      return DynamicIsland {
        DynamicIslandExpandedRegion(.leading) {
          if let active = snapshot.active {
            RouteTitle(route: active.routeNumber)
          } else {
            BusIcon()
          }
        }
        DynamicIslandExpandedRegion(.trailing) {
          if let active = snapshot.active {
            snapshot.timer(for: active)
              .font(.title2.weight(.semibold))
              .foregroundStyle(LivePalette.mint)
              .monospacedDigit()
              .lineLimit(1)
              .minimumScaleFactor(0.65)
          } else {
            Text("종료")
          }
        }
        DynamicIslandExpandedRegion(.bottom) {
          if snapshot.arrivals.count > 1 {
            FollowingArrivals(snapshot: snapshot)
              .environment(\.colorScheme, .dark)
          }
        }
      } compactLeading: {
        if let active = snapshot.active {
          Text("\(active.routeNumber)번")
            .lineLimit(1)
            .minimumScaleFactor(0.65)
        } else {
          BusIcon()
        }
      } compactTrailing: {
        if let active = snapshot.active {
          snapshot.timer(for: active)
            .monospacedDigit()
            .foregroundStyle(LivePalette.mint)
            .fontWeight(.semibold)
            .lineLimit(1)
            .minimumScaleFactor(0.65)
        } else {
          Text("종료")
        }
      } minimal: {
        BusIcon()
      }
      .widgetURL(context.attributes.url)
      .keylineTint(LivePalette.mint)
    }
  }
}

// The extension runs separately from the app and cannot load the feature bundle.
enum LivePalette {
  static let mint = Color(red: 46 / 255, green: 204 / 255, blue: 180 / 255)
  static let mintOnLight = Color(red: 0, green: 121 / 255, blue: 101 / 255)
  static func textSecondary(_ scheme: ColorScheme) -> Color {
    scheme == .dark
      ? Color(red: 178 / 255, green: 185 / 255, blue: 196 / 255)
      : Color(red: 107 / 255, green: 114 / 255, blue: 128 / 255)
  }

  static let surface = Color(uiColor: UIColor { traits in
    traits.userInterfaceStyle == .dark
      ? UIColor(red: 29 / 255, green: 34 / 255, blue: 40 / 255, alpha: 1)
      : .white
  })
}

private struct LiveSnapshot {
  typealias Arrival = LiveArrivalsAttributes.Arrival
  let state: LiveArrivalsAttributes.ContentState
  let now: Date
  let arrivals: [Arrival]
  var active: Arrival? { arrivals.first }

  init(state: LiveArrivalsAttributes.ContentState, now: Date, isStale: Bool) {
    let now = max(now, state.asOf ?? state.updatedAt)
    self.state = state
    self.now = now
    arrivals = state.remainingArrivals(at: now, isStale: isStale)
  }

  // System timers keep advancing between ActivityKit updates.
  func timer(for arrival: Arrival, minutesOnly: Bool = false) -> Text {
    let style = SystemFormatStyle.Timer.timer(
      countingDownIn: state.updatedAt..<arrival.arrivalAt,
      showsHours: false,
      maxFieldCount: minutesOnly ? 1 : 2,
      maxPrecision: .seconds(minutesOnly ? 60 : 1)
    ).locale(Locale(identifier: "ko_KR"))
    return Text(.currentDate, format: style)
  }
}

private struct BusIcon: View {
  var body: some View {
    Image(systemName: "bus")
      .foregroundStyle(LivePalette.mint)
      .accessibilityLabel("버스 도착 정보")
  }
}

private struct RouteTitle: View {
  let route: String

  var body: some View {
    HStack(spacing: 8) {
      BusIcon().accessibilityHidden(true)
      Text("\(route)번")
        .font(.title3.weight(.semibold))
        .lineLimit(1)
        .minimumScaleFactor(0.65)
    }
  }
}

struct DashLiveArrivalsCard: View {
  @Environment(\.colorScheme) private var scheme
  private let snapshot: LiveSnapshot

  init(state: LiveArrivalsAttributes.ContentState, now: Date = .now, isStale: Bool = false) {
    snapshot = LiveSnapshot(state: state, now: now, isStale: isStale)
  }

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      if let active = snapshot.active {
        HStack(spacing: 12) {
          RouteTitle(route: active.routeNumber)
          Spacer(minLength: 0)
          snapshot.timer(for: active)
            .font(.title.weight(.semibold))
            .foregroundStyle(scheme == .dark ? LivePalette.mint : LivePalette.mintOnLight)
            .monospacedDigit()
            .multilineTextAlignment(.trailing)
            .lineLimit(1)
            .minimumScaleFactor(0.65)
        }
        .accessibilityElement(children: .combine)
        if snapshot.arrivals.count > 1 {
          FollowingArrivals(snapshot: snapshot)
        }
      } else {
        Text("도착 정보 표시가 종료되었습니다.")
          .font(.subheadline)
          .foregroundStyle(LivePalette.textSecondary(scheme))
      }
    }
    .padding(.horizontal, 16)
    .padding(.vertical, 14)
  }
}

private struct FollowingArrivals: View {
  @Environment(\.colorScheme) private var scheme
  let snapshot: LiveSnapshot

  var body: some View {
    let following = snapshot.arrivals.dropFirst()
    HStack(spacing: 6) {
      ForEach(following) { arrival in
        if arrival.id != following.first?.id {
          Text("·").accessibilityHidden(true)
        }
        if arrival.arrivalAt.timeIntervalSince(snapshot.now) < 60 {
          Text("\(arrival.routeNumber)번 곧 도착")
        } else {
          Text("\(arrival.routeNumber)번 \(snapshot.timer(for: arrival, minutesOnly: true))")
        }
      }
    }
    .font(.subheadline)
    .foregroundStyle(LivePalette.textSecondary(scheme))
    .monospacedDigit()
    .environment(\.locale, Locale(identifier: "ko_KR"))
    .lineLimit(1)
    .minimumScaleFactor(0.65)
  }
}
