import SwiftUI
import Testing
@testable import DashFeature

@MainActor
@Test(arguments: [ColorScheme.light, .dark], [false, true])
func stopMarkerLettersRemainLegible(scheme: ColorScheme, selected: Bool) {
  var environment = EnvironmentValues()
  environment.colorScheme = scheme
  let colors = r.color.stopMarker(selected: selected)
  let fg = luminance(colors.foreground.resolve(in: environment))
  let bg = luminance(colors.background.resolve(in: environment))
  let contrast = (max(fg, bg) + 0.05) / (min(fg, bg) + 0.05)
  #expect(contrast >= 4.5)
}

private func luminance(_ color: Color.Resolved) -> Float {
  0.2126 * color.linearRed + 0.7152 * color.linearGreen + 0.0722 * color.linearBlue
}
