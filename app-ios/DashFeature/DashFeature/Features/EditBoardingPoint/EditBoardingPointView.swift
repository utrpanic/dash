import ComposableArchitecture
import DashDomain
import Foundation
import SwiftUI

struct EditBoardingPointView: View {
  let store: StoreOf<EditBoardingPointFeature>
  @FocusState private var nameFocused: Bool

  var body: some View {
    ZStack {
      r.color.background
        .ignoresSafeArea()

      ScrollView {
        VStack(alignment: .leading, spacing: r.dimen.spacingLarge) {
          nameSection
          busStopsSection
        }
        .padding(.vertical, r.dimen.spacingLarge)
      }
      .scrollIndicators(.hidden)
      .scrollDismissesKeyboard(.interactively)
      .safeAreaInset(edge: .bottom, spacing: 0) {
        if !store.isCreatingBoardingPoint {
          deleteBoardingPointButton
            .padding(.bottom, r.dimen.spacingLarge)
            .background(r.color.background)
        }
      }
    }
    .dashDetailBar(store.isCreatingBoardingPoint ? "탑승 지점 추가" : "탑승 지점 편집") {
      Button {
        store.send(.saveButtonTapped)
      } label: {
        Text("저장")
          .font(r.font.navigationAction)
          .foregroundStyle(r.color.brandMint)
          .frame(minWidth: r.dimen.minimumTouchTarget)
          .frame(minHeight: r.dimen.minimumTouchTarget)
          .contentShape(Rectangle())
      }
      .buttonStyle(.plain)
      .disabled(trimmedName.isEmpty)
      .opacity(trimmedName.isEmpty ? r.opacity.disabled : 1)
      .accessibilityHint("변경한 탑승 지점을 저장합니다")
    }
    .fullScreenCover(isPresented: Binding(
      get: { store.deleteConfirmation != nil },
      set: { if !$0 && store.deleteConfirmation != nil { store.send(.deleteConfirmationCancelled) } }
    )) {
      DashActionDialog(
        title: "탑승 지점을 삭제할까요?",
        message: deleteConfirmationMessage,
        cancelTitle: "취소", confirmTitle: "탑승 지점 삭제", destructive: true,
        cancel: { store.send(.deleteConfirmationCancelled) },
        confirm: { store.send(.deleteConfirmationConfirmed) }
      )
    }
  }

  private var nameSection: some View {
    VStack(alignment: .leading, spacing: r.dimen.spacingXSmall) {
      Text("이름")
        .font(r.font.metadata)
        .fontWeight(.medium)
        .foregroundStyle(r.color.textSecondary)

      TextField(
        "탑승 지점 이름",
        text: Binding(
          get: { store.name },
          set: { store.send(.nameChanged($0)) }
        ),
        prompt: Text("탑승 지점 이름").foregroundColor(r.color.textSecondary)
      )
      .focused($nameFocused)
      .font(r.font.input)
      .foregroundStyle(r.color.textPrimary)
      .padding(.horizontal, r.dimen.spacingMedium)
      .frame(minHeight: r.dimen.textFieldHeight)
      .background(
        r.color.surface,
        in: RoundedRectangle(
          cornerRadius: r.dimen.controlRadius,
          style: .continuous
        )
      )
      .overlay {
        RoundedRectangle(
          cornerRadius: r.dimen.controlRadius,
          style: .continuous
        )
        .stroke(
          nameFocused ? r.color.brandMint : r.color.textSecondary.opacity(r.opacity.divider),
          lineWidth: 1
        )
      }
      .textInputAutocapitalization(.never)
      .accessibilityLabel("탑승 지점 이름")
    }
    .padding(.horizontal, r.dimen.spacingMedium)
  }

  private var busStopsSection: some View {
    VStack(alignment: .leading, spacing: r.dimen.spacingSmall) {
      DashSectionHeader("정류장") {
        Text("\(busStops.count)개 · \(selectedRouteCount)개 노선")
          .font(r.font.metadata)
          .foregroundStyle(r.color.textSecondary)
      }
      .padding(.horizontal, r.dimen.spacingMedium)

      VStack(spacing: 0) {
        DashListDivider()
        ForEach(busStops) { busStop in
          busStopRow(busStop)
          DashListDivider()
        }
        addBusStopButton
        DashListDivider()
      }
      .frame(maxWidth: .infinity)
    }
  }

  private func busStopRow(_ busStop: BusStop) -> some View {
    DashFlatListRow(minHeight: r.dimen.editStopRowMinHeight) {
      Button {
        store.send(.busStopTapped(busStop.id))
      } label: {
        HStack(spacing: r.dimen.spacingSmall) {
          DashRowSummary {
            Text(busStop.name)
              .font(r.font.rowTitle)
              .foregroundStyle(r.color.textPrimary)
              .multilineTextAlignment(.leading)

            Text(verbatim: "정류장 번호 \(busStop.id.stopID)")
              .font(r.font.metadata)
              .foregroundStyle(r.color.textSecondary)

            HStack(alignment: .firstTextBaseline, spacing: r.dimen.spacingXSmall) {
              Text("선택 노선")
                .font(r.font.metadata)
                .fontWeight(.medium)
                .foregroundStyle(r.color.brandMint)

              Text(routeSummary(for: busStop))
                .font(r.font.metadata)
                .foregroundStyle(r.color.textSecondary)
                .multilineTextAlignment(.leading)
            }
          }
          .frame(maxWidth: .infinity, alignment: .leading)

          DashIcon(.next, size: 16)
            .foregroundStyle(r.color.textSecondary)
            .accessibilityHidden(true)
        }
        .contentShape(Rectangle())
      }
      .buttonStyle(.plain)
      .accessibilityLabel(busStopAccessibilityLabel(busStop))
      .accessibilityHint("버스 노선 선택 화면을 엽니다")
    } trailing: {
      Button(role: .destructive) {
        store.send(.busStopDeleteButtonTapped(busStop.id))
      } label: {
        DashIcon(.trash)
          .foregroundStyle(r.color.textSecondary)
          .frame(
            width: r.dimen.minimumTouchTarget,
            height: r.dimen.minimumTouchTarget
          )
      }
      .buttonStyle(.plain)
      .accessibilityLabel("\(busStop.name) 정류장 삭제")
    }
  }

  private var addBusStopButton: some View {
    Button {
      store.send(.addBusStopButtonTapped)
    } label: {
      DashFlatListRow(minHeight: r.dimen.compactRowMinHeight) {
        HStack(spacing: 4) { DashIcon(.plus, size: 18); Text("정류장 추가") }
          .font(r.font.sectionTitle)
          .foregroundStyle(r.color.brandMint)
          .frame(maxWidth: .infinity, alignment: .center)
      } trailing: {
        EmptyView()
      }
    }
    .buttonStyle(.plain)
    .accessibilityHint("정류장 추가 화면을 엽니다")
  }

  private var deleteBoardingPointButton: some View {
    Button("탑승 지점 삭제", role: .destructive) {
      store.send(.deleteBoardingPointButtonTapped)
    }
    .font(r.font.body)
    .foregroundStyle(r.color.destructive)
    .frame(maxWidth: .infinity)
    .frame(minHeight: r.dimen.minimumTouchTarget)
    .buttonStyle(.plain)
    .disabled(!store.canDeleteBoardingPoint)
    .opacity(store.canDeleteBoardingPoint ? 1 : r.opacity.disabled)
    .accessibilityHint("확인 후 탑승 지점을 삭제합니다")
    .padding(.horizontal, r.dimen.spacingMedium)
  }

  private var busStops: [BusStop] {
    store.routes.keys.sorted {
      let comparison = $0.name.localizedStandardCompare($1.name)
      if comparison == .orderedSame {
        return $0.id.stopID < $1.id.stopID
      }
      return comparison == .orderedAscending
    }
  }

  private var selectedRouteCount: Int {
    store.routes.values.reduce(0) { $0 + $1.count }
  }

  private func routeNumbers(for busStop: BusStop) -> [String] {
    (store.routes[busStop] ?? [])
      .map(\.number)
      .sorted { $0.localizedStandardCompare($1) == .orderedAscending }
  }

  private func routeSummary(for busStop: BusStop) -> String {
    let routeNumbers = routeNumbers(for: busStop)
    return routeNumbers.isEmpty ? "없음" : routeNumbers.joined(separator: ", ")
  }

  private func busStopAccessibilityLabel(_ busStop: BusStop) -> String {
    let components = [
      busStop.name,
      "정류장 번호 \(busStop.id.stopID)",
      "선택 노선 \(routeSummary(for: busStop))",
    ]
    return components.joined(separator: ", ")
  }

  private var trimmedName: String {
    store.name.trimmingCharacters(in: .whitespacesAndNewlines)
  }

  private var deleteConfirmationMessage: String {
    switch store.deleteConfirmation {
    case .boardingPoint:
      return "‘\(displayName)’ 탑승 지점이 삭제됩니다."
    case nil:
      return ""
    }
  }

  private var displayName: String {
    trimmedName.isEmpty ? store.boardingPoint.name : trimmedName
  }
}

#Preview {
  NavigationStack {
    EditBoardingPointView(
      store: Store(initialState: EditBoardingPointFeature.State(boardingPoint: .suwonStation)) {
        EditBoardingPointFeature()
      }
    )
  }
}
