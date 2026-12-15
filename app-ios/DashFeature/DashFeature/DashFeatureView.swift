import ComposableArchitecture
import SwiftUI

public struct DashFeatureView: View {
  @Bindable private var store: StoreOf<DashFeature>
  @Environment(\.scenePhase) private var scenePhase
  @State private var windowID = UUID()

  public init(
    boardingPointRepository: BoardingPointRepositoryClient,
    busArrivalRepository: any BusArrivalRepository,
    busRouteRepository: any BusRouteRepository,
    busStopRepository: any BusStopRepository
  ) {
    self.store = Store(
      initialState: DashFeature.State()
    ) {
      DashFeature()
    } withDependencies: {
      $0.boardingPointRepository = boardingPointRepository
      $0.busArrivalRepository = busArrivalRepository
      $0.busRouteRepository = busRouteRepository
      $0.busStopRepository = busStopRepository
    }
  }

  private var liveSnapshot: LiveArrivals? {
    store.path.isEmpty ? LiveArrivals(home: store.currentBoardingPoint) : nil
  }

  public var body: some View {
    NavigationStack(path: $store.scope(state: \.path, action: \.path)) {
      CurrentBoardingPointView(
        store: store.scope(
          state: \.currentBoardingPoint,
          action: \.currentBoardingPoint
        )
      )
    } destination: { store in
      switch store.case {
      case let .boardingPoints(store):
        BoardingPointsView(store: store)
      case let .editBoardingPoint(store):
        EditBoardingPointView(store: store)
      case let .addBusStop(store):
        AddBusStopView(store: store)
      case let .selectBusRoutes(store):
        SelectBusRoutesView(store: store)
      }
    }
    .onOpenURL { url in
      guard store.path.isEmpty,
            let id = LiveArrivalsAttributes.pointID(from: url) else { return }
      store.send(.currentBoardingPoint(.liveArrivalsOpened(id)))
    }
    .onChange(of: scenePhase, initial: true) { _, phase in
      LiveArrivalsController.shared.setActive(phase == .active, id: windowID, snapshot: liveSnapshot)
    }
    .onChange(of: liveSnapshot) { _, snapshot in
      LiveArrivalsController.shared.update(id: windowID, snapshot: snapshot, active: scenePhase == .active)
    }
    .onDisappear {
      LiveArrivalsController.shared.setActive(false, id: windowID, snapshot: nil)
    }
    .fullScreenCover(isPresented: Binding(
      get: { store.currentBoardingPoint.configurationSaveErrorMessage != nil },
      set: { if !$0 && store.currentBoardingPoint.configurationSaveErrorMessage != nil {
        store.send(.currentBoardingPoint(.configurationSaveErrorDismissed))
      } }
    )) {
      DashActionDialog(
        title: "변경사항을 저장하지 못했습니다",
        message: store.currentBoardingPoint.configurationSaveErrorMessage ?? "",
        cancelTitle: "나중에", confirmTitle: "다시 시도", destructive: false,
        cancel: { store.send(.currentBoardingPoint(.configurationSaveErrorDismissed)) },
        confirm: { store.send(.currentBoardingPoint(.retryConfigurationSaveButtonTapped)) }
      )
    }
  }
}

#Preview {
  DashFeatureView(
    boardingPointRepository: BoardingPointRepositoryClient(
      load: {
        BoardingPointConfiguration(
          boardingPoints: [
            .suwonStation,
            .homaesilSsangyongApartment,
            .yeongdeungpoStation,
            .theHyundaiSeoul,
          ],
          currentBoardingPointID: BoardingPoint.suwonStation.id
        )
      },
      save: { _ in }
    ),
    busArrivalRepository: EmptyBusArrivalRepository(),
    busRouteRepository: EmptyBusRouteRepository(),
    busStopRepository: EmptyBusStopRepository()
  )
}
