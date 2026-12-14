import SwiftUI
import UIKit

struct DashIcon: View {
  enum Kind { case bus, back, next, plus, edit, trash, list, location, refresh, search, clock }
  let kind: Kind
  let size: CGFloat

  init(_ kind: Kind, size: CGFloat = 22) {
    self.kind = kind
    self.size = size
  }

  var body: some View {
    Canvas { context, bounds in
      context.scaleBy(x: bounds.width / 24, y: bounds.height / 24)
      var path = Path()
      func line(_ points: [(CGFloat, CGFloat)]) {
        guard let first = points.first else { return }
        path.move(to: CGPoint(x: first.0, y: first.1))
        for point in points.dropFirst() { path.addLine(to: CGPoint(x: point.0, y: point.1)) }
      }
      switch kind {
      case .bus:
        path.move(to: CGPoint(x: 5, y: 17))
        path.addLine(to: CGPoint(x: 5, y: 6))
        path.addQuadCurve(to: CGPoint(x: 12, y: 3), control: CGPoint(x: 5, y: 3))
        path.addQuadCurve(to: CGPoint(x: 19, y: 6), control: CGPoint(x: 19, y: 3))
        path.addLine(to: CGPoint(x: 19, y: 17))
        path.addQuadCurve(to: CGPoint(x: 17, y: 19), control: CGPoint(x: 19, y: 19))
        path.addLine(to: CGPoint(x: 7, y: 19))
        path.addQuadCurve(to: CGPoint(x: 5, y: 17), control: CGPoint(x: 5, y: 19))
        path.closeSubpath()
        line([(5, 7), (19, 7)])
        line([(5, 13), (19, 13)])
        line([(8, 16), (9, 16)])
        line([(15, 16), (16, 16)])
        line([(7, 19), (7, 21)])
        line([(17, 19), (17, 21)])
      case .back: line([(15, 5), (8, 12), (15, 19)])
      case .next: line([(9, 5), (16, 12), (9, 19)])
      case .plus:
        line([(12, 4), (12, 20)])
        line([(4, 12), (20, 12)])
      case .edit:
        line([(4, 16), (16, 4), (20, 8), (8, 20), (4, 20), (4, 16)])
        line([(14, 6), (18, 10)])
      case .trash:
        line([(4, 6), (20, 6)])
        line([(6, 6), (7, 21), (17, 21), (18, 6)])
        line([(9, 6), (9, 3), (15, 3), (15, 6)])
        line([(10, 10), (10, 17)])
        line([(14, 10), (14, 17)])
      case .list:
        for y: CGFloat in [6, 12, 18] {
          line([(4, y), (5, y)])
          line([(9, y), (21, y)])
        }
      case .location:
        line([(3, 11), (21, 3), (13, 21), (11, 13), (3, 11)])
        context.fill(path, with: .foreground)
      case .refresh:
        path.addArc(
          center: CGPoint(x: 12.58, y: 12), radius: 8, startAngle: .degrees(-22),
          endAngle: .degrees(22), clockwise: true)
        line([(20, 4), (20, 9), (15, 9)])
      case .search:
        path.addEllipse(in: CGRect(x: 4, y: 4, width: 14, height: 14))
        line([(17, 17), (22, 22)])
      case .clock:
        path.addEllipse(in: CGRect(x: 3, y: 3, width: 18, height: 18))
        line([(12, 6), (12, 12), (16, 14)])
      }
      context.stroke(
        path, with: .foreground,
        style: StrokeStyle(lineWidth: 1.7, lineCap: .round, lineJoin: .round))
    }
    .frame(width: size, height: size)
    .accessibilityHidden(true)
  }
}

struct DashScreenBar<Leading: View, Trailing: View>: View {
  var title: String?
  private let dividerHeight: CGFloat = 1
  @ViewBuilder let leading: () -> Leading
  @ViewBuilder let trailing: () -> Trailing

  @State private var leadingWidth: CGFloat = 0
  @State private var trailingWidth: CGFloat = 0

  var body: some View {
    ZStack {
      if let title {
        Text(title)
          .font(r.font.screenTitle)
          .multilineTextAlignment(.center)
          .padding(.horizontal, max(leadingWidth, trailingWidth) + r.dimen.spacingXXSmall)
          .accessibilityAddTraits(.isHeader)
      }
      HStack(spacing: 8) {
        leading()
          .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { leadingWidth = $0 }
        Spacer(minLength: 0)
        trailing()
          .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { trailingWidth = $0 }
      }
    }
    .padding(.horizontal, r.dimen.spacingMedium)
    .frame(maxWidth: .infinity, minHeight: 56)
    // The home selector reserves its full padding above the divider.
    .padding(.bottom, title == nil ? dividerHeight : 0)
    .foregroundStyle(r.color.textPrimary)
    .background(r.color.background)
    .overlay(alignment: .bottom) {
      Rectangle().fill(r.color.textSecondary.opacity(r.opacity.divider)).frame(height: dividerHeight)
    }
  }
}

private struct DashDetailBar<Trailing: View>: ViewModifier {
  @Environment(\.dismiss) private var dismiss
  let title: String
  @ViewBuilder let trailing: () -> Trailing

  func body(content: Content) -> some View {
    content
      .safeAreaInset(edge: .top, spacing: 0) {
        DashScreenBar(title: title) {
          Button {
            dismiss()
          } label: {
            DashIcon(.back)
              .frame(width: 44, height: 44, alignment: .leading)
              .contentShape(Rectangle())
          }
          .buttonStyle(.plain)
          .accessibilityLabel("뒤로")
        } trailing: {
          trailing()
        }
      }
      .toolbar(.hidden, for: .navigationBar)
      .background(DashEdgeBack { dismiss() })
  }
}

// Keep UIKit's native interactive pop gesture first in line. Supply a fallback
// on navigation controllers that disable the native recognizer with a hidden bar.
private struct DashEdgeBack: UIViewRepresentable {
  let action: () -> Void

  final class Anchor: UIView {
    var action: (() -> Void)?
    weak var installedOn: UIView?
    private lazy var edge = UIScreenEdgePanGestureRecognizer(
      target: self, action: #selector(swiped))

    override func didMoveToWindow() {
      super.didMoveToWindow()
      installedOn?.removeGestureRecognizer(edge)
      installedOn = nil
      guard window != nil else { return }
      var responder: UIResponder? = self
      while let current = responder {
        if let controller = current as? UIViewController, let nav = controller.navigationController
        {
          // Attach to this destination only, so a push cannot leave two handlers active.
          guard
            let destination = sequence(first: controller, next: { $0.parent })
              .first(where: { nav.viewControllers.contains($0) })
          else { break }
          edge.edges = effectiveUserInterfaceLayoutDirection == .rightToLeft ? .right : .left
          if let native = nav.interactivePopGestureRecognizer { edge.require(toFail: native) }
          destination.view.addGestureRecognizer(edge)
          installedOn = destination.view
          break
        }
        responder = current.next
      }
    }
    @objc private func swiped() {
      if edge.state == .ended, abs(edge.translation(in: installedOn).x) > 44 { action?() }
    }
  }
  func makeUIView(context: Context) -> Anchor { Anchor() }
  func updateUIView(_ uiView: Anchor, context: Context) { uiView.action = action }
}

extension View {
  func dashDetailBar<Trailing: View>(
    _ title: String, @ViewBuilder trailing: @escaping () -> Trailing
  ) -> some View {
    modifier(DashDetailBar(title: title, trailing: trailing))
  }
}

struct DashLoadingIndicator: View {
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  var body: some View {
    TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { timeline in
      Circle().trim(from: 0, to: 0.75)
        .stroke(r.color.brandMint, lineWidth: 3)
        .rotationEffect(
          .degrees(
            reduceMotion
              ? 0
              : timeline.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1)
                * 360))
    }
    .frame(width: 24, height: 24)
    .accessibilityElement(children: .ignore)
    .accessibilityLabel("불러오는 중")
  }
}

struct DashActionDialog: View {
  let title: String
  let message: String
  let cancelTitle: String
  let confirmTitle: String
  let destructive: Bool
  let cancel: () -> Void
  let confirm: () -> Void
  @AccessibilityFocusState private var titleFocused: Bool

  var body: some View {
    ZStack {
      Color.black.opacity(0.32).ignoresSafeArea().onTapGesture(perform: cancel)
        .accessibilityHidden(true)
      ScrollView {
        VStack(alignment: .leading, spacing: 12) {
          Text(title).font(r.font.selectedRowTitle).accessibilityAddTraits(.isHeader)
            .accessibilityFocused($titleFocused)
          Text(message).font(r.font.body).foregroundStyle(r.color.textSecondary)
          ViewThatFits(in: .horizontal) {
            HStack(spacing: 0) { buttons }.fixedSize(horizontal: true, vertical: false)
            VStack(alignment: .trailing, spacing: 0) { buttons }
          }
          .frame(maxWidth: .infinity, alignment: .trailing)
          .font(r.font.navigationAction)
          .buttonStyle(.plain)
        }
        .foregroundStyle(r.color.textPrimary)
        .padding(24)
        .frame(minHeight: r.dimen.dialogMinHeight)
      }
      .scrollBounceBehavior(.basedOnSize)
      .fixedSize(horizontal: false, vertical: true)
      .frame(maxWidth: 320)
      .background(r.color.surface, in: RoundedRectangle(cornerRadius: 16))
      .padding(16)
    }
    .accessibilityAction(.escape, cancel)
    .onAppear { titleFocused = true }
    .presentationBackground(.clear)
  }

  @ViewBuilder private var buttons: some View {
    Button(role: .cancel, action: cancel) {
      dialogLabel(cancelTitle)
    }
    .foregroundStyle(r.color.textSecondary)
    Button(role: destructive ? .destructive : nil, action: confirm) {
      dialogLabel(confirmTitle)
    }
    .foregroundStyle(destructive ? r.color.destructive : r.color.brandMint)
  }

  private func dialogLabel(_ value: String) -> some View {
    Text(value)
      .padding(.horizontal, r.dimen.spacingXSmall)
      .frame(minWidth: 48, minHeight: 48)
      .contentShape(Rectangle())
  }
}

struct DashRouteStateView<Content: View>: View {
  @ViewBuilder let content: () -> Content

  var body: some View {
    VStack(spacing: 4, content: content)
      .font(r.font.body)
      .foregroundStyle(r.color.textSecondary)
      .multilineTextAlignment(.center)
      .frame(maxWidth: .infinity)
      .padding(.horizontal, 16)
      .padding(.top, 32)
  }
}
