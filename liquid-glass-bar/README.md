# Liquid Glass Bar — Android / Jetpack Compose export

A standalone extraction of BitChord's liquid-glass navigation bar: the iOS 26
inline/expanded fold, the travelling glass selection pill, drag-to-change-tab,
the backdrop blur and lens refraction, and the haptic vocabulary that goes with
the motion.

It is **not** a screenshot or a reimplementation. The animation constants and
the render pipeline are the ones used in the app, with BitChord's settings,
song model, player and routing removed.

```text
library/src/main/java/com/liquidglass/bar/
├── LiquidGlassConfig.kt       config + CompositionLocals + theme colours
├── LiquidGlassModifiers.kt    liquidGlass / lightweightLiquidGlass / liquidGlassRim
├── LiquidGlassBar.kt          the bar (tabs + standalone tab + accessory slots)
├── LiquidGlassHost.kt         backdrop recording + scroll wiring helper
├── tabbar/
│   ├── FloatingTabBar.kt      inline/expanded layout + shared elements + scroll fold
│   └── GlassSelectionPill.kt  the pill's motion model, squash and lens
├── haptics/
│   └── Haptics.kt             Select/Tick rhythms and the motor backend
└── backdrop/                  vendored Kyant0/backdrop rendering engine
```

---

## 1. What is preserved

### The bar

- **Expanded shape**: full-width accessory pill over a tab pill, with the last
  tab drawn as its own circle. Default tab glyph 28dp, bar height ~62dp.
- **Inline shape**: the selected tab folds out, the accessory narrows into the
  gap, the standalone circle stays; the row becomes a single 48dp line.
- **Fold animation**: `AnimatedContent` fade plus `SharedTransitionLayout`
  shared elements for the tab group, the selected icon, the standalone tab and
  the accessory. Scrolling down/up past 50dp switches state; the page's
  `nestedScroll` drives it.
- **Selection pill travel** (`GlassPillMotion`):
  - travel spring `stiffness 280`, `damping 31.4`;
  - lift springs `250` with separate X/Y damping `19.0` / `22.1`;
  - material spring `1000` / `63.3`, so the glass arrives before the size
    settles;
  - lift is released at 92% of the journey;
  - glass hand-off `HANDOVER_TAU 0.09`, glass return `GLASS_RETURN_TAU 0.05`;
  - semi-implicit Euler in 1/240s substeps.
- **Acceleration squash** (`PillSquashModel`): the pill position is sampled and
  differentiated twice over a 0.3s window, scaled by `0.00007`, clamped to
  ±12%, eased over 0.18s. A trip deforms one way for the whole journey; a drag
  uses the raw finger force.
- **Drag**: horizontal drag picks the pill up, follows the finger with a 0.05s
  time constant, resists at the ends, fires a `Haptic.Tick` at each boundary and
  settles on the nearest tab.
- **Icon pop**: selected glyph scales 1.08 on a `damping 0.72 / stiffness 320`
  spring. Enter/exit glyphs fade and blur over 150ms with `FastOutSlowInEasing`,
  entering between 50–80% and leaving between 50–80%. The blur is 12dp and is
  `null` at rest (no permanent offscreen layer).

### The material

- Backdrop captured at **0.33 resolution scale** (0.25 in performance mode).
- Saturation **1.5×** (`1 + 0.5 * VIBRANCY`), blur radius **8dp × scale**
  (16dp in performance mode).
- Lens refraction on API 33+: height `0.5 × 48dp`, amount `0.5 × 48dp`, depth
  effect and chromatic aberration.
- Directional rim highlight and drop shadow from the vendored backdrop engine.
- Theme tint: `#FAFAFA` at 40% on light surfaces, `#121212` at 40% on dark.
- Solid fallback on API < 31, or when `reduceDynamicBlur` is on.

### The selection lens

The pill does not refract a screen capture. The tab bar records its own glass
and tab row into `LayerBackdrop`s (`LocalGlassExport`) and the pill composes
page + bar glass + selection fill + tab row, then applies the lens. That means:

- the pill refracts the bar it belongs to, including the glyphs beneath it;
- it stands 9dp taller than the bar while lifted without changing layout;
- it hands back to a plain flat pill on landing, with no cross-fade (the two
  pictures are identical at that point).

---

## 2. Requirements

- Android `minSdk 26`, but the glass material needs **API 31+** for
  `RenderEffect`; the lens needs **API 33+** for runtime shaders. Below 31 the
  bar is still the correct layout and still animates, but paints a flat
  surface.
- Jetpack Compose. The export was taken alongside Compose foundation `1.10.0`
  and the `2024.12.01` BOM. Newer Compose versions should be fine; the vendored
  backdrop was originally pinned because older AARs disagreed with this
  Compose.
- Kotlin 2.x with the Compose compiler plugin.
- No Coil, Haze, Media3, lifecycle or BitChord dependencies.

---

## 3. Add it to an app

### Option A — include the module

Copy `library/` beside your app module and add it to `settings.gradle.kts`:

```kotlin
include(":library")
```

Then in the app module:

```kotlin
dependencies {
    implementation(project(":library"))
}
```

### Option B — copy the sources

Copy `library/src/main/java/com/liquidglass/bar/` into the app's source set.
Keep the `backdrop/` subpackage intact: the engine is not optional.

### Dependencies

The module's build file uses:

```kotlin
val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
implementation(composeBom)
api("androidx.compose.ui:ui")
api("androidx.compose.ui:ui-graphics")
api("androidx.compose.foundation:foundation:1.10.0")
api("androidx.compose.material3:material3")
implementation("androidx.compose.animation:animation")
compileOnly("org.jetbrains:annotations:26.0.1")
```

`compileOnly` is only for the `@Language("AGSL")` inspection annotations on the
shaders.

---

## 4. Wire it up

```kotlin
@Composable
fun AppRoot() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val navScroll = rememberFloatingTabBarScrollConnection()

    val tabs = listOf(
        LiquidGlassTab("Home", Icons.Rounded.Home),
        LiquidGlassTab("Explore", Icons.Rounded.Explore),
        LiquidGlassTab("Library", Icons.Rounded.LibraryMusic),
        LiquidGlassTab("Search", Icons.Rounded.Search), // last = standalone circle
    )

    LiquidGlassHost(
        config = LiquidGlassConfig(
            enabled = true,
            reduceAnimation = false,
            reduceDynamicBlur = false,
            performanceMode = false,
        ),
        scrollConnection = navScroll,
        bar = {
            LiquidGlassBar(
                tabs = tabs,
                selectedIndex = selected,
                onTabSelected = { selected = it },
                scrollConnection = navScroll,
                modifier = Modifier.align(Alignment.BottomCenter),
                inlineAccessory = { modifier -> NowPlaying(modifier, compact = true) },
                expandedAccessory = { modifier -> NowPlaying(modifier, compact = false) },
            )
        },
    ) {
        // The page content goes here. It is what the glass blurs.
        AppPages(selected = selected, modifier = Modifier.fillMaxSize())
    }
}
```

`LiquidGlassHost` does three non-obvious things:

1. paints the theme background into the recording, so a page with no background
   of its own does not record as transparent;
2. applies `Modifier.layerBackdrop(...)` to the content only;
3. applies `Modifier.nestedScroll(navScroll)` to the content only.

The bar is a sibling **outside** the recorded layer. Do not put the bar inside
the backdrop layer or it will sample itself.

If your app already owns its root layout, do the same by hand:

```kotlin
val appBackdrop = rememberLayerBackdrop(onDraw = {
    drawRect(MaterialTheme.colorScheme.background)
    drawContent()
})
CompositionLocalProvider(
    LocalLiquidGlassConfig provides config,
    LocalAppBackdrop provides appBackdrop,
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(appBackdrop)
                .nestedScroll(navScroll),
        ) {
            PageContent()
        }
        LiquidGlassBar(/* ... */, modifier = Modifier.align(Alignment.BottomCenter))
    }
}
```

---

## 5. Accessory slot

The accessory is deliberately host-supplied. BitChord's own now-playing row
(artwork, title, artist, transport, video thumbnail, player dock) was removed
because it depends on its song model and player. The bar only needs two
composables:

```kotlin
inlineAccessory: (@Composable (Modifier) -> Unit)? = null
expandedAccessory: (@Composable (Modifier) -> Unit)? = null
```

The `Modifier` you receive is already sized and positioned. The bar adds the
glass material for you. Pass both lambdas to get the shared-element morph; pass
only one to get a fade in/out.

A minimal now-playing accessory:

```kotlin
@Composable
private fun NowPlaying(modifier: Modifier, compact: Boolean) {
    Row(
        modifier = modifier.padding(
            start = 16.dp,
            end = if (compact) 8.dp else 12.dp,
            top = 4.dp,
            bottom = 4.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(30.4.dp)
                .clip(RoundedCornerShape(5.7.dp)),
        )
        Spacer(Modifier.width(if (compact) 8.dp else 9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, style = MaterialTheme.typography.titleSmall)
            Text(artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onPlayPause) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
        }
        if (!compact) {
            IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, null) }
        }
    }
}
```

For exact BitChord measurements: title 13sp / W700 / +0.15sp, artist 12sp /
+0.35sp at 70% alpha, artwork 30.4dp with 5.7dp corners, 40dp transport slots,
4dp gap between transport glyphs, 4dp top/bottom padding.

---

## 6. API

### `LiquidGlassConfig`

| Field | Default | Effect |
|---|---|---|
| `enabled` | `true` | Material on/off. Layout and motion still work when off. |
| `reduceAnimation` | `false` | Snaps pill travel, lift and glyph pop. |
| `reduceDynamicBlur` | `false` | Solid theme surface; stops backdrop recording. |
| `performanceMode` | `false` | Drops lens, uses 16dp frost at 0.25 scale. |

### `LiquidGlassBar`

| Parameter | Meaning |
|---|---|
| `tabs` | `List<LiquidGlassTab>` (`label`, `icon: ImageVector`). |
| `selectedIndex` | Selected tab index, or `-1` for none. |
| `onTabSelected` | Called by tap or post-drag settle. |
| `scrollConnection` | `FloatingTabBarScrollConnection`; required for the fold. |
| `standaloneTabIndex` | Defaults to `tabs.lastIndex`; `null` keeps all tabs in the pill. |
| `inlineAccessory` / `expandedAccessory` | Host player content, two densities. |
| `colors` | `LiquidGlassBarDefaults.colors()`. |

### Lower-level pieces

- `Modifier.liquidGlass(shape)` — the full material.
- `Modifier.lightweightLiquidGlass(shape, fallbackColor)` — tint + rim only, no
  capture/blur/lens.
- `Modifier.liquidGlassRim(shape)` — rim only.
- `FloatingTabBar` — the generic bar if you want your own nav structure.
- `rememberFloatingTabBarScrollConnection()` / `FloatingTabBarScrollConnection`.

`liquidGlass` requires a `CornerBasedShape`; the lens throws for other shapes.

---

## 7. Performance notes

- The backdrop is recorded at 1/3 resolution. At most six glass surfaces can be
  alive during the fold (tab pill, standalone tab, inline/expanded accessory,
  selection lens, plus exports).
- The selection lens is skipped entirely while `reduceDynamicBlur` is on.
- The bar's own shadows are drawn by the backdrop pass, and the library's
  elevations are set to `0.dp` to avoid paying twice.
- The tab glyph blur is `null` at rest so no tab keeps a permanent offscreen
  buffer.
- `LiquidGlassHost` stops recording whenever `enabled` or `reduceDynamicBlur`
  makes the recording unreadable.

---

## 8. Licensing — read before shipping

This is **not all permissively licensed**. See `NOTICE.md`.

- The bar structure/integration (`LiquidGlassBar`, `LiquidGlassModifiers`,
  `FloatingTabBar` modifications) comes from BitChord and Echo Music and is
  **GPL-3.0**.
- The vendored backdrop engine is **Apache-2.0** (Kyant0/backdrop).
- FloatingTabBar is **Apache-2.0** (Elyes Mansour).
- The selection-pill motion is ported from **MIT** (`liquid_glass_easy`, Ahmed
  Gamil).

If the target app is closed-source, do not copy the GPL-3.0 files into it
without changing the licence of that app or replacing those files with an
independent implementation. The Apache-2.0 backdrop engine and the MIT motion
constants can be used under their own terms.
