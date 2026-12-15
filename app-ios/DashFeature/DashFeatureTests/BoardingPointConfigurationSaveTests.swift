import ComposableArchitecture
import Foundation
import Testing

@testable import DashFeature

private let selectionPolicyTestNow = Date(timeIntervalSinceReferenceDate: 1)

private enum ConfigurationSaveTestError: Error {
  case failed
}

private actor ConfigurationSaveRecorder {
  private var configurations: [BoardingPointConfiguration] = []
  private var remainingFailureCount: Int

  init(failureCount: Int = 0) {
    self.remainingFailureCount = failureCount
  }

  func save(_ configuration: BoardingPointConfiguration) throws {
    configurations.append(configuration)
    if remainingFailureCount > 0 {
      remainingFailureCount -= 1
      throw ConfigurationSaveTestError.failed
    }
  }

  func savedConfigurations() -> [BoardingPointConfiguration] {
    configurations
  }
}

private actor ControlledConfigurationSaveRecorder {
  private var configurations: [BoardingPointConfiguration] = []
  private var completions: [CheckedContinuation<Void, Never>] = []
  private var saveCountWaiters: [(Int, CheckedContinuation<Void, Never>)] = []

  func save(_ configuration: BoardingPointConfiguration) async {
    configurations.append(configuration)
    let readyWaiters = saveCountWaiters.filter { $0.0 <= configurations.count }
    saveCountWaiters.removeAll { $0.0 <= configurations.count }
    readyWaiters.forEach { $0.1.resume() }
    await withCheckedContinuation { continuation in
      completions.append(continuation)
    }
  }

  func waitUntilSaveCount(_ count: Int) async {
    guard configurations.count < count else { return }
    await withCheckedContinuation { continuation in
      saveCountWaiters.append((count, continuation))
    }
  }

  func completeNextSave() {
    completions.removeFirst().resume()
  }

  func savedConfigurations() -> [BoardingPointConfiguration] {
    configurations
  }
}

@Suite struct BoardingPointConfigurationSaveTests {
  @MainActor
  @Test func addingUpdatedStopKeepsOriginalStopAndSelectedRoutes() async {
    let original = BusStop.suwonStationExit7Inner
    let updated = BusStop(
      id: original.id,
      name: "새 정류장",
      latitude: original.latitude + 0.01,
      longitude: original.longitude + 0.01
    )
    let point = BoardingPoint(
      id: BoardingPoint.suwonStation.id,
      name: "집",
      routes: [original: [.route9]]
    )
    let store = TestStore(initialState: EditBoardingPointFeature.State(boardingPoint: point)) {
      EditBoardingPointFeature()
    }

    await store.send(.busStopAdded(updated))
    #expect(store.state.routes == point.routes)
    await store.send(.busStopRoutesChanged(busStopID: updated.id, routes: [.route13])) {
      $0.routes = [original: [.route13]]
    }
    await store.send(.busStopDeleteButtonTapped(updated.id)) {
      $0.routes = [:]
    }
  }

  @MainActor
  @Test func updatesAreSavedInOrderWithLatestPendingState() async {
    let recorder = ControlledConfigurationSaveRecorder()
    let firstUpdate = BoardingPoint(
      id: BoardingPoint.suwonStation.id,
      name: "수원역 출근",
      routes: BoardingPoint.suwonStation.routes
    )
    let secondUpdate = BoardingPoint(
      id: BoardingPoint.suwonStation.id,
      name: "수원역 퇴근",
      routes: BoardingPoint.suwonStation.routes
    )
    let firstConfiguration = BoardingPointConfiguration(
      boardingPoints: [firstUpdate],
      currentBoardingPointID: nil
    )
    let secondConfiguration = BoardingPointConfiguration(
      boardingPoints: [secondUpdate],
      currentBoardingPointID: nil
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [.suwonStation]

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { await recorder.save($0) }
      )
    }

    await store.send(.boardingPointUpdated(firstUpdate)) {
      $0.boardingPoints = [firstUpdate]
      $0.configurationSaveInFlight = firstConfiguration
    }
    await recorder.waitUntilSaveCount(1)
    await store.send(.boardingPointUpdated(secondUpdate)) {
      $0.boardingPoints = [secondUpdate]
      $0.pendingConfigurationSave = secondConfiguration
    }
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = secondConfiguration
      $0.pendingConfigurationSave = nil
    }
    await recorder.waitUntilSaveCount(2)
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
    }

    #expect(await recorder.savedConfigurations() == [firstConfiguration, secondConfiguration])
  }

  @MainActor
  @Test func failedSaveCanRetryLatestState() async {
    let recorder = ConfigurationSaveRecorder(failureCount: 1)
    let updatedBoardingPoint = BoardingPoint(
      id: BoardingPoint.suwonStation.id,
      name: "수원역 출근",
      routes: BoardingPoint.suwonStation.routes
    )
    let configuration = BoardingPointConfiguration(
      boardingPoints: [updatedBoardingPoint],
      currentBoardingPointID: nil
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [.suwonStation]

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { try await recorder.save($0) }
      )
    }

    await store.send(.boardingPointUpdated(updatedBoardingPoint)) {
      $0.boardingPoints = [updatedBoardingPoint]
      $0.configurationSaveInFlight = configuration
    }
    await store.receive(.configurationSaveResponse(.failure)) {
      $0.configurationSaveErrorMessage = "변경사항을 저장하지 못했습니다. 다시 시도해주세요."
      $0.configurationSaveInFlight = nil
      $0.pendingConfigurationSave = configuration
    }
    await store.send(.retryConfigurationSaveButtonTapped) {
      $0.configurationSaveErrorMessage = nil
      $0.configurationSaveInFlight = configuration
      $0.pendingConfigurationSave = nil
    }
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
    }

    #expect(await recorder.savedConfigurations() == [configuration, configuration])
  }

  @MainActor
  @Test func insertionSavesNewBoardingPoint() async {
    let recorder = ConfigurationSaveRecorder()
    let newBoardingPoint = BoardingPoint(
      id: "new-boarding-point",
      name: "새 탑승 지점",
      routes: [.theHyundaiSeoul: [.route662]]
    )
    let configuration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation, newBoardingPoint],
      currentBoardingPointID: nil
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [.suwonStation]

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { try await recorder.save($0) }
      )
    }

    await store.send(.boardingPointUpdated(newBoardingPoint)) {
      $0.boardingPoints = [.suwonStation, newBoardingPoint]
      $0.configurationSaveInFlight = configuration
    }
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
    }

    #expect(await recorder.savedConfigurations() == [configuration])
  }

  @MainActor
  @Test func deletionSavesRemainingConfiguration() async {
    let recorder = ConfigurationSaveRecorder()
    let configuration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation],
      currentBoardingPointID: BoardingPoint.suwonStation.id
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [.suwonStation, .theHyundaiSeoul]
    initialState.boardingPointSelection = .selected(BoardingPoint.suwonStation.id)

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { try await recorder.save($0) }
      )
    }

    await store.send(.boardingPointDeleted(BoardingPoint.theHyundaiSeoul.id)) {
      $0.boardingPoints = [.suwonStation]
      $0.configurationSaveInFlight = configuration
    }
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
      $0.persistedBoardingPointID = BoardingPoint.suwonStation.id
    }

    #expect(await recorder.savedConfigurations() == [configuration])
  }

  @MainActor
  @Test func deletingSelectedBoardingPointDoesNotPersistDeletedID() async {
    let recorder = ControlledConfigurationSaveRecorder()
    let configuration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation],
      currentBoardingPointID: nil
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [.suwonStation, .theHyundaiSeoul]
    initialState.boardingPointSelection = .selected(BoardingPoint.theHyundaiSeoul.id)
    initialState.hasLoadedConfiguration = true
    initialState.persistedBoardingPointID = BoardingPoint.theHyundaiSeoul.id

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { await recorder.save($0) }
      )
      $0.userLocationClient = UserLocationClient {
        throw UserLocationError.locationUnavailable
      }
    }

    await store.send(.boardingPointDeleted(BoardingPoint.theHyundaiSeoul.id)) {
      $0.boardingPoints = [.suwonStation]
      $0.boardingPointSelection = .locating
      $0.configurationSaveInFlight = configuration
      $0.persistedBoardingPointID = nil
    }
    await store.receive(.task) {
      $0.hasRequestedInitialLocation = true
      $0.isLoadingUpcomingBuses = true
      $0.isRequestingUserLocation = true
    }
    await store.receive(.userLocationResponse(.unavailable)) {
      $0.boardingPointSelection = .locationUnavailable
      $0.isLoadingUpcomingBuses = false
      $0.isRequestingUserLocation = false
    }
    await recorder.waitUntilSaveCount(1)
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
    }

    #expect(await recorder.savedConfigurations() == [configuration])
  }

  @MainActor
  @Test func launchLastKnownLocationOverridesPersistedSelection() async {
    let recorder = ControlledConfigurationSaveRecorder()
    let loadedConfiguration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation, .theHyundaiSeoul],
      currentBoardingPointID: BoardingPoint.theHyundaiSeoul.id
    )
    let locationConfiguration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation, .theHyundaiSeoul],
      currentBoardingPointID: BoardingPoint.suwonStation.id
    )

    let store = TestStore(initialState: CurrentBoardingPointFeature.State()) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { loadedConfiguration },
        save: { await recorder.save($0) }
      )
      $0.date.now = selectionPolicyTestNow
      $0.userLocationClient.lastKnownLocation = {
        UserLocation(
          latitude: BoardingPoint.suwonStation.centerLatitude!,
          longitude: BoardingPoint.suwonStation.centerLongitude!
        )
      }
    }

    await store.send(.configurationLoadResponse(.success(loadedConfiguration))) {
      $0.boardingPoints = loadedConfiguration.boardingPoints
      $0.hasLoadedConfiguration = true
      $0.persistedBoardingPointID = BoardingPoint.theHyundaiSeoul.id
    }
    await store.receive(.task) {
      $0.hasRequestedInitialLocation = true
      $0.isLoadingUpcomingBuses = true
      $0.isRequestingUserLocation = true
    }
    await store.receive(
      .userLocationResponse(
        .success(
          UserLocation(
            latitude: BoardingPoint.suwonStation.centerLatitude!,
            longitude: BoardingPoint.suwonStation.centerLongitude!
          )
        )
      )
    ) {
      $0.boardingPointSelection = .selected(BoardingPoint.suwonStation.id)
      $0.configurationSaveInFlight = locationConfiguration
      $0.isRequestingUserLocation = false
    }
    await store.receive(.loadUpcomingBuses) {
      $0.upcomingBusesRequestID = 1
    }
    await store.receive(.loadUpcomingBusesResponse(requestID: 1, boardingPoint: .suwonStation, .success([]))) {
      $0.isLoadingUpcomingBuses = false
      $0.lastUpdatedAt = selectionPolicyTestNow
    }
    await recorder.waitUntilSaveCount(1)
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
      $0.persistedBoardingPointID = BoardingPoint.suwonStation.id
    }

    #expect(await recorder.savedConfigurations() == [locationConfiguration])
  }

  @MainActor
  @Test func launchFallsBackToPersistedSelectionWhenLocationIsDenied() async {
    let loadedConfiguration = BoardingPointConfiguration(
      boardingPoints: [.suwonStation, .theHyundaiSeoul],
      currentBoardingPointID: BoardingPoint.theHyundaiSeoul.id
    )

    let store = TestStore(initialState: CurrentBoardingPointFeature.State()) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.date.now = selectionPolicyTestNow
      $0.userLocationClient.lastKnownLocation = {
        throw UserLocationError.authorizationDenied
      }
    }

    await store.send(.configurationLoadResponse(.success(loadedConfiguration))) {
      $0.boardingPoints = loadedConfiguration.boardingPoints
      $0.hasLoadedConfiguration = true
      $0.persistedBoardingPointID = BoardingPoint.theHyundaiSeoul.id
    }
    await store.receive(.task) {
      $0.hasRequestedInitialLocation = true
      $0.isLoadingUpcomingBuses = true
      $0.isRequestingUserLocation = true
    }
    await store.receive(.userLocationResponse(.authorizationDenied)) {
      $0.boardingPointSelection = .selected(BoardingPoint.theHyundaiSeoul.id)
      $0.isRequestingUserLocation = false
    }
    await store.receive(.loadUpcomingBuses) {
      $0.upcomingBusesRequestID = 1
    }
    await store.receive(.loadUpcomingBusesResponse(requestID: 1, boardingPoint: .theHyundaiSeoul, .success([]))) {
      $0.isLoadingUpcomingBuses = false
      $0.lastUpdatedAt = selectionPolicyTestNow
    }
  }

  @MainActor
  @Test func missingLastLocationUsesStoredPointWithoutLiveRequest() async {
    var state = CurrentBoardingPointFeature.State()
    state.hasLoadedConfiguration = true
    state.boardingPoints = [.suwonStation, .theHyundaiSeoul]
    state.persistedBoardingPointID = BoardingPoint.theHyundaiSeoul.id
    let store = TestStore(initialState: state) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.date.now = selectionPolicyTestNow
      $0.userLocationClient = UserLocationClient {
        Issue.record("Launch must not start live location updates")
        throw UserLocationError.locationUnavailable
      }
    }

    await store.send(.task) {
      $0.hasRequestedInitialLocation = true
      $0.isLoadingUpcomingBuses = true
      $0.isRequestingUserLocation = true
    }
    await store.receive(.userLocationResponse(.unavailable)) {
      $0.boardingPointSelection = .selected(BoardingPoint.theHyundaiSeoul.id)
      $0.isRequestingUserLocation = false
    }
    await store.receive(.loadUpcomingBuses) {
      $0.upcomingBusesRequestID = 1
    }
    await store.receive(.loadUpcomingBusesResponse(requestID: 1, boardingPoint: .theHyundaiSeoul, .success([]))) {
      $0.isLoadingUpcomingBuses = false
      $0.lastUpdatedAt = selectionPolicyTestNow
    }
  }

  @MainActor
  @Test func locationButtonRequestsLiveLocationOnly() async {
    let store = TestStore(initialState: CurrentBoardingPointFeature.State()) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.userLocationClient = UserLocationClient { throw UserLocationError.authorizationDenied }
      $0.userLocationClient.lastKnownLocation = {
        Issue.record("Location button must bypass the cache")
        throw UserLocationError.locationUnavailable
      }
    }
    await store.send(.locationButtonTapped) {
      $0.isRequestingUserLocation = true
    }
    await store.receive(.userLocationResponse(.authorizationDenied)) {
      $0.isRequestingUserLocation = false
      $0.boardingPointSelection = .locationPermissionDenied
    }
  }

  @MainActor
  @Test func menuPreservesOrderAndDismissalDoesNotChangeSelection() async {
    let empty = BoardingPoint(id: "empty", name: "빈 지점", routes: [:])
    var state = CurrentBoardingPointFeature.State()
    state.boardingPoints = [.theHyundaiSeoul, empty, .suwonStation]
    state.boardingPointSelection = .selected(BoardingPoint.theHyundaiSeoul.id)
    state.lastUpdatedAt = selectionPolicyTestNow
    #expect(state.menuBoardingPoints == [.theHyundaiSeoul, .suwonStation])
    let store = TestStore(initialState: state) { CurrentBoardingPointFeature() }
    for action: CurrentBoardingPointFeature.Action in [
      .boardingPointSelectorTapped,
      .boardingPointMenuDismissed,
      .boardingPointSelected(BoardingPoint.theHyundaiSeoul.id),
      .boardingPointSelected(empty.id),
      .boardingPointSelected("missing")
    ] {
      await store.send(.boardingPointSelectorTapped) { $0.isBoardingPointMenuExpanded = true }
      await store.send(action) { $0.isBoardingPointMenuExpanded = false }
    }
    await store.send(.boardingPointSelected(BoardingPoint.suwonStation.id))
  }

  @MainActor
  @Test func menuNeedsAnEligiblePointAndFinishedLocationLookup() async {
    var state = CurrentBoardingPointFeature.State()
    state.boardingPoints = [.suwonStation]
    let locating = TestStore(initialState: state) { CurrentBoardingPointFeature() }
    await locating.send(.boardingPointSelectorTapped)

    state.boardingPointSelection = .locationPermissionDenied
    let denied = TestStore(initialState: state) { CurrentBoardingPointFeature() }
    await denied.send(.boardingPointSelectorTapped) { $0.isBoardingPointMenuExpanded = true }

    state.boardingPoints = []
    let empty = TestStore(initialState: state) { CurrentBoardingPointFeature() }
    await empty.send(.boardingPointSelectorTapped)
  }

  @MainActor
  @Test func menuSelectionSavesOnceRefreshesAndIgnoresLateLocation() async {
    let recorder = ControlledConfigurationSaveRecorder()
    var state = CurrentBoardingPointFeature.State()
    state.boardingPoints = [.theHyundaiSeoul, .suwonStation]
    state.boardingPointSelection = .selected(BoardingPoint.theHyundaiSeoul.id)
    state.isRequestingUserLocation = true
    state.lastUpdatedAt = selectionPolicyTestNow
    let configuration = BoardingPointConfiguration(
      boardingPoints: state.boardingPoints,
      currentBoardingPointID: BoardingPoint.suwonStation.id
    )
    let store = TestStore(initialState: state) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.date.now = selectionPolicyTestNow
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { configuration },
        save: { await recorder.save($0) }
      )
    }
    await store.send(.boardingPointSelectorTapped) { $0.isBoardingPointMenuExpanded = true }
    await store.send(.boardingPointSelected(BoardingPoint.suwonStation.id)) {
      $0.isBoardingPointMenuExpanded = false
      $0.isRequestingUserLocation = false
      $0.lastUpdatedAt = nil
      $0.boardingPointSelection = .selected(BoardingPoint.suwonStation.id)
      $0.configurationSaveInFlight = configuration
    }
    await store.receive(.loadUpcomingBuses) {
      $0.upcomingBusesRequestID = 1
      $0.isLoadingUpcomingBuses = true
    }
    await store.receive(.loadUpcomingBusesResponse(requestID: 1, boardingPoint: .suwonStation, .success([]))) {
      $0.isLoadingUpcomingBuses = false
      $0.lastUpdatedAt = selectionPolicyTestNow
    }
    await store.send(.userLocationResponse(.success(UserLocation(
      latitude: BoardingPoint.theHyundaiSeoul.centerLatitude!,
      longitude: BoardingPoint.theHyundaiSeoul.centerLongitude!
    ))))
    await recorder.waitUntilSaveCount(1)
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
      $0.persistedBoardingPointID = BoardingPoint.suwonStation.id
    }
    #expect(await recorder.savedConfigurations() == [configuration])
  }

  @MainActor
  @Test func manualSelectionIsPersisted() async {
    let recorder = ControlledConfigurationSaveRecorder()
    let first = BoardingPoint(id: "first", name: "첫 번째", routes: [:])
    let second = BoardingPoint(id: "second", name: "두 번째", routes: [:])
    let configuration = BoardingPointConfiguration(
      boardingPoints: [first, second],
      currentBoardingPointID: second.id
    )
    var initialState = CurrentBoardingPointFeature.State()
    initialState.boardingPoints = [first, second]
    initialState.boardingPointSelection = .selected(first.id)
    initialState.persistedBoardingPointID = first.id

    let store = TestStore(initialState: initialState) {
      CurrentBoardingPointFeature()
    } withDependencies: {
      $0.boardingPointRepository = BoardingPointRepositoryClient(
        load: { BoardingPointConfiguration(boardingPoints: [], currentBoardingPointID: nil) },
        save: { await recorder.save($0) }
      )
    }

    await store.send(.setCurrentBoardingPoint(second)) {
      $0.boardingPointSelection = .selected(second.id)
      $0.configurationSaveInFlight = configuration
    }
    await store.receive(.loadUpcomingBuses)
    await recorder.waitUntilSaveCount(1)
    await recorder.completeNextSave()
    await store.receive(.configurationSaveResponse(.success)) {
      $0.configurationSaveInFlight = nil
      $0.persistedBoardingPointID = second.id
    }

    #expect(await recorder.savedConfigurations() == [configuration])
  }
}
