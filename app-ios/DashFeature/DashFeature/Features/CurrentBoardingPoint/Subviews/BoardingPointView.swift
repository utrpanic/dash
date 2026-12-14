import SwiftUI
import DashDomain

struct BoardingPointView: View {
  let upcomingBuses: [UpcomingBus]
  let lastUpdatedAt: Date?

  var body: some View {
    LazyVStack(spacing: r.dimen.spacingSmall) {
      ForEach(upcomingBuses) { upcomingBus in
        UpcomingBusView(upcomingBus: upcomingBus, lastUpdatedAt: lastUpdatedAt)
      }
    }
  }
}
