import ComposableArchitecture
import DashDomain
import Foundation
import SwiftUI

struct BoardingPointsView: View {
  let store: StoreOf<BoardingPointsFeature>

  var body: some View {
    ZStack {
      r.color.background
        .ignoresSafeArea()

      if store.boardingPoints.isEmpty {
        emptyState
      } else {
        boardingPointList
      }
    }
    .dashDetailBar("탑승 지점 목록") {
      Button {
        store.send(.addButtonTapped)
      } label: {
        DashIcon(.plus)
          .foregroundStyle(r.color.brandMint)
          .frame(
            width: r.dimen.minimumTouchTarget,
            height: r.dimen.minimumTouchTarget
          )
      }
      .buttonStyle(.plain)
      .accessibilityLabel("탑승 지점 추가")
    }
    .fullScreenCover(isPresented: Binding(
      get: { store.deleteConfirmation != nil },
      set: { if !$0 && store.deleteConfirmation != nil { store.send(.deleteConfirmationCancelled) } }
    )) {
      DashActionDialog(
        title: "탑승 지점을 삭제할까요?",
        message: store.deleteConfirmation.map { "‘\($0.name)’ 탑승 지점이 삭제됩니다." } ?? "",
        cancelTitle: "취소", confirmTitle: "탑승 지점 삭제", destructive: true,
        cancel: { store.send(.deleteConfirmationCancelled) },
        confirm: { store.send(.deleteConfirmationConfirmed) }
      )
    }
  }

  private var boardingPointList: some View {
    VStack(spacing: 0) {
      ScrollView {
        LazyVStack(spacing: 0) {
          ForEach(store.boardingPoints) { boardingPoint in
            BoardingPointRowView(
              boardingPoint: boardingPoint,
              isSelected: boardingPoint.id == store.selectedBoardingPointID,
              select: {
                store.send(.boardingPointTapped(boardingPoint.id))
              },
              edit: {
                store.send(.editButtonTapped(boardingPoint.id))
              },
              delete: {
                store.send(.deleteButtonTapped(boardingPoint.id))
              },
              canDelete: store.boardingPoints.count > 1
            )
            DashListDivider()
          }
        }
      }
      .scrollIndicators(.hidden)
    }
  }

  private var emptyState: some View {
    VStack(spacing: 8) {
      DashIcon(.bus, size: 24)
        .accessibilityHidden(true)
      Text("등록된 탑승 지점이 없습니다")
        .font(r.font.body)
      Button("탑승 지점 추가") { store.send(.addButtonTapped) }
        .font(r.font.navigationAction)
        .foregroundStyle(r.color.brandMint)
        .frame(minHeight: 44)
        .buttonStyle(.plain)
    }
    .foregroundStyle(r.color.textSecondary)
  }
}

private struct BoardingPointRowView: View {
  let boardingPoint: BoardingPoint
  let isSelected: Bool
  let canDelete: Bool
  let select: () -> Void
  let edit: () -> Void
  let delete: () -> Void

  init(
    boardingPoint: BoardingPoint,
    isSelected: Bool,
    select: @escaping () -> Void,
    edit: @escaping () -> Void,
    delete: @escaping () -> Void,
    canDelete: Bool
  ) {
    self.boardingPoint = boardingPoint
    self.isSelected = isSelected
    self.select = select
    self.edit = edit
    self.delete = delete
    self.canDelete = canDelete
  }

  var body: some View {
    DashFlatListRow(
      isSelected: isSelected,
      minHeight: r.dimen.richRowMinHeight
    ) {
      Button(action: select) {
        DashRowSummary {
          Text(boardingPoint.name)
            .font(
              isSelected
                ? r.font.selectedRowTitle
                : r.font.rowTitle
            )
            .foregroundStyle(r.color.textPrimary)
            .fixedSize(horizontal: false, vertical: true)

          Text("\(routeNumbers.count)개 노선 · \(routeNumbers.joined(separator: ", "))")
            .font(r.font.body)
            .foregroundStyle(r.color.textSecondary)
            .fixedSize(horizontal: false, vertical: true)
            .multilineTextAlignment(.leading)
        }
        .frame(maxWidth: .infinity, minHeight: r.dimen.minimumTouchTarget, alignment: .leading)
        .multilineTextAlignment(.leading)
        .contentShape(Rectangle())
      }
      .buttonStyle(.plain)
      .accessibilityLabel(
        isSelected
          ? "\(boardingPoint.name), 현재 선택됨"
          : boardingPoint.name
      )
      .accessibilityHint("현재 탑승 지점으로 선택합니다")
    } trailing: {
      HStack(spacing: 0) {
        Button(action: edit) {
          DashIcon(.edit)
            .foregroundStyle(r.color.textSecondary)
            .frame(
              width: r.dimen.minimumTouchTarget,
              height: r.dimen.minimumTouchTarget
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(boardingPoint.name) 편집")

        Button(role: .destructive, action: delete) {
          DashIcon(.trash)
            .foregroundStyle(r.color.textSecondary)
            .frame(
              width: r.dimen.minimumTouchTarget,
              height: r.dimen.minimumTouchTarget
            )
        }
        .buttonStyle(.plain)
        .disabled(!canDelete)
        .opacity(canDelete ? 1 : r.opacity.disabled)
        .accessibilityLabel("\(boardingPoint.name) 삭제")
        .accessibilityHint(
          canDelete
            ? "확인 후 탑승 지점을 삭제합니다"
            : "마지막 탑승 지점은 삭제할 수 없습니다"
        )
      }
    }
  }

  private var routeNumbers: [String] {
    Set(boardingPoint.routes.values.flatMap { $0 })
      .map(\.number)
      .sorted {
        $0.localizedStandardCompare($1) == .orderedAscending
      }
  }
}

#Preview {
  NavigationStack {
    BoardingPointsView(
      store: Store(
        initialState: BoardingPointsFeature.State(
          boardingPoints: [
            .suwonStation,
            .homaesilSsangyongApartment,
            .yeongdeungpoStation,
            .theHyundaiSeoul,
          ],
          selectedBoardingPointID: BoardingPoint.suwonStation.id
        )
      ) {
        BoardingPointsFeature()
      }
    )
  }
}
