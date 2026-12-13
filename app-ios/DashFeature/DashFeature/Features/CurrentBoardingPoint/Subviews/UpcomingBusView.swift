import SwiftUI
import DashDomain

struct UpcomingBusView: View {
  let upcomingBus: UpcomingBus

  private var minutesRemaining: Int {
    max(0, Int(ceil(upcomingBus.timeIntervalUntilArrival / 60)))
  }

  private var arrivalTime: Date {
    .now.addingTimeInterval(upcomingBus.timeIntervalUntilArrival)
  }

  var body: some View {
    DashStatusCard {
      ViewThatFits(in: .horizontal) {
        HStack(spacing: r.dimen.spacingMedium) {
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

  private var arrivalEstimate: some View {
    HStack(alignment: .lastTextBaseline, spacing: r.dimen.spacingXXSmall) {
      Text("\(minutesRemaining)")
        .font(r.font.arrivalValue)
        .fontWeight(timeWeight)
        .foregroundStyle(r.color.brandMint)
        .monospacedDigit()

      Text("분")
        .font(r.font.screenTitle)
        .fontWeight(timeWeight)
        .foregroundStyle(r.color.brandMint)
        .padding(.bottom, r.dimen.spacingXXSmall)
    }
    .frame(minWidth: r.dimen.standardRowMinHeight)
  }

  private var timeWeight: Font.Weight {
    switch minutesRemaining {
    case ...3:
      return .bold
    case 4...10:
      return .regular
    default:
      return .light
    }
  }
}
