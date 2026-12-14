import SwiftUI
import DashDomain

struct HomeArrivalEstimate {
  let minutes: Int
  let arrivalTime: Date?

  init(remaining: TimeInterval, lastUpdatedAt: Date?) {
    minutes = Int(max(0, remaining) / 60)
    arrivalTime = lastUpdatedAt?.addingTimeInterval(max(0, remaining))
  }

  var valueText: String { minutes == 0 ? "곧 도착" : String(minutes) }
  var spokenText: String { minutes == 0 ? valueText : "\(minutes)분" }
}

struct UpcomingBusView: View {
  let upcomingBus: UpcomingBus
  let lastUpdatedAt: Date?

  private var estimate: HomeArrivalEstimate {
    HomeArrivalEstimate(remaining: upcomingBus.timeIntervalUntilArrival, lastUpdatedAt: lastUpdatedAt)
  }

  var body: some View {
    DashStatusCard {
      ViewThatFits(in: .horizontal) {
        HStack(spacing: 0) {
          routeSummary.fixedSize(horizontal: true, vertical: false)
          Spacer(minLength: r.dimen.spacingMedium)
          arrivalEstimate.fixedSize(horizontal: true, vertical: false)
        }
        VStack(alignment: .leading, spacing: r.dimen.spacingSmall) {
          routeSummary
          arrivalEstimate
        }
        .frame(maxWidth: .infinity, alignment: .leading)
      }
      .padding(.horizontal, r.dimen.spacingLarge)
      .padding(.vertical, r.dimen.spacingLarge)
      .frame(minHeight: r.dimen.arrivalCardMinHeight)
    }
  }

  private var routeSummary: some View {
    VStack(alignment: .leading, spacing: r.dimen.spacingSmall) {
      Text(upcomingBus.busRoute.number)
        .font(r.font.arrivalRoute)
        .foregroundStyle(r.color.textPrimary)

      if let arrivalTime = estimate.arrivalTime {
        HStack(spacing: 6) {
          DashIcon(.clock, size: 18)
          Text(arrivalTime.formatted(
            Date.FormatStyle(date: .omitted, time: .shortened, locale: Locale(identifier: "ko_KR"))
          ))
        }
        .font(r.font.body)
        .fontWeight(.medium)
        .foregroundStyle(r.color.textSecondary)
      }
    }
  }

  private var arrivalEstimate: some View {
    HStack(alignment: .lastTextBaseline, spacing: r.dimen.spacingXXSmall) {
      Text(verbatim: estimate.valueText)
        .font(r.font.arrivalValue)
        .fontWeight(timeWeight)
        .foregroundStyle(r.color.brandMint)
        .monospacedDigit()

      if estimate.minutes > 0 {
        Text("분")
          .font(r.font.screenTitle)
          .fontWeight(timeWeight)
          .foregroundStyle(r.color.brandMint)
          .padding(.bottom, r.dimen.spacingXXSmall)
      }
    }
    .frame(minWidth: r.dimen.standardRowMinHeight, alignment: .trailing)
    .accessibilityElement(children: .ignore)
    .accessibilityLabel(Text(verbatim: estimate.spokenText))
  }

  private var timeWeight: Font.Weight {
    switch estimate.minutes {
    case ...3:
      return .bold
    case 4...10:
      return .regular
    default:
      return .light
    }
  }
}
