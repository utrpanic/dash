import DashDomain
import SwiftUI

struct DashBoardingPointMenu: View {
  static let dim = 0.32
  let expanded: Bool
  let points: [BoardingPoint]
  let currentID: String?
  let onSelect: (BoardingPoint) -> Void
  let onDismiss: () -> Void
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  @AccessibilityFocusState private var focusedID: String?
  @FocusState private var keyboardID: String?
  @State private var entered = false

  var body: some View {
    ZStack(alignment: .topLeading) {
      if expanded {
        Color.black
          .opacity(entered || reduceMotion ? Self.dim : 0)
          .animation(reduceMotion ? nil : .linear(duration: 0.14), value: entered)
          .ignoresSafeArea(edges: [.bottom, .horizontal])
          .onTapGesture(perform: onDismiss)
          .accessibilityHidden(true)
        GeometryReader { geometry in
          ScrollView {
            VStack(alignment: .leading, spacing: r.dimen.spacingXSmall) {
              ForEach(points.enumerated(), id: \.element.id) { index, point in
                label(point, index: index)
              }
            }
            .padding(.vertical, r.dimen.spacingXSmall)
            .padding(.trailing, r.dimen.spacingMedium)
            .frame(maxWidth: .infinity, minHeight: geometry.size.height, alignment: .topLeading)
            .background {
              Color.clear.contentShape(Rectangle()).onTapGesture(perform: onDismiss)
            }
          }
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollIndicators(.hidden)
        .accessibilityAction(.escape, onDismiss)
        .onKeyPress(.escape) {
          onDismiss()
          return .handled
        }
        .onAppear {
          entered = true
          let target = points.first { $0.id == currentID } ?? points.first
          focusedID = target?.id
          keyboardID = target?.id
        }
      }
    }
    .allowsHitTesting(expanded)
    .animation(expanded || reduceMotion ? nil : .linear(duration: 0.12), value: expanded)
    .onChange(of: expanded) { _, value in
      if !value { entered = false }
    }
  }

  private func label(_ point: BoardingPoint, index: Int) -> some View {
    let selected = point.id == currentID
    let visible = entered || reduceMotion
    return Button {
      if selected { onDismiss() } else { onSelect(point) }
    } label: {
      Text(point.name)
        .font(selected ? r.font.selectedRowTitle : r.font.rowTitle)
        .foregroundStyle(r.color.textPrimary)
        .multilineTextAlignment(.leading)
        .fixedSize(horizontal: false, vertical: true)
        .padding(.leading, 18)
        .padding(.trailing, 28)
        .padding(.vertical, r.dimen.rowVerticalPadding)
        .background(r.color.brandMint.opacity(selected ? r.opacity.selectionBackground : 0))
        .background(r.color.surface)
        .clipShape(UnevenRoundedRectangle(
          bottomTrailingRadius: r.dimen.surfaceRadius, topTrailingRadius: r.dimen.surfaceRadius
        ))
        .overlay(alignment: .leading) {
          if selected { r.color.brandMint.frame(width: r.dimen.selectionRailWidth) }
        }
        .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(selected ? .isSelected : [])
    .accessibilityFocused($focusedID, equals: point.id)
    .focused($keyboardID, equals: point.id)
    .visualEffect { content, proxy in
      content.offset(x: visible ? 0 : -proxy.size.width)
    }
    .animation(
      reduceMotion ? nil : .timingCurve(0.18, 0.8, 0.22, 1, duration: 0.2)
        .delay(Double(min(index, 5)) * 0.032),
      value: visible
    )
  }
}
