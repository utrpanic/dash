import SwiftUI

struct DashPrimaryButtonStyle: ButtonStyle {
  var isFloating = false

  func makeBody(configuration: Configuration) -> some View {
    configuration.label
      .font(r.font.navigationAction)
      .foregroundStyle(.white)
      .frame(maxWidth: .infinity)
      .frame(minHeight: r.dimen.primaryButtonHeight)
      .background(
        r.color.brandMint,
        in: RoundedRectangle(
          cornerRadius: r.dimen.controlRadius,
          style: .continuous
        )
      )
      .opacity(configuration.isPressed ? r.opacity.pressed : 1)
      .shadow(
        color: isFloating
          ? r.color.shadow.opacity(r.opacity.floatingShadow)
          : .clear,
        radius: r.dimen.floatingShadowRadius,
        y: r.dimen.floatingShadowYOffset
      )
  }
}

struct DashListDivider: View {
  var body: some View {
    Divider()
      .overlay(r.color.textSecondary.opacity(r.opacity.divider))
  }
}

struct DashRowSummary<Content: View>: View {
  @ScaledMetric(relativeTo: .body) private var spacing = r.dimen.spacingXSmall
  private let content: Content

  init(@ViewBuilder content: () -> Content) {
    self.content = content()
  }

  var body: some View {
    VStack(alignment: .leading, spacing: spacing) { content }
      .fixedSize(horizontal: false, vertical: true)
  }
}

struct DashFlatListRow<Content: View, Trailing: View>: View {
  let isSelected: Bool
  let minHeight: CGFloat
  private let content: Content
  private let trailing: Trailing

  init(
    isSelected: Bool = false,
    minHeight: CGFloat = r.dimen.standardRowMinHeight,
    @ViewBuilder content: () -> Content,
    @ViewBuilder trailing: () -> Trailing
  ) {
    self.isSelected = isSelected
    self.minHeight = minHeight
    self.content = content()
    self.trailing = trailing()
  }

  var body: some View {
    HStack(spacing: r.dimen.spacingXSmall) {
      content
      trailing
    }
    .padding(.horizontal, r.dimen.spacingMedium)
    .padding(.vertical, r.dimen.rowVerticalPadding)
    .frame(minHeight: minHeight)
    .frame(maxWidth: .infinity)
    .background {
      if isSelected {
        ZStack(alignment: .leading) {
          r.color.brandMint.opacity(r.opacity.selectionBackground)
          Rectangle()
            .fill(r.color.brandMint)
            .frame(width: r.dimen.selectionRailWidth)
        }
      }
    }
  }
}

struct DashSelectableTile<Content: View>: View {
  let isSelected: Bool
  private let content: Content

  init(
    isSelected: Bool,
    @ViewBuilder content: () -> Content
  ) {
    self.isSelected = isSelected
    self.content = content()
  }

  var body: some View {
    DashGroupedSurface {
      ZStack(alignment: .topTrailing) {
        DashTileLabelLayout {
          content
        }

        if isSelected {
          ZStack {
            Circle()
              .fill(r.color.brandMint)
            Image(systemName: "checkmark")
              .font(.system(size: 12, weight: .semibold))
              .foregroundStyle(.white)
          }
          .frame(
            width: r.dimen.selectionTileIndicatorSize,
            height: r.dimen.selectionTileIndicatorSize
          )
          .padding(r.dimen.spacingXXSmall)
          .accessibilityHidden(true)
        }
      }
      .background(isSelected ? r.color.brandMint.opacity(r.opacity.selectionBackground) : .clear)
    }
  }
}

// Keep the label centered. Reserve vertical space only when it reaches the check's column.
private struct DashTileLabelLayout: Layout {
  func sizeThatFits(
    proposal: ProposedViewSize, subviews: Subviews, cache: inout ()
  ) -> CGSize {
    guard let label = subviews.first else { return .zero }
    let inset = r.dimen.spacingXSmall
    let idealWidth = label.sizeThatFits(.unspecified).width + 2 * inset
    let preferredWidth = max(r.dimen.selectionTileMinWidth, idealWidth)
    let proposedWidth = proposal.width ?? preferredWidth
    let width = proposedWidth.isFinite ? proposedWidth : preferredWidth
    guard width > 0 else { return .zero }
    let availableWidth = max(0, width - 2 * inset)
    let labelSize = label.sizeThatFits(ProposedViewSize(width: availableWidth, height: nil))
    let sideSpace = (width - labelSize.width) / 2
    let checkEdge = r.dimen.spacingXXSmall + r.dimen.selectionTileIndicatorSize
    let verticalInset = sideSpace < checkEdge ? checkEdge : inset
    let naturalHeight = max(r.dimen.selectionTileMinHeight, labelSize.height + 2 * verticalInset)
    let proposedHeight = proposal.height ?? naturalHeight
    let height = proposedHeight.isFinite ? max(naturalHeight, proposedHeight) : naturalHeight
    return CGSize(width: width, height: height)
  }

  func placeSubviews(
    in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()
  ) {
    subviews.first?.place(
      at: CGPoint(x: bounds.midX, y: bounds.midY), anchor: .center,
      proposal: ProposedViewSize(width: max(0, bounds.width - 2 * r.dimen.spacingXSmall), height: nil)
    )
  }
}

// A longer actual label can reduce the column count. Changing text size alone does not.
struct DashTileGrid: Layout {
  private let gap = r.dimen.spacingSmall

  private func rows(width: CGFloat, subviews: Subviews) -> (columns: Int, cell: CGSize) {
    let widest = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
    let minimumWidth = max(r.dimen.selectionTileMinWidth, widest)
    let fittingColumns = ((width + gap) / (minimumWidth + gap)).rounded(.down)
    let columns = max(1, Int(exactly: fittingColumns) ?? subviews.count)
    let cellWidth = max(0, (width - CGFloat(columns - 1) * gap) / CGFloat(columns))
    let proposal = ProposedViewSize(width: cellWidth, height: nil)
    let height = subviews.map { $0.sizeThatFits(proposal).height }.max() ?? 0
    return (columns, CGSize(width: cellWidth, height: height))
  }

  func sizeThatFits(
    proposal: ProposedViewSize, subviews: Subviews, cache: inout ()
  ) -> CGSize {
    guard !subviews.isEmpty else { return .zero }
    let proposedWidth = proposal.width ?? r.dimen.selectionTileMinWidth
    let width = proposedWidth.isFinite ? proposedWidth : subviews.reduce(CGFloat.zero) {
      $0 + $1.sizeThatFits(.unspecified).width
    } + CGFloat(subviews.count - 1) * gap
    guard width > 0 else { return .zero }
    let (columns, cell) = rows(width: width, subviews: subviews)
    let count = 1 + (subviews.count - 1) / columns
    return CGSize(width: width, height: CGFloat(count) * cell.height + CGFloat(count - 1) * gap)
  }

  func placeSubviews(
    in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()
  ) {
    guard bounds.width.isFinite, bounds.width > 0 else { return }
    let (columns, cell) = rows(width: bounds.width, subviews: subviews)
    for (index, tile) in subviews.enumerated() {
      let x = bounds.minX + CGFloat(index % columns) * (cell.width + gap)
      let y = bounds.minY + CGFloat(index / columns) * (cell.height + gap)
      tile.place(at: CGPoint(x: x, y: y), anchor: .topLeading, proposal: ProposedViewSize(cell))
    }
  }
}

struct DashGroupedSurface<Content: View>: View {
  private let content: Content

  init(@ViewBuilder content: () -> Content) {
    self.content = content()
  }

  var body: some View {
    content
      .clipShape(
        RoundedRectangle(
          cornerRadius: r.dimen.surfaceRadius,
          style: .continuous
        )
      )
      .background(
        r.color.surface,
        in: RoundedRectangle(
          cornerRadius: r.dimen.surfaceRadius,
          style: .continuous
        )
      )
      .overlay {
        RoundedRectangle(
          cornerRadius: r.dimen.surfaceRadius,
          style: .continuous
        )
        .strokeBorder(
          r.color.textSecondary.opacity(r.opacity.divider),
          lineWidth: 1
        )
      }
  }
}

struct DashStatusCard<Content: View>: View {
  private let content: Content

  init(@ViewBuilder content: () -> Content) {
    self.content = content()
  }

  var body: some View {
    DashGroupedSurface {
      content
    }
  }
}

struct DashSectionHeader<Trailing: View>: View {
  let title: String
  private let trailing: Trailing

  init(
    _ title: String,
    @ViewBuilder trailing: () -> Trailing
  ) {
    self.title = title
    self.trailing = trailing()
  }

  var body: some View {
    HStack(alignment: .firstTextBaseline) {
      Text(title)
        .font(r.font.sectionTitle)
        .foregroundStyle(r.color.textPrimary)

      Spacer(minLength: r.dimen.spacingSmall)

      trailing
    }
  }
}
