import Foundation
import Testing
@testable import DashFeature

@Suite struct HomeArrivalEstimateTests {
  @Test func labelsUseWholeMinutesAndDistinguishImminentArrivals() {
    for (seconds, value, spoken) in [
      (0, "곧 도착", "곧 도착"), (59, "곧 도착", "곧 도착"),
      (60, "1", "1분"), (119, "1", "1분"), (120, "2", "2분"),
    ] {
      let estimate = HomeArrivalEstimate(remaining: TimeInterval(seconds), lastUpdatedAt: nil)
      #expect(estimate.valueText == value)
      #expect(estimate.spokenText == spoken)
      #expect(estimate.arrivalTime == nil)
    }
  }

  @Test func arrivalUsesTheOriginalUpdateTimestamp() {
    let updated = Date(timeIntervalSince1970: 1_800_000_000)
    let expected = updated.addingTimeInterval(119)
    let first = HomeArrivalEstimate(remaining: 119, lastUpdatedAt: updated)
    let rebuilt = HomeArrivalEstimate(remaining: 119, lastUpdatedAt: updated)
    #expect(first.arrivalTime == expected)
    #expect(rebuilt.arrivalTime == expected)
  }
}
