import ComposableArchitecture
import DashDomain
import Testing
@testable import DashFeature

@MainActor
@Test func selectingBusStopLoadsRoutesForOnlyThatStop() async {
  let stop = BusStop.suwonStationExit7Outer
  let route = BusRoute.route13
  var initialState = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initialState.availableStops = [stop, .suwonStationExit7Inner]

  let store = TestStore(initialState: initialState) {
    AddBusStopFeature()
  } withDependencies: {
    $0.busRouteRepository = BusRouteRepositoryStub { requestedStop in
      #expect(requestedStop == stop)
      return [route]
    }
  }

  await store.send(.stopTapped(stop.id)) {
    $0.selectedStopID = stop.id
    $0.loadingRouteStopIDs = [stop.id]
  }
  await store.receive(.routeOptionsResponse(0, stop.id, .success([route]))) {
    $0.routeOptionsByStopID[stop.id] = [route]
    $0.loadingRouteStopIDs = []
  }
}

@MainActor
@Test func receivingStopsDoesNotMarkEveryRouteAsLoading() async {
  let stops = [BusStop.suwonStationExit7Outer, .suwonStationExit7Inner]
  let store = TestStore(
    initialState: AddBusStopFeature.State(boardingPoint: .suwonStation)
  ) {
    AddBusStopFeature()
  }

  await store.send(.stopResponse(0, .success(stops))) {
    $0.availableStops = stops
  }
}

@MainActor
@Test func locationPermissionFailureExplainsSearchFallback() async {
  var initialState = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initialState.isLoadingLocation = true
  let store = TestStore(initialState: initialState) {
    AddBusStopFeature()
  }

  await store.send(.locationResponse(.failure(.authorizationDenied))) {
    $0.isLoadingLocation = false
    $0.locationErrorMessage = "위치 권한이 없습니다. 정류장을 검색해주세요."
  }
}

@MainActor
@Test func unavailableLocationExplainsSearchFallback() async {
  var initialState = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initialState.isLoadingLocation = true
  let store = TestStore(initialState: initialState) {
    AddBusStopFeature()
  }

  await store.send(.locationResponse(.failure(.locationUnavailable))) {
    $0.isLoadingLocation = false
    $0.locationErrorMessage = "현재 위치를 확인할 수 없습니다. 정류장을 검색해주세요."
  }
}

@MainActor
@Test func delayedLocationKeepsTypedSearchAndSelection() async {
  let stop = BusStop.suwonStationExit7Outer
  let location = UserLocation(latitude: 37.5, longitude: 127)
  var initial = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initial.isLoadingLocation = true
  initial.query = "수원역"
  initial.availableStops = [stop]
  initial.selectedStopID = stop.id
  initial.routeOptionsByStopID = [stop.id: [.route13]]
  let store = TestStore(initialState: initial) { AddBusStopFeature() }

  await store.send(.locationResponse(.success(location))) {
    $0.isLoadingLocation = false
    $0.userLocation = location
  }
}

@MainActor
@Test func clearingSearchWithoutLocationIgnoresOutstandingResponses() async {
  let stop = BusStop.suwonStationExit7Outer
  var initial = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initial.query = "수원"
  initial.isLoadingStops = true
  initial.availableStops = [stop]
  initial.selectedStopID = stop.id
  initial.loadingRouteStopIDs = [stop.id]
  let store = TestStore(initialState: initial) { AddBusStopFeature() }

  await store.send(.queryChanged("")) {
    $0.query = ""
    $0.stopRequestID = 1
    $0.isLoadingStops = false
    $0.availableStops = []
    $0.selectedStopID = nil
    $0.loadingRouteStopIDs = []
  }
  await store.send(.stopResponse(0, .success([stop])))
  await store.send(.routeOptionsResponse(0, stop.id, .failure(.unavailable)))
}

@MainActor
@Test func searchingAgainForSameStopAllowsNewRouteRequest() async {
  let stop = BusStop.suwonStationExit7Outer
  var initial = AddBusStopFeature.State(boardingPoint: .suwonStation)
  initial.query = "수원"
  initial.availableStops = [stop]
  initial.selectedStopID = stop.id
  initial.loadingRouteStopIDs = [stop.id]
  let store = TestStore(initialState: initial) { AddBusStopFeature() } withDependencies: {
    $0.busStopRepository = SearchOnlyBusStopRepository(stop: stop)
    $0.busRouteRepository = BusRouteRepositoryStub { _ in [.route13] }
  }

  await store.send(.queryChanged("수원역")) {
    $0.query = "수원역"
    $0.stopRequestID = 1
    $0.selectedStopID = nil
    $0.availableStops = []
    $0.loadingRouteStopIDs = []
    $0.isLoadingStops = true
  }
  await store.receive(.stopResponse(1, .success([stop]))) {
    $0.availableStops = [stop]
    $0.isLoadingStops = false
  }
  await store.send(.stopTapped(stop.id)) {
    $0.selectedStopID = stop.id
    $0.loadingRouteStopIDs = [stop.id]
  }
  await store.receive(.routeOptionsResponse(1, stop.id, .success([.route13]))) {
    $0.loadingRouteStopIDs = []
    $0.routeOptionsByStopID = [stop.id: [.route13]]
  }
  await store.send(.routeOptionsResponse(0, stop.id, .failure(.unavailable)))
}

private struct SearchOnlyBusStopRepository: BusStopRepository {
  let stop: BusStop

  func searchStops(matching query: String) async throws -> [BusStop] {
    #expect(query == "수원역")
    return [stop]
  }

  func fetchNearbyStops(latitude: Double, longitude: Double) async throws -> [BusStop] {
    Issue.record("A typed search must not request nearby stops.")
    return []
  }
}
