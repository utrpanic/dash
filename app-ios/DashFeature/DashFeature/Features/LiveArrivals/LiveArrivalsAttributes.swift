import ActivityKit
import Foundation

struct LiveArrivalsAttributes: ActivityAttributes, Hashable, Sendable {
  struct Arrival: Codable, Hashable, Identifiable, Sendable {
    let id: Int
    let routeNumber: String
    let arrivalAt: Date
  }

  struct ContentState: Codable, Hashable, Sendable {
    let updatedAt: Date
    let expiresAt: Date
    let arrivals: [Arrival]
    var asOf: Date? = nil

    func remainingArrivals(at now: Date, isStale: Bool = false) -> [Arrival] {
      let reference = max(now, asOf ?? updatedAt)
      guard !isStale, reference < expiresAt else { return [] }
      return arrivals.filter { $0.arrivalAt > reference }
    }
  }

  let boardingPointID: String
  let boardingPointName: String

  var url: URL {
    var components = URLComponents()
    components.scheme = "dash-utrpanic"
    components.host = "live-arrivals"
    components.queryItems = [URLQueryItem(name: "point", value: boardingPointID)]
    return components.url!
  }

  static func pointID(from url: URL) -> String? {
    guard let components = URLComponents(url: url, resolvingAgainstBaseURL: false),
          components.scheme == "dash-utrpanic", components.host == "live-arrivals",
          components.user == nil, components.password == nil, components.port == nil,
          components.path.isEmpty, components.fragment == nil,
          let items = components.queryItems, items.count == 1, items[0].name == "point",
          let id = items[0].value, !id.isEmpty
    else { return nil }
    return id
  }
}
