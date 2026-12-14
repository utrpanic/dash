import SwiftUI

enum r {
  enum color {
    static let destructive = Color(red: 216 / 255.0, green: 47 / 255.0, blue: 56 / 255.0)
    static let background = Color("background", bundle: .module)
    static let brandMint = Color("brand-mint", bundle: .module)
    static let textPrimary = Color("text-primary", bundle: .module)
    static let textSecondary = Color("text-secondary", bundle: .module)
    static let shadow = Color("shadow", bundle: .module)
    static let surface = Color("surface", bundle: .module)

    static func stopMarker(selected: Bool) -> (foreground: Color, background: Color) {
      selected ? (Color(white: 17 / 255.0), brandMint) : (surface, textSecondary)
    }
  }

  enum font {
    static let screenTitle = Font.system(.title2, weight: .regular).scaled(by: 24.0 / 22)
    static let sectionTitle = Font.system(.headline, weight: .semibold)
    static let input = Font.system(.body, weight: .regular).scaled(by: 20.0 / 17)
    static let rowTitle = Font.system(.body, weight: .medium).scaled(by: 20.0 / 17)
    static let selectedRowTitle = Font.system(.body, weight: .semibold).scaled(by: 20.0 / 17)
    static let routeTileNumber = Font.system(.title2, weight: .semibold).scaled(by: 23.0 / 22)
    static let body = Font.system(.body, weight: .regular).scaled(by: 16.0 / 17)
    static let metadata = Font.system(.subheadline, weight: .regular).scaled(by: 14.0 / 15)
    static let caption = Font.system(.caption, weight: .regular)
    static let navigationAction = Font.system(.headline, weight: .semibold)
    static let iconSmall = Font.system(size: 16, weight: .semibold)
    static let iconMedium = Font.system(size: 18, weight: .semibold)
    static let arrivalRoute = Font.system(.largeTitle, weight: .semibold).scaled(by: 40.0 / 34)
    static let arrivalValue = Font.system(.largeTitle, weight: .regular).scaled(by: 48.0 / 34)
  }

  enum dimen {
    static let spacingXXSmall: CGFloat = 4
    static let spacingXSmall: CGFloat = 8
    static let spacingSmall: CGFloat = 12
    static let spacingMedium: CGFloat = 16
    static let spacingLarge: CGFloat = 24
    static let spacingXLarge: CGFloat = 32

    static let minimumTouchTarget: CGFloat = 44
    static let textFieldHeight: CGFloat = 52
    static let primaryButtonHeight: CGFloat = 56
    static let utilityButtonSize: CGFloat = 64
    static let compactRowMinHeight: CGFloat = 56
    static let standardRowMinHeight: CGFloat = 72
    static let richRowMinHeight: CGFloat = 88
    static let editStopRowMinHeight: CGFloat = 116
    static let arrivalCardMinHeight: CGFloat = 132
    static let dialogMinHeight: CGFloat = 176
    static let rowVerticalPadding: CGFloat = 14
    static let selectionRailWidth: CGFloat = 4
    static let selectionTileMinWidth: CGFloat = 96
    static let selectionTileMinHeight: CGFloat = 68
    static let selectionTileIndicatorSize: CGFloat = 18
    static let mapMarkerSize: CGFloat = 32
    static let listMarkerSize: CGFloat = 48
    static let mapMarkerBorderWidth: CGFloat = 2
    static let floatingShadowRadius: CGFloat = 8
    static let floatingShadowYOffset: CGFloat = 3
    static let overlayShadowRadius: CGFloat = 8
    static let overlayShadowYOffset: CGFloat = 2

    static let controlRadius: CGFloat = 12
    static let surfaceRadius: CGFloat = 16
  }

  enum opacity {
    static let selectionBackground = 0.08
    static let disabled = 0.45
    static let divider = 0.25
    static let floatingShadow = 0.12
    static let overlayShadow = 0.10
    static let mapMarkerBorder = 0.8
    static let pressed = 0.8
  }
}
