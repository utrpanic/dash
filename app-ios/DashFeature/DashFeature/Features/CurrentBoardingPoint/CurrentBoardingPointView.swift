import ComposableArchitecture
import DashDomain
import SwiftUI

struct CurrentBoardingPointView: View {
  @Bindable private var store: StoreOf<CurrentBoardingPointFeature>
  @Environment(\.scenePhase) private var scenePhase

  init(store: StoreOf<CurrentBoardingPointFeature>) {
    self.store = store
  }

  var body: some View {
    GeometryReader { geometry in
      let expanded = store.isBoardingPointMenuExpanded
      content
        .disabled(expanded)
        .accessibilityHidden(expanded)
        .overlay {
          DashBoardingPointMenu(
            expanded: expanded,
            points: store.menuBoardingPoints,
            currentID: store.selectedBoardingPointID,
            onSelect: { store.send(.boardingPointSelected($0.id)) },
            onDismiss: dismissMenu
          )
        }
        .dashHomeBar(menuExpanded: expanded, onDismissMenu: dismissMenu) {
          CurrentBoardingPointNavigationTitleView(
            store: store,
            maximumWidth: min(220, geometry.size.width / 2)
          )
        } trailing: {
          CurrentBoardingPointNavigationTrailingView(store: store)
        }
    }
  }

  private func dismissMenu() {
    store.send(.boardingPointMenuDismissed)
  }

  private var content: some View {
    ZStack {
      r.color.background
        .ignoresSafeArea()
      VStack(spacing: 0) {
        if store.isLoadingConfiguration || store.isLoadingUpcomingBuses {
          Spacer()
          DashLoadingIndicator()
            .frame(maxWidth: .infinity)
          Spacer()
        } else if let configurationLoadErrorMessage = store.configurationLoadErrorMessage {
          Spacer()
          errorState(configurationLoadErrorMessage) {
            store.send(.retryConfigurationLoadButtonTapped)
          }
          Spacer()
        } else if let boardingPointSelectionMessage {
          Spacer()
          Text(boardingPointSelectionMessage)
            .font(r.font.body)
            .foregroundStyle(r.color.textSecondary)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
          Spacer()
        } else if let errorMessage = store.upcomingBusesErrorMessage {
          Spacer()
          errorState(errorMessage) {
            store.send(.refreshButtonTapped)
          }
          Spacer()
        } else if !store.selectedBoardingPointHasSelectedRoutes {
          Spacer()
          VStack(spacing: r.dimen.spacingXSmall) {
            DashIcon(.bus, size: 24)
              .foregroundStyle(r.color.textSecondary)
            Text("선택한 버스 노선이 없습니다.\n탑승 지점을 편집해 노선을 선택하세요.")
              .font(r.font.body)
              .foregroundStyle(r.color.textSecondary)
              .multilineTextAlignment(.center)
          }
          .frame(maxWidth: .infinity)
          Spacer()
        } else if store.upcomingBuses.isEmpty {
          Spacer()
          VStack(spacing: r.dimen.spacingXSmall) {
            DashIcon(.bus, size: 24)
              .foregroundStyle(r.color.textSecondary)
            Text("도착 예정인 버스가 없습니다.")
              .font(r.font.body)
              .foregroundStyle(r.color.textSecondary)
          }
          .frame(maxWidth: .infinity)
          Spacer()
        } else {
          ScrollView {
            BoardingPointView(
              upcomingBuses: Array(store.upcomingBuses.sortedByArrival.prefix(10)),
              lastUpdatedAt: store.lastUpdatedAt
            )
            .padding(.top, r.dimen.spacingMedium)
            .padding(.bottom, r.dimen.utilityButtonSize * 2)
          }
          .scrollIndicators(.hidden)
        }
      }
      .padding(.horizontal, r.dimen.spacingMedium)
      VStack {
        Spacer()
        HStack {
          Spacer()
          floatingButtons
        }
      }
      .padding(.trailing, r.dimen.spacingXLarge)
      .padding(.bottom, r.dimen.spacingLarge)
    }
    .task {
      store.send(.task)
    }
    .onChange(of: scenePhase) { _, scenePhase in
      guard scenePhase == .active else { return }
      store.send(.appBecameActive)
    }
  }

  private func errorState(
    _ message: String,
    retry: @escaping () -> Void
  ) -> some View {
    VStack(spacing: r.dimen.spacingMedium) {
      Text(message)
        .font(r.font.body)
        .foregroundStyle(r.color.textSecondary)
        .multilineTextAlignment(.center)
      Button("다시 시도", action: retry)
        .font(r.font.navigationAction)
        .foregroundStyle(r.color.brandMint)
        .buttonStyle(.plain)
    }
    .frame(maxWidth: .infinity)
  }

  private var floatingButtons: some View {
    VStack(spacing: r.dimen.spacingMedium) {
      locationButton
      refreshButton
        .overlay(alignment: .bottom) {
          elapsedTimeLabel
            .offset(y: 20)
            .allowsHitTesting(false)
        }
    }
  }

  private var locationButton: some View {
    Button {
      store.send(.locationButtonTapped)
    } label: {
      DashIcon(.location, size: 28)
        .foregroundStyle(r.color.brandMint)
        .frame(
          width: r.dimen.utilityButtonSize,
          height: r.dimen.utilityButtonSize
        )
        .background(r.color.surface, in: Circle())
        .shadow(
          color: r.color.shadow.opacity(r.opacity.floatingShadow),
          radius: r.dimen.floatingShadowRadius,
          y: r.dimen.floatingShadowYOffset
        )
    }
    .buttonStyle(.plain)
    .disabled(areFloatingButtonsDisabled)
    .opacity(areFloatingButtonsDisabled ? r.opacity.disabled : 1)
    .accessibilityLabel("현재 위치")
  }

  private var refreshButton: some View {
    Button {
      store.send(.refreshButtonTapped)
    } label: {
      DashIcon(.refresh, size: 28)
        .foregroundStyle(.white)
        .frame(
          width: r.dimen.utilityButtonSize,
          height: r.dimen.utilityButtonSize
        )
        .background(r.color.brandMint, in: Circle())
        .shadow(
          color: r.color.shadow.opacity(r.opacity.floatingShadow),
          radius: r.dimen.floatingShadowRadius,
          y: r.dimen.floatingShadowYOffset
        )
    }
    .buttonStyle(.plain)
    .disabled(areFloatingButtonsDisabled)
    .opacity(areFloatingButtonsDisabled ? r.opacity.disabled : 1)
    .accessibilityLabel("새로고침")
  }

  @ViewBuilder
  private var elapsedTimeLabel: some View {
    if !store.isLoadingUpcomingBuses, let lastUpdatedAt = store.lastUpdatedAt {
      TimelineView(.periodic(from: .now, by: 1)) { context in
        if context.date.timeIntervalSince(lastUpdatedAt) >= 10 {
          Text(elapsedTimeText(from: lastUpdatedAt, to: context.date))
            .font(r.font.caption)
            .monospacedDigit()
            .foregroundStyle(r.color.textSecondary)
            .frame(width: r.dimen.utilityButtonSize)
            .accessibilityLabel(
              elapsedTimeAccessibilityLabel(from: lastUpdatedAt, to: context.date)
            )
        }
      }
    }
  }

  private var areFloatingButtonsDisabled: Bool {
    store.isLoadingUpcomingBuses || !store.selectedBoardingPointHasSelectedRoutes
  }

  private func elapsedTimeText(from startDate: Date, to endDate: Date) -> String {
    let elapsedSeconds = max(Int(endDate.timeIntervalSince(startDate)), 0)
    if elapsedSeconds < 60 {
      return "\(elapsedSeconds)초 전"
    }
    if elapsedSeconds < 60 * 60 {
      return "\(elapsedSeconds / 60)분 전"
    }
    return "\(elapsedSeconds / 60 / 60)시간 전"
  }

  private func elapsedTimeAccessibilityLabel(from startDate: Date, to endDate: Date) -> String {
    "마지막 업데이트, \(elapsedTimeText(from: startDate, to: endDate))"
  }

  private var boardingPointSelectionMessage: String? {
    switch store.boardingPointSelection {
    case .locating:
      return "현재 위치를 확인하고 있습니다."
    case .locationPermissionDenied:
      return "위치 권한이 없습니다.\n상단에서 탑승 지점을 선택해주세요."
    case .locationUnavailable:
      return "현재 위치를 확인할 수 없습니다.\n상단에서 탑승 지점을 선택해주세요."
    case .noSelectedRoutes:
      return "선택한 버스 노선이 없습니다.\n탑승 지점을 편집해 노선을 선택하세요."
    case .selected:
      return nil
    }
  }
}

private struct CurrentBoardingPointNavigationTitleView: View {
  @Bindable var store: StoreOf<CurrentBoardingPointFeature>
  let maximumWidth: CGFloat
  @AccessibilityFocusState private var selectorFocused: Bool
  @FocusState private var keyboardFocused: Bool

  var body: some View {
    Button {
      store.send(.boardingPointSelectorTapped)
    } label: {
      HStack(spacing: r.dimen.spacingXSmall) {
        DashIcon(.location, size: 18)
          .foregroundStyle(.white)
          .frame(width: 32, height: 32)
          .background(r.color.brandMint, in: Circle())
        boardingPointTitleLabel
      }
      .padding(.leading, 6)
      .padding(.trailing, 4)
      .padding(.vertical, 5)
      .frame(maxWidth: maximumWidth, alignment: .leading)
    }
    .buttonStyle(DashSelectorButtonStyle())
    .disabled(!store.canOpenBoardingPointMenu)
    .accessibilityLabel("\(title), 탑승 지점 선택")
    .accessibilityValue(store.isBoardingPointMenuExpanded ? "펼쳐짐" : "접힘")
    .accessibilityFocused($selectorFocused)
    .focused($keyboardFocused)
    .onChange(of: store.isBoardingPointMenuExpanded) { _, expanded in
      guard !expanded else { return }
      selectorFocused = true
      keyboardFocused = true
    }
  }

  private var title: String {
    switch store.boardingPointSelection {
    case .locating:
      "위치 확인 중…"
    case .locationPermissionDenied:
      "위치 권한 없음"
    case .locationUnavailable:
      "위치 확인 불가"
    case .noSelectedRoutes:
      "선택 노선 없음"
    case let .selected(boardingPointID):
      store.boardingPoints.first { $0.id == boardingPointID }?.name ?? ""
    }
  }

  private var boardingPointTitleLabel: some View {
    HStack(spacing: 0) {
      Text(title)
        .font(r.font.screenTitle)
        .foregroundStyle(boardingPointTitleColor)
        .lineLimit(1)
        .fixedSize(horizontal: false, vertical: true)
      if store.canOpenBoardingPointMenu {
        Spacer()
          .frame(width: r.dimen.spacingXXSmall)
        DashIcon(.next, size: 16)
          .rotationEffect(.degrees(store.isBoardingPointMenuExpanded ? -90 : 90))
          .foregroundStyle(r.color.textSecondary)
      }
      Spacer()
        .frame(width: r.dimen.spacingXSmall)
    }
  }

  private var boardingPointTitleColor: Color {
    switch store.boardingPointSelection {
    case .selected:
      return r.color.textPrimary
    case .locating, .locationPermissionDenied, .locationUnavailable, .noSelectedRoutes:
      return r.color.textSecondary
    }
  }
}

private struct CurrentBoardingPointNavigationTrailingView: View {
  let store: StoreOf<CurrentBoardingPointFeature>

  var body: some View {
    HStack(spacing: 0) {
      Button {
        store.send(.editButtonTapped)
      } label: {
        DashIcon(.edit)
          .frame(
            width: r.dimen.minimumTouchTarget,
            height: r.dimen.minimumTouchTarget
          )
      }
      .foregroundStyle(r.color.textSecondary)
      .buttonStyle(.plain)
      .disabled(store.boardingPointIsNotAvailable)
      .accessibilityLabel("편집")
      Button {
        store.send(.listButtonTapped)
      } label: {
        DashIcon(.list)
          .frame(
            width: r.dimen.minimumTouchTarget,
            height: r.dimen.minimumTouchTarget
          )
      }
      .foregroundStyle(r.color.textSecondary)
      .buttonStyle(.plain)
      .accessibilityLabel("목록")
    }
  }
}

#Preview("Light") {
  NavigationStack {
    CurrentBoardingPointView(
      store: Store(initialState: .preview) {
        CurrentBoardingPointFeature()
      }
    )
  }
  .preferredColorScheme(.light)
}

#Preview("Dark") {
  NavigationStack {
    CurrentBoardingPointView(
      store: Store(initialState: .preview) {
        CurrentBoardingPointFeature()
      }
    )
  }
  .preferredColorScheme(.dark)
}

private extension CurrentBoardingPointFeature.State {
  static var preview: Self {
    var state = Self()
    state.boardingPointSelection = .selected(BoardingPoint.suwonStation.id)
    state.hasRequestedInitialLocation = true
    state.hasLoadedConfiguration = true
    state.boardingPoints = [.suwonStation, .theHyundaiSeoul]
    state.upcomingBuses = [
      UpcomingBus(
        boardingPoint: .suwonStation,
        busStop: .suwonStationExit7Outer,
        busRoute: .route13,
        timeIntervalUntilArrival: 2 * 60
      ),
      UpcomingBus(
        boardingPoint: .suwonStation,
        busStop: .suwonStationExit7Outer,
        busRoute: .route13_4,
        timeIntervalUntilArrival: 7 * 60
      ),
      UpcomingBus(
        boardingPoint: .suwonStation,
        busStop: .suwonStationExit7Inner,
        busRoute: .route13_1,
        timeIntervalUntilArrival: 12 * 60
      ),
      UpcomingBus(
        boardingPoint: .suwonStation,
        busStop: .suwonStationExit7Inner,
        busRoute: .route13_5,
        timeIntervalUntilArrival: 26 * 60
      ),
    ]
    state.lastUpdatedAt = .now.addingTimeInterval(-12)
    return state
  }
}
