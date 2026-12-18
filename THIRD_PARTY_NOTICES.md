# Third-party notices

This app bundles, or contains code adapted from, the following third-party software.

## Kyant0/AndroidLiquidGlass — Backdrop and Shapes

- Libraries: `io.github.kyant0:backdrop`, `io.github.kyant0:shapes`
- Adapted sample code: the Liquid Glass tab bar and its gesture helpers in
  `app/src/main/java/com/androidexpert35/audiophilemusicplayer/presentation/screen/common/components/`
  (`AppBottomNavBar.kt` and `liquidglass/`), derived from the library's catalog app.
- Source: https://github.com/Kyant0/AndroidLiquidGlass
- Copyright Kyant
- License: Apache License, Version 2.0 — https://www.apache.org/licenses/LICENSE-2.0

Changes made to the adapted code: integrated with this app's navigation and theme,
tap vs. drag vs. cancel handling, first-selection snap, Android `SystemClock` timing,
and shared glass tokens.
