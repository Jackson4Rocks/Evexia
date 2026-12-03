# Third-party notices and provenance

This export combines four different bodies of work. They are not under one
licence; check each before shipping.

## 1. BitChord — GPL-3.0

The bar integration and the app-specific adaptation were extracted from
**BitChord** (`com.music.bitchord`), which is distributed under the GNU General
Public License, version 3. See `LICENSE` (the full GPL-3.0 text).

Files derived from BitChord:

- `LiquidGlassConfig.kt`
- `LiquidGlassModifiers.kt`
- `LiquidGlassBar.kt`
- `LiquidGlassHost.kt`
- `tabbar/FloatingTabBar.kt` (BitChord's modifications)
- `tabbar/GlassSelectionPill.kt` (BitChord's rendering/integration)
- `haptics/Haptics.kt` (BitChord's haptic vocabulary and motor backend)

BitChord's bar in turn credits **EchoMusicApp/Echo-Music** (`AppFloatingNavBar`
and `FloatingMiniPlayer`, GPL-3.0), and the glass integration is adapted from
Echo Music's `GlassEffectConfig` / `Modifier.liquidGlass` (GPL-3.0).

**Consequence:** distributing these files in a closed-source app requires the
whole app to comply with GPL-3.0. If that is not acceptable, use only the
Apache-2.0 backdrop engine and the MIT motion constants as references, and
replace the GPL-3.0 bar/integration code with an independent implementation.

## 2. Kyant0/backdrop — Apache-2.0

`backdrop/` is vendored from **Kyant0/backdrop v2.0.0**
(`io.github.kyant0:backdrop`), https://github.com/Kyant0/backdrop
Copyright 2025 Kyant0, Apache License 2.0. See `LICENSES/Apache-2.0.txt`.

The upstream KMP expect/actual declarations were merged into one Android source
set and the package was renamed to `com.liquidglass.bar.backdrop`. BitChord also
added a backdrop resolution scale for cheaper effect rendering. Those
modifications remain under the same Apache-2.0 terms.

The AGSL shader strings in `backdrop/internal/Shaders.kt` carry their own
Apache-2.0 header from the upstream project.

## 3. FloatingTabBar — Apache-2.0

`tabbar/FloatingTabBar.kt` is based on **FloatingTabBar v1.0.1** by
**Elyes Mansour**, https://github.com/elyesmansour/compose-floating-tab-bar,
Apache License 2.0. See `LICENSES/Apache-2.0.txt`.

Modifications (package rename, Row/Column layout, centred iOS-26 cluster,
centre-aligned fold, composable modifier factory, and the liquid-glass
selection pill) are the work described in the file header. The file is
distributed here as part of the BitChord/GPL-3.0 export as well; the upstream
Apache-2.0 grant still applies to the upstream portions.

## 4. liquid_glass_easy — MIT

The **selection-pill motion** in `tabbar/GlassSelectionPill.kt` — travel spring,
held lift, acceleration squash, glass-to-flat hand-off and their constants — is
ported from **liquid_glass_easy** `LiquidGlassAnimatedNavBar` and
`LiquidGlassLensMotion` (pub.dev/packages/liquid_glass_easy, 4.3.4),
Copyright (c) 2025 **Ahmed Gamil**, MIT License. See `LICENSES/MIT.txt`.

The rendering around that motion (backdrop export, lens composition, flat-pill
hand-off) is BitChord's own and remains GPL-3.0.

---

## Upstream links

- BitChord: https://github.com/kushagrasinghx/BitChord
- Echo Music: https://github.com/EchoMusicApp/Echo-Music
- Kyant0/backdrop: https://github.com/Kyant0/backdrop
- compose-floating-tab-bar: https://github.com/elyesmansour/compose-floating-tab-bar
- liquid_glass_easy: https://pub.dev/packages/liquid_glass_easy
