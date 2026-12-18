# Third-party notices

This app bundles, or contains code adapted from, the following third-party software.

## Kyant0/AndroidLiquidGlass — Backdrop and Shapes

- Libraries: `io.github.kyant0:backdrop`, `io.github.kyant0:shapes`
- Adapted sample code: the Liquid Glass tab bar, button, slider and their gesture helpers in
  `app/src/main/java/com/androidexpert35/audiophilemusicplayer/presentation/screen/common/components/`
  (`AppBottomNavBar.kt` and `liquidglass/`, including `LiquidGlassButton.kt` from the
  catalog's `LiquidButton` and `LiquidGlassSlider.kt` from its `LiquidSlider`), derived from
  the library's catalog app.
- Source: https://github.com/Kyant0/AndroidLiquidGlass
- Copyright Kyant
- License: Apache License, Version 2.0 — https://www.apache.org/licenses/LICENSE-2.0

Changes made to the adapted code: integrated with this app's navigation and theme,
tap vs. drag vs. cancel handling, first-selection snap, Android `SystemClock` timing,
shared glass tokens, a fixed-length press swell, accessibility semantics (button role,
slider progress + `setProgress`), RTL mirroring and seek commit/cancel callbacks.
