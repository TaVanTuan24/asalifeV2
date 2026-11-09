# AsaLife v2 — WP1 implementation plan

Planning baseline: 2026-11-09. Implementation has **not** started. This document is the only deliverable of the planning run; it does not report a successful build, recorded goldens, or device QA.

Authority: [approved design](UIUX_V2_PLAN.md), especially §3, §7.3–7.5 and §8.5, and [owner decisions](UIUX_V2_DECISIONS.md). The recommendations are already approved, including Be Vietnam Pro 400/500/600, system fallback, moderate anime styling, purple/pink identity, and the “mình–bạn” voice. Do not reopen those decisions. Future implementation follows the recorded `uiux/wp1` branch/PR workflow; this planning run does not create a branch, commit, or push.

## 1. Outcome and scope

Deliver a shared, offline design system that another WP can adopt without inventing colors, typography, spacing, control behavior, or accessibility rules. Demonstrate it at real phone sizes before changing whole screens.

**Rollout decision:** introduce an explicit `AsaV2Theme` alongside the source-compatible `AsaTheme`. Keep the existing app root and existing screen fixtures on `AsaTheme` throughout WP1. Preserve their current palette, system typography, and Material shapes in a small compatibility file. Only the inventory category controls adopt the new shared chip in WP1; that chip also works with the surrounding legacy Material theme. This implements §7.5’s sample gate before whole-screen migration and prevents a font change from silently breaking existing fixed-height layouts. `AsaV2Theme` is the implementation of the approved design, not an alternative visual direction or a user-facing setting.

In scope:

- Approved light/dark palettes, semantic state pairs, all Material typography roles, shapes, spacing, sizing, elevations, and motion constants.
- Three bundled font files, reproducible provenance, original OFL text in source and in the distributable resources, and an explicit system-font path.
- Primary, secondary, text and icon buttons; single/multiple selection chips; neutral cards; inline status; empty and error states. Reuse Compose Foundation and Material3 already installed.
- Test-only sample surfaces and fixtures, automated contrast/layout/semantics checks, and Roborazzi evidence.
- Inventory category chip selection, semantics, and wrapping, preserving all labels, tags, callbacks, filtering, ownership, consumption and equipment behavior.
- An audit of custom interactive drawing; fix the shared-control integration above and record the remaining screen-specific work under its existing WP.

Out of scope:

- Screen layouts, navigation/tab names, startup/profile gates, quest copy and IDs, rewards, shop grid/card redesign, purchases, schedule models/time pickers, consent wording, chat/composer, settings organization, or overlay panel redesign. These remain WP2–WP7.
- Domain-specific quest/alarm/item cards, a new sheet/dialog/navigation system, a component explorer route in the product, new illustrations, room darkening, and renderer/motion lifecycle changes.
- Database/schema changes, dependencies or version upgrades, server work, permissions, analytics, secret/configuration changes, deployment, or releases.

The existing onboarding profile gate, `clockTextStyle` scale cap, and tall legacy screenshot fixtures remain as currently implemented; their redesign belongs to later WPs. WP1 must not weaken their tests or describe them as fixed. The new design-system controls themselves must pass 200% text scaling without a cap.

## 2. Repository findings that drive the implementation

| Evidence read | Consequence for WP1 |
| --- | --- |
| `shared/.../app/theme/Color.kt` already has purple primaries but different pinks/backgrounds from the approved palette; `Typography.kt` is only `Typography()` | Preserve the old values explicitly; build v2 from the approved table instead of editing defaults underneath all screens. |
| `App.kt` wraps the entire navigation graph in `AsaTheme` | Leave that caller unchanged. No global font/palette switch in WP1. |
| No shared `app/components` package exists; controls are local to feature files | Add a small shared package, with no view model, repository, navigation, or platform dependency. |
| `InventoryScreen.CategoryChip` renders `if (selected == category) label else label` | Replace this actual broken selection presentation with the shared chip. Preserve `category_<ENUM>` tags and `onSelect(category.name)`. |
| Inventory has two hard-coded rows of category buttons | Use one wrapping `FlowRow`, at most two items per row, within the existing scroll area. This is the only local layout adjustment. |
| `ShopScreen` has custom category tabs and `height(340.dp * rows)` | Do not propagate the font into this layout; its redesign remains WP5. |
| `AlarmChrome.WeekdayRow` uses small Material chips; schedule has custom clickable cells; character/overlay have pointer input | Audit explicitly; do not imply a design-system test proves those screens accessible. See §7.3. |
| Existing render classes use Robolectric SDK 36, native graphics, `RenderHostApplication`, Vietnamese locale and explicit PNG paths | Reuse these conventions. `RenderHostApplication` is declared in `fixtures/TestAsaLifeApplication.kt`, not its own file. It avoids opening SQLite in render sandboxes. |
| Legacy render sizes include 411×1200, 411×1400, 411×1600 and the 411×4200 catalog; schedule also uses 393×851 | Keep existing fixtures stable and add 360×640 and 411×891 fixtures; tall captures are not phone-viewport proof. |
| `verify.sh` requires class/method pairs from `required-tests.txt` as well as its embedded method sets | Add the WP1 tests to the manifest. Retain every existing entry/name, including behavior that later WPs will change. |
| `androidApp/build.gradle.kts` verifies goldens by default and blocks WAV, master/previews and non-whitelisted PNGs in APKs | Use shared `.ttf` and `.txt` resources. Do not change packaging exclusions or the art synchronization whitelist. |

Paths abbreviated with `shared/...` above are fully specified below. The README is historical in places; use the current Gradle files and verification script for source sets, dependencies and test floors.

## 3. Exact implementation file inventory

All Kotlin declarations retain the `io.github.tavantuan24.asalife` package root. The path prefixes in this table are literal expansions, not proposed new source sets:

- `S = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife`
- `T = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife`
- `A = androidApp/src/test/kotlin/io/github/tavantuan24/asalife`
- `R = shared/src/commonMain/composeResources`

| Action | Exact path, using the prefixes above | Responsibility / API specified in |
| --- | --- | --- |
| Create | `S/app/theme/LegacyTheme.kt` | Move the current color schemes and `Typography()` here unchanged, as `internal val LegacyLightColors`, `LegacyDarkColors`, `LegacyTypography`; add `internal val LegacyShapes: Shapes = Shapes()`. No recalculation of old colors. |
| Modify | `S/app/theme/Color.kt` | `internal val LightColors: ColorScheme`, `DarkColors: ColorScheme` become the approved **v2** schemes; semantic colors and `AsaFeedback` below. Only the new theme references these scheme names. |
| Modify | `S/app/theme/Typography.kt` | Font-family loader and pure typography factory below. |
| Modify | `S/app/theme/AsaTheme.kt` | Preserve `AsaTheme`; add `AsaV2Theme` and `AsaDesign.colors`. |
| Create | `S/app/theme/Dimensions.kt` | `AsaSpacing`, `AsaSizes`, `AsaElevation` objects. |
| Create | `S/app/theme/Shapes.kt` | `AsaShapes` object and `internal val AsaMaterialShapes: Shapes`. |
| Create | `S/app/theme/Motion.kt` | `AsaMotion` constants only; no animation controller. |
| Create | `S/app/components/AsaButtons.kt` | Four button APIs; private shared rendering is allowed within this file. |
| Create | `S/app/components/AsaChoiceChip.kt` | Selection enum and chip API; its checkmark is a private decorative Canvas drawing. |
| Create | `S/app/components/AsaCard.kt` | Neutral, non-clickable card API. |
| Create | `S/app/components/AsaStatusMessage.kt` | Tone enum, status API, private check/info/warning/error glyphs drawn in Canvas. |
| Create | `S/app/components/AsaState.kt` | Empty/error APIs; compose the controls above. |
| Modify | `S/feature/inventory/InventoryScreen.kt` | Delegate `CategoryChip` to `AsaChoiceChip`; replace its two rows with the wrapping group. No other feature changes. |
| Modify | `R/values/strings.xml` | Add only the design-system strings listed in §5.5. |
| Create | `R/font/be_vietnam_pro_regular.ttf` | Unmodified upstream regular font, 400. |
| Create | `R/font/be_vietnam_pro_medium.ttf` | Unmodified upstream medium font, 500. |
| Create | `R/font/be_vietnam_pro_semibold.ttf` | Unmodified upstream semibold font, 600. |
| Create | `R/files/licenses/be_vietnam_pro/OFL.txt` | Exact copy of upstream license packaged with shared resources. |
| Create | `third_party/fonts/be-vietnam-pro/OFL.txt` | Canonical source-side copy of that same license. |
| Create | `third_party/fonts/be-vietnam-pro/SOURCE.md` | Pinned source URLs, upstream filenames, local mapping, bytes and SHA-256 from §6. |
| Modify | `docs/THIRD_PARTY_NOTICES.md` | Add font attribution, OFL link, and source/runtime license locations. Preserve Live2D notices. |
| Modify | `README.md` | Short design-system entry: legacy/v2 adoption, font provenance link, WP1 sample names and exact recording command. Do not rewrite historical sprint documentation. |
| Create | `T/app/theme/AsaColorContrastTest.kt` | Four shared tests in §8.1; contrast math stays test-only. |
| Create | `T/app/theme/AsaTypographyTest.kt` | Two shared tests in §8.1. |
| Create | `A/fixtures/Wp1DesignSystemSamples.kt` | Stateless sample pages, fixtures and render helpers in §8.3. Not packaged in the app. |
| Create | `A/AsaComponentsUiTest.kt` | Ten tests in §8.2. |
| Create | `A/AsaThemeUiTest.kt` | Three tests in §8.2. |
| Create | `A/Wp1ComponentsGoldenTest.kt` | Thirteen tests, 58 new PNGs in §8.4. |
| Modify | `A/ShopInventoryUiTest.kt` | Add two inventory integration tests in §8.2; retain existing methods/assertions. |
| Modify | `scripts/required-tests.txt` | Append the 34 new class/method pairs: six shared and 28 app. No removals or renames. |
| Modify | `scripts/verify.sh` | After counts are verified, raise the shared floor from 324 to 330 and app floor from 162 to 190, including their failure messages. Keep every gate, timezone and embedded required-test set. |
| Create / modify | `androidApp/src/test/screenshots/` | Create the 58 filenames defined by the exact matrix in §8.4; modify only the four existing PNGs in §7.2. |

No changes to `App.kt`, `AppNavGraph.kt`, Gradle/catalog files, schemas, manifest, CI record flags, the asset synchronization script, or platform adapters are planned. Fonts are Compose resources already supported by the existing dependency and resource configuration. Generated `Res` files are build outputs, never handwritten or committed.

## 4. Tokens and theme APIs

### 4.1. Theme boundary

Declarations in `app.theme`:

```kotlin
// Existing call contract and behavior preserved.
@Composable
fun AsaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
)

// Explicit adoption of the approved design.
@Composable
fun AsaV2Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit,
)

@Immutable
data class AsaStatusColors(
    val foreground: Color,
    val onForeground: Color,
    val container: Color,
    val onContainer: Color,
)

@Immutable
data class AsaSemanticColors(
    val surfaceRaised: Color,
    val divider: Color,
    val scrim: Color,
    val success: AsaStatusColors,
    val warning: AsaStatusColors,
    val error: AsaStatusColors,
    val info: AsaStatusColors,
)

object AsaDesign {
    val colors: AsaSemanticColors
        @Composable @ReadOnlyComposable get() = LocalAsaSemanticColors.current
}

internal val LightSemanticColors: AsaSemanticColors
internal val DarkSemanticColors: AsaSemanticColors
internal val LocalAsaSemanticColors: ProvidableCompositionLocal<AsaSemanticColors>

@Composable
internal fun rememberBeVietnamProFontFamily(): FontFamily

internal fun createAsaTypography(fontFamily: FontFamily): Typography
```

`AsaTheme` passes only the compatibility values to `MaterialTheme`. `AsaV2Theme` provides the v2 scheme, `createAsaTypography(...)`, `AsaMaterialShapes` and the semantic colors via `CompositionLocalProvider`. `AsaDesign.colors` fails clearly outside `AsaV2Theme`; it must not silently use light semantic colors inside a dark legacy theme. The chip and button primitives use `MaterialTheme` colors/styles directly and can therefore be used in a legacy surface. The semantic status/state surfaces require `AsaV2Theme`.

Do not introduce a persisted theme version, remote flag, or nested theme around just one existing button. Later WPs adopt `AsaV2Theme` at their screen boundary, explicitly carrying the current light/dark choice. Removing the compatibility theme or changing the app root requires a later whole-app migration review, outside WP1.

### 4.2. Base and brand colors

All values below are sRGB, fully opaque unless an alpha is shown. Kotlin values use `Color(0xFFRRGGBB)`; scrims use the explicit alpha below. These values apply to **v2** only.

| Token | Light | Dark |
| --- | --- | --- |
| `background` | `#FAF8FC` | `#17131D` |
| `onBackground` | `#292332` | `#F5EFF8` |
| `surface` | `#FFFFFF` | `#211B29` |
| `surfaceRaised` | `#F0EBF6` | `#2C2535` |
| `onSurface` | `#292332` | `#F5EFF8` |
| `onSurfaceVariant` | `#655C70` | `#C4B9CE` |
| `outline` | `#887B96` | `#988BA5` |
| `divider` | `#DED7E6` | `#483F52` |
| Effective semantic `scrim` | black × `0.32f` (`#52000000` rounded ARGB) | black × `0.48f` (`#7A000000` rounded ARGB) |
| `primary` | `#6F5AA8` | `#D4C4FF` |
| `onPrimary` | `#FFFFFF` | `#351F63` |
| `primaryContainer` | `#E6DEFF` | `#493769` |
| `onPrimaryContainer` | `#241448` | `#EDE4FF` |
| `secondary` | `#9A4565` | `#F2B7CE` |
| `onSecondary` | `#FFFFFF` | `#52243A` |
| `secondaryContainer` | `#F8E2EC` | `#512F40` |
| `onSecondaryContainer` | `#54233A` | `#FFDCE9` |

Material mappings must be explicit so new controls do not inherit unrelated Material default hues:

| Material role | V2 mapping in both modes unless stated |
| --- | --- |
| `surfaceVariant` | `surfaceRaised` |
| `outlineVariant` | `divider` (decorative only) |
| `tertiary`, `onTertiary`, `tertiaryContainer`, `onTertiaryContainer` | info foreground, onForeground, container, onContainer |
| `error`, `onError`, `errorContainer`, `onErrorContainer` | error foreground, onForeground, container, onContainer |
| `surfaceTint` | `primary`; shared cards explicitly set tonal elevation to 0dp |
| `surfaceContainerLowest` | light `surface`; dark `background` |
| `surfaceContainerLow`, `surfaceContainer` | `surface` |
| `surfaceContainerHigh`, `surfaceContainerHighest` | `surfaceRaised` |
| `surfaceDim` | light `surfaceRaised`; dark `background` |
| `surfaceBright` | light `surface`; dark `surfaceRaised` |
| `inverseSurface` | light `#211B29`; dark `#F5EFF8` |
| `inverseOnSurface` | light `#F5EFF8`; dark `#292332` |
| `inversePrimary` | light `#D4C4FF`; dark `#6F5AA8` |
| Material `scrim` | opaque `#000000` in both modes; Material sheets apply their own opacity |
| `primaryFixed`, `primaryFixedDim`, `onPrimaryFixed`, `onPrimaryFixedVariant` | `#E6DEFF`, `#D4C4FF`, `#241448`, `#493769`, identical in light/dark |
| `secondaryFixed`, `secondaryFixedDim`, `onSecondaryFixed`, `onSecondaryFixedVariant` | `#F8E2EC`, `#F2B7CE`, `#54233A`, `#52243A`, identical in light/dark |
| `tertiaryFixed`, `tertiaryFixedDim`, `onTertiaryFixed`, `onTertiaryFixedVariant` | `#E4EFFB`, `#ACCDF5`, `#285C90`, `#23374D`, identical in light/dark |

Use `AsaDesign.colors.scrim` only for a custom scrim drawn once at that opacity. Do not pass the translucent token to a Material sheet and multiply it by another opacity. WP1 adds no custom sheet or scrim behavior. Content needing readability over art must be on an opaque surface; no WP1 text is placed directly over the room image.

### 4.3. Semantic state pairs and allowed use

The approved plan gives foreground/container colors. The additional `onForeground` and `onContainer` entries below complete their usable pairs. Error pairs also populate the corresponding Material roles.

| Tone / property | Light | Dark |
| --- | --- | --- |
| success `foreground` | `#256C51` | `#9CDBB8` |
| success `onForeground` | `#FFFFFF` | `#123828` |
| success `container` | `#E2F2E9` | `#193D2D` |
| success `onContainer` | `#256C51` | `#9CDBB8` |
| warning `foreground` | `#805200` | `#F0CC83` |
| warning `onForeground` | `#FFFFFF` | `#3D2C0B` |
| warning `container` | `#FFF0CF` | `#43331A` |
| warning `onContainer` | `#805200` | `#F0CC83` |
| error `foreground` | `#AA3346` | `#FFB2BD` |
| error `onForeground` | `#FFFFFF` | `#601422` |
| error `container` | `#FCE4E8` | `#4B2330` |
| error `onContainer` | `#631D2A` | `#FFD9DE` |
| info `foreground` | `#285C90` | `#ACCDF5` |
| info `onForeground` | `#FFFFFF` | `#10324F` |
| info `container` | `#E4EFFB` | `#23374D` |
| info `onContainer` | `#285C90` | `#ACCDF5` |

Use success after confirmed success, warning for a real limitation, error for a failed operation needing attention, and info for neutral explanation. These components do not decide whether a transaction succeeded. A caller supplies the appropriate tone after its existing state changes. Pink is a brand accent, never a substitute for error red. Every status includes text and a distinct glyph. Dividers cannot be the only control boundary.

Control states:

- Primary: `primary/onPrimary`. Secondary: outlined `surface/onSurface` with `outline`. Text button: transparent on an approved neutral surface, text `primary`.
- Selected chip: `primaryContainer/onPrimaryContainer`, 2dp `primary` border and a visible check. Unselected: `surface/onSurface`, 1dp `outline` border and a reserved blank check slot.
- Disabled primitives: Material’s `onSurface` at 38% for content and 12% for filled background, composited over the current surface; no click action executes. Do not lower opacity of an error message or use disabled colors for explanation text.
- Focus indicator: 2dp `primary` outline, reserving space inside the control so it does not alter measured bounds. Retain Material press feedback with the explicit colors below; no custom press animations. Contrast tests include actual state-layer composites used by the installed primitives.

`Color.kt` also declares these public feedback tokens, identical in both modes:

```kotlin
object AsaFeedback {
    val primaryRippleColor: Color // #000000, opaque
    val neutralRippleColor: Color // #FFFFFF, opaque
}
```

Scope `LocalRippleConfiguration` with `RippleConfiguration(color = ...)` inside each button: primary uses `primaryRippleColor`; outlined/text/icon buttons use `neutralRippleColor`. The chip's Foundation selection modifier uses Material3 `ripple(color = AsaFeedback.neutralRippleColor)` with a remembered interaction source. This is a color override using the [existing Material3 ripple API](https://developer.android.com/reference/kotlin/androidx/compose/material3/RippleConfiguration), not a new animation system or a dependency. Keep ripple configuration local so inventory adoption cannot change sibling controls' feedback.

Reason: white at 12% over light `primary` gives `#806EB2` and only about **4.38:1** against white text. A black ripple darkens that button, preserving its white text contrast. A white ripple on neutral surfaces avoids darkening light surfaces underneath purple text; dark-mode pairs still exceed the thresholds. Test the actual installed interaction alpha, including 12% as the conservative state-layer probe. Do not use the deprecated `rippleAlpha` override or introduce a custom ripple implementation.

### 4.4. Typography

Use `org.jetbrains.compose.resources.Font` with generated `Res.font.be_vietnam_pro_regular`, `..._medium`, `..._semibold`, explicitly assigning `FontWeight.Normal`, `Medium`, `SemiBold` and normal style. Remember the resulting `FontFamily`; create/remember one `Typography` per family. All letter spacing is `0.sp`; specify `FontSynthesis.None` for v2 styles. No new 700 font, fake bold, font-size shrinking, or `maxLines = 1` on CTAs.

Every Material role is assigned, in both light and dark:

| Material role | Size / line height | Weight | Meaning |
| --- | --- | --- | --- |
| `displayLarge` | 56 / 64sp | 500 | Clock specimen |
| `displayMedium`, `displaySmall` | 26 / 34sp | 600 | Alias the page-heading role; no additional scale |
| `headlineLarge`, `headlineMedium` | 26 / 34sp | 600 | Page heading |
| `headlineSmall`, `titleLarge` | 20 / 28sp | 600 | Section heading |
| `titleMedium` | 18 / 26sp | 600 | Card heading |
| `titleSmall` | 16 / 24sp | 500 | Compact emphasized label |
| `bodyLarge` | 16 / 24sp | 400 | Body text |
| `bodyMedium` | 14 / 21sp | 400 | Supporting text |
| `bodySmall` | 12 / 18sp | 500 | Caption |
| `labelLarge` | 15 / 22sp | 600 | Buttons and chips |
| `labelMedium`, `labelSmall` | 12 / 18sp | 500 | Short supplementary labels |

Keep scaling to the current system density/font scale, including 200%. Test a long name, NFC and decomposed Vietnamese, Vietnamese/English text, and three actual weights. Planning-time inspection of the pinned TTFs found **no `tnum` GSUB feature and proportional default digits** (for example, medium `0` and `1` have advances 684 and 400 font units). Therefore leave `fontFeatureSettings` unset; do not claim a tabular-digit guarantee or substitute another font. Approved §3.6 requests stable digits only when supported; WP4 owns any clock-specific layout adaptation. `useSystemFont = true` selects `FontFamily.Default` with the same role metrics; normal Android missing-glyph fallback remains available. Bundled-font corruption is a test/build failure, not an exception to swallow by silently recording system-font goldens. There is no downloadable font or network dependency at runtime.

The existing Compose resource configuration already exports `io.github.tavantuan24.asalife.resources.Res`; no Gradle change is required. The font access pattern follows the [Compose Multiplatform resource documentation](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-usage.html#fonts).

### 4.5. Dimensions, shapes, elevation and motion

All `Dp` values are identical in light and dark. Declare the following public object properties, with types shown; do not create a runtime token registry.

```kotlin
object AsaSpacing {
    val xxs: Dp // 4.dp
    val xs: Dp  // 8.dp
    val sm: Dp  // 12.dp
    val md: Dp  // 16.dp
    val lg: Dp  // 24.dp
    val xl: Dp  // 32.dp
}

object AsaSizes {
    val minTouchTarget: Dp      // 48.dp, both dimensions
    val primaryMinHeight: Dp    // 56.dp
    val controlMinHeight: Dp    // 48.dp
    val icon: Dp                // 24.dp
    val chipCheck: Dp           // 18.dp
    val border: Dp              // 1.dp
    val selectedBorder: Dp      // 2.dp
    val focusBorder: Dp         // 2.dp
    val buttonPadding: PaddingValues // horizontal 20.dp, vertical 12.dp
    val chipPadding: PaddingValues   // horizontal 12.dp, vertical 8.dp
}

object AsaShapes {
    val button: RoundedCornerShape // 16.dp
    val field: RoundedCornerShape  // 14.dp; token only in WP1
    val card: RoundedCornerShape   // 20.dp
    val sheet: RoundedCornerShape // topStart/topEnd 28.dp, bottom corners 0.dp
    val chip: RoundedCornerShape  // 50 percent
}

object AsaElevation {
    val card: Dp    // 0.dp
    val raised: Dp  // 1.dp
    val floating: Dp // 3.dp
    val sheet: Dp   // 8.dp
}

object AsaMotion {
    const val pressMillis: Int = 100
    const val chipMillis: Int = 140
    const val snackbarMillis: Int = 180
    const val pageMillis: Int = 220
    const val sheetMillis: Int = 260
    const val celebrationMillis: Int = 800
    val easing: CubicBezierEasing // (0.2f, 0f, 0f, 1f)
}
```

`AsaMaterialShapes` maps `extraSmall/small/medium/large/extraLarge` to 4/14/16/20/28dp. Components use their explicit role shapes rather than assuming a Material default happens to match. Screen margin and card padding use `md`, inter-group spacing `lg`, related-row gaps `xs` or `sm`. Default cards have 0dp tonal/shadow elevation. A raised sample may use a 1dp shadow but still 0dp tonal elevation, so tested backgrounds remain exact.

Motion constants establish the approved vocabulary only. WP1 adds no transitions, coin effects, character animation, or independent reduced-motion setting. Its loading state uses static progress text and a static glyph, avoiding an infinite spinner. Existing system motion handling remains intact. Later consumers of these duration tokens must use the existing reduced-motion mechanism and use zero duration/static feedback when motion is disabled; WP1 does not migrate onboarding or the renderer.

## 5. Shared component contracts

These signatures are the implementation contract, with normal Compose imports (`Modifier`, `Painter`, `ColumnScope`, etc.). Public APIs are in `app.components`. State and events are passed in; components neither save product state nor call domain/platform services. Caller modifiers, including test tags, apply to the outermost semantic/layout node.

### 5.1. Buttons

```kotlin
@Composable
fun AsaPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingLabel: String = stringResource(Res.string.ds_saving),
)

@Composable
fun AsaSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
)

@Composable
fun AsaTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
)

@Composable
fun AsaIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
)
```

Use Material `Button`, `OutlinedButton`, `TextButton`, and `IconButton` respectively. All have role Button and visible keyboard focus. Require a nonblank icon description, provided in Vietnamese by the caller. The icon slot is decorative beneath that one accessible label. Do not add a second clickable icon child.

Primary has minimum height 56dp; others minimum 48dp; all minimum width 48dp. Text wraps without truncation and buttons grow vertically. Use the padding and shape tokens; text buttons use horizontal 12dp/vertical 12dp padding. No fixed height. Callers may use `fillMaxWidth`; samples and state CTAs do so. A decision region has at most one primary.

While `loading`, disable click execution even if `enabled` is true, expose `stateDescription = loadingLabel` and `liveRegion = Polite`, and display the loading text with a static 18dp progress glyph. The button retains the original action `label` as its accessible name; clear the displayed busy text's own semantics so the loading phrase is announced once through the state description. Keep the button width stable between idle/loading under the same constraints: measure/reserve the wider of both text/glyph arrangements in a Box. Invisible measuring content also has cleared semantics. Do not add a measurement library or a new layout abstraction. The product caller retains its current in-flight guard; this control does not replace operation idempotency.

### 5.2. Choice chip

```kotlin
enum class AsaChipSelection { Single, Multiple }

@Composable
fun AsaChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selection: AsaChipSelection = AsaChipSelection.Single,
)
```

Use a non-clickable Material surface around one Foundation selection node. For Single, use `selectable(selected, enabled, role = Role.RadioButton, onClick)`; the caller groups related chips with `selectableGroup()`. For Multiple, use `toggleable(value = selected, enabled, role = Role.Checkbox, onValueChange = { onClick() })`. Expose `selected` semantics in both cases, and the standard toggle state for Multiple. There is exactly one action per chip, supporting keyboard/assistive activation as well as touch.

Always lay out at least 48×48dp, with wrapping label, `labelLarge`, 8dp between the reserved 18dp check slot and text, and `AsaShapes.chip`. Selected gets a visible check, a 2dp border and state semantics; unselected keeps the blank slot, 1dp border and semantics. Do not convey state through color or font weight alone. Glyphs have no separate content description.

Inventory integration uses Single mode and the existing four labels. Put the wrapping group inside `Modifier.selectableGroup()`, `FlowRow(maxItemsInEachRow = 2)` with 8dp horizontal/vertical gaps. Constrain each chip to the available width; allow one chip per row if a pair cannot fit. Keep current category order, event payloads, scroll ownership and `category_ALL`, `category_WEARABLES`, `category_FOOD`, `category_DECORATION` tags. Do not disable filters because a purchase/consume is pending: retain current caller behavior.

### 5.3. Card and inline status

```kotlin
@Composable
fun AsaCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
)

enum class AsaMessageTone { Success, Warning, Error, Info }

@Composable
fun AsaStatusMessage(
    text: String,
    tone: AsaMessageTone,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
)
```

`AsaCard` is a neutral Material surface with 20dp corners, `surface/onSurface`, 16dp content padding and 0dp elevation. It has no click semantics or automatic heading. Actions are explicit children; there is no “whole card plus nested button” touch conflict. No product-specific card API in WP1.

Status uses the tone’s exact `container/onContainer`, 14dp corners, 16dp padding, a decorative 24dp glyph, 12dp gap and `bodyLarge` wrapping text. In narrow space the text takes remaining width and wraps; no fixed height. Merge the message text into one readable node. With `announce = true`, use a polite live region only for a caller’s changed message; static gallery messages do not announce on every recomposition. Never auto-dismiss an error. No component initiates permission requests, transactions, network operations or retries.

### 5.4. Empty and error states

```kotlin
@Composable
fun AsaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    illustration: Painter? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
)

@Composable
fun AsaErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(Res.string.retry),
)
```

Empty state requires either both optional action values or neither. Illustration, when present, is decorative and at most 80dp; use existing art only. Title is `titleLarge` with heading semantics, body `bodyLarge`, gap 12dp, section-to-action gap 24dp, padding 16dp. Center short content but let it grow naturally; no forced full-screen height. Its optional primary action wraps and has a 56dp minimum height.

Error composes `AsaStatusMessage(Error)` and an outlined retry button 16dp below; it preserves full text and uses an opaque surface. It owns no editable data and therefore cannot erase a caller’s draft. Neither state owns a scroll container: a screen/fixture provides one vertical scroll owner when needed. No animation or autoplay sound accompanies either state.

### 5.5. UI text and sample content

Add resource entry `ds_saving = "Đang lưu…"`. Reuse existing `retry` for “Thử lại”. Standard RadioButton/Checkbox semantics communicate selection; do not add redundant selected/not-selected announcements or unused strings. No blanket rewrite of existing screen strings.

Keep gallery-only copy in the test fixture, including:

- Weight specimen: “Tiếng Việt · Ắ ằ ộ ễ ự Đ đ”, separately at 400/500/600.
- NFC name “Nguyễn Thảo Uyên”; decomposed copy created explicitly with combining code points; mixed line “Lịch học · Design review 08:30”.
- Primary “Lưu thay đổi cho ngày hôm nay”, secondary “Để sau”, text “Đóng”, icon description “Đóng bảng mẫu”.
- Chips “Tất cả”, “Trang phục”, “Đồ ăn”, “Trang trí”; Multiple samples “Thứ Hai”, “Thứ Ba”.
- Status messages “Đã lưu thay đổi.”, “Một số tính năng đang bị giới hạn.”, “Chưa lưu được. Thử lại nhé.”, “Bạn có thể thay đổi sau.”
- Empty: “Chưa có nội dung” / “Mình bắt đầu từ một việc nhỏ nhé?” / “Thêm việc đầu tiên”.
- Error uses the failure message above and “Thử lại”. No sample implies a successful wallet mutation or changes a seeded product label.

## 6. Font acquisition, provenance and size

Use full, static TTFs from the [Google Fonts Be Vietnam Pro directory](https://github.com/google/fonts/tree/main/ofl/bevietnampro). Its [metadata](https://raw.githubusercontent.com/google/fonts/main/ofl/bevietnampro/METADATA.pb) identifies the family, Vietnamese subset, weights and OFL license. Pin Google Fonts revision **`c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1`**, verified during planning; do not download moving `main` in a build.

Base URL for the four downloads:

`https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/`

| Upstream file appended to base URL | Destination relative to `R` unless specified | Exact bytes | SHA-256 |
| --- | --- | ---: | --- |
| `BeVietnamPro-Regular.ttf` | `font/be_vietnam_pro_regular.ttf` | 132,948 | `cd1ef6e9d7db28ad5cdb88a65ccbe693870e60d340b791f349d248342b4fe4c3` |
| `BeVietnamPro-Medium.ttf` | `font/be_vietnam_pro_medium.ttf` | 135,980 | `b60832bfa0fcd015158112c64d7e3fdad3b0c6287d1823f85a3103636e845268` |
| `BeVietnamPro-SemiBold.ttf` | `font/be_vietnam_pro_semibold.ttf` | 136,736 | `bd8e27eb02720b9d91e59e4f10a90878643219f25ce6a8d9a4f06a8a88d3bb71` |
| `OFL.txt` | `files/licenses/be_vietnam_pro/OFL.txt` and `third_party/fonts/be-vietnam-pro/OFL.txt` at repo root | 4,397 each | `6b7f8f73609a25ea78c891e34cf37b06f8a676b7ea986e941e43b009110f2a85` |

Acquisition is a one-time implementation step: fetch each HTTPS URL, check success and SHA-256 before installing, rename the local resource filenames only, and copy OFL byte-for-byte to both locations. Record all mappings in `SOURCE.md`. Keep original copyright: Be Vietnam Pro Project Authors. Do not subset, modify, convert to variable fonts, fetch CSS user-agent subsets, or package italics/other weights. No font downloader, new font library, or change to the art asset manifest.

Raw font payload is **405,664 bytes (396.16KiB)**. Fonts plus one packaged OFL copy are **410,061 bytes (400.45KiB)** before ZIP compression/overhead. A planning-time in-memory DEFLATE estimate was about 158KiB including license; this is not a measured APK delta. Conservatively budget **0.5MiB** incremental APK size. At implementation, record before/after debug and unsigned-release APK sizes and inspect ZIP entries: exactly these three fonts and one runtime OFL, with no duplicate font family under Android `res/font`. Explain any delta exceeding 0.5MiB rather than weakening packaging checks. The second OFL copy is source-only; existing dependencies may ship unrelated font files.

The UI settings/license screen is not reorganized in WP1. The source attribution and runtime license are available at the exact paths above; integrating the new license into the revised “Giới thiệu và giấy phép” surface remains WP6.

## 7. Migration and regression boundary

### 7.1. Ordered adoption within WP1

1. Snapshot legacy theme definitions in `LegacyTheme.kt` and point existing `AsaTheme` at them. Preserve its signature and system dark-mode behavior. Run existing render verification **without recording**: every PNG must still match.
2. Add v2 tokens/fonts/theme and test-only samples. Existing app and render callers still use the legacy theme. Verify that a nested `AsaV2Theme` restores the outer Material values on exit.
3. Review sample light/dark images at both widths and both scales. Fix shared tokens/components until the sample gate passes. Do not use a mass font switch as the review artifact.
4. Integrate the one shared chip into inventory, preserving its surrounding theme and typography. Reflow only the chip group as described above. Exercise filtering, pending-operation state, selection semantics and callbacks.
5. Record and inspect the four expected inventory changes plus the new WP1 files. Verify again without recording in all three timezones. All other existing PNGs remain unchanged.

The compatibility snapshot is deliberately temporary and has one owner: the later whole-app theme migration. Do not add feature flags or per-screen legacy palette copies. Every subsequent WP names its theme boundary and own affected goldens in its plan. WP1 review approval does not silently authorize all screens to opt in.

### 7.2. Existing golden allowlist

Only these existing files are expected to change and must be re-recorded after the inventory chip integration:

| Full PNG path | Existing producing class/method | Expected difference |
| --- | --- | --- |
| `androidApp/src/test/screenshots/s2_inventory_light.png` | `Sprint2RenderTest.inventory_lightAndDark_matchGoldens` | Selected check/border, unselected treatment, chip dimensions and consequent content displacement. |
| `androidApp/src/test/screenshots/s2_inventory_dark.png` | same | Same in the legacy dark theme. |
| `androidApp/src/test/screenshots/s2_eating_light.png` | `Sprint2RenderTest.eating_lightAndDark_matchGoldens` | Same category controls; eating state/art/data remain the same. |
| `androidApp/src/test/screenshots/s2_eating_dark.png` | same | Same in dark. |

No test-method rename or fixture-data change is needed in `Sprint2RenderTest`. A chip can move content below it; review the full image for action visibility and unintended overlap. Character size, pose, meal quantity, wallet value and art must not change.

**All other tracked PNGs are outside the allowlist.** In particular retain the existing outputs of `AsaRenderTest`, `Sprint1RenderTest`, the other `Sprint2RenderTest` methods, `WearAndRoomRenderTest`, `AlarmGoldenTest`/`CharacterScaleGoldenTest`, `FloatingAsaGoldenTest`, `Sprint5GoldenTest`, `Sprint6GoldenTest`, `OnboardingGoldenTest` and `ScheduleGoldenTest`. This includes Home/menu/chat, shop, quest, room/layer/expression, alarm, onboarding, settings and overlay screenshots. Determine the final immutable baseline from `git ls-files androidApp/src/test/screenshots` before implementation; reject any changed existing path outside the four above. New `wp1_` filenames do not replace existing coverage.

Never record a changed legacy Home/shop/onboarding image merely because the new font looks better. Such a diff indicates the opt-in boundary leaked, a fixture/global setting was not restored, or scope has expanded.

### 7.3. Audit of custom interactive drawing

Record the audit result in the WP1 PR, using the following explicit disposition. Drawing a decorative Canvas icon is allowed; the enclosing control owns input/semantics.

| Existing source / control | WP1 check and disposition |
| --- | --- |
| `S/feature/home/HomeOverflowMenu.kt`, `ChatFab.kt` | Existing 48dp menu discs and 64dp chat target, labels and Button roles. Retain tests; no menu redesign (WP3). |
| `S/feature/home/AsaCharacterStage.kt`, `CharacterSlot.kt`; `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/art/AsaCharacter.kt` | Preserve tap semantics, decorative layer exclusion and motion tests. Do not touch sprite/GL sizing (WP3/WP7). |
| `S/feature/inventory/InventoryScreen.kt` | Fix the selected-state defect with `AsaChoiceChip`; back button remains the existing 48dp labeled control. |
| `S/feature/shop/ShopScreen.kt` | Keep the existing non-color tab underline, 48dp buy target and callbacks. Missing selection semantics/full adaptation remain WP5, not silently “passed” by new chip tests. |
| `S/feature/alarm/AlarmChrome.kt` | Back icon is 48dp. Seven weekday chips need layout/touch review in WP4; do not cram seven new 48dp-plus-gap controls into the current row. |
| `S/feature/schedule/ScheduleScreen.kt` | Grid cells/category controls and pointer-intercepting sheet are screen-specific WP4 work. Preserve existing agenda fallback and small-sheet tests. |
| `S/feature/onboarding/OnboardingWizardScreen.kt` | Retain heading/radio/focus/reduced-motion tests; WP2 owns its replacement. |
| `S/feature/overlay/FloatingAsaBubble.kt`, `QuickActionsPanel.kt` | Retain pointer/lifecycle/window behavior and five actions; WP7 owns panel layout. No Accessibility Service. |

These are bounded findings, not new WP1 screen work. A new regression caused by WP1 itself must be fixed before accepting WP1, even if the eventual screen redesign belongs elsewhere.

## 8. Tests and reproducible visual evidence

### 8.1. Shared tests: six additional executed tests

Place both classes in `io.github.tavantuan24.asalife.app.theme`; they are `commonTest` tests and execute in `:shared:testAndroidHostTest`. They need no Android or new dependency. Use the actual color schemes and typography factory, never a separate copied palette in test fixtures.

`AsaColorContrastTest` methods:

1. `neutralAndBrandText_lightAndDark_meetMinimumContrast` — `onBackground/background`; `onSurface` and `onSurfaceVariant` over surface/background/raised; brand on-colors over their foregrounds/containers; primary text over neutral surfaces; inverse and fixed-role text pairs. Require at least 4.5:1 for all these text pairs, even for headings.
2. `semanticPairs_lightAndDark_meetMinimumContrast` — all four tones’ `onForeground/foreground` and `onContainer/container` pairs, plus Material error-role equality. Require 4.5:1.
3. `controlBoundaries_lightAndDark_meetNonTextContrast` — outline against each neutral surface, primary check/border against selected container and adjacent neutral surfaces, status glyphs against their containers. Require 3:1; decorative dividers and disabled controls are explicitly excluded, not marked as meeting contrast.
4. `interactiveStateComposites_lightAndDark_keepReadableText` — test the colors actually used for enabled pressed/focused states, including compositing state layers before calculation. Use the explicit black primary and white neutral ripple colors from `AsaFeedback`; test 12% and the actual installed Material alpha, and the focus border over each resulting background. Include the rejected white-at-12%-over-light-primary case as an assertion that it is below 4.5, to document why the override exists. This protects against a seemingly safe state-layer change making button text unreadable.

Test-only functions: `relativeLuminance(color: Color): Double`, `contrastRatio(a: Color, b: Color): Double`, and `composite(foreground: Color, background: Color): Color`. Convert sRGB channels using the 0.04045 threshold, then `(Lmax + 0.05)/(Lmin + 0.05)`. Composite alpha before luminance; assert unrounded values. Include black/white = 21 and identical colors = 1 as reference assertions within the tests. These follow [W3C text contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) and [non-text contrast](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html).

Planning-time calculations for actual intended component pairs (rounded here only for readability):

| Pair | Light | Dark |
| --- | ---: | ---: |
| Primary button text/background | 5.67 | 8.60 |
| Secondary brand text pair (`onSecondary/secondary`) | 6.15 | 7.44 |
| Success message text/container | 5.42 | 7.58 |
| Warning message text/container | 5.96 | 7.91 |
| Error message text/container | 10.00 | 10.26 |
| Info message text/container | 5.97 | 7.42 |
| Outline over raised surface | 3.37 | 4.62 |

These calculations do not substitute for rendering review. If a component introduces a new actual color pair, it must join this tested matrix; do not lower a threshold. Use opaque neutral backgrounds in WP1 samples. Text over art/transparency needs separate pixel/composite measurement when those surfaces change in later WPs.

`AsaTypographyTest` methods:

5. `allMaterialRoles_useApprovedMetricsAndBundledWeights` — call `createAsaTypography(FontFamily.Default)` and check every role against §4.4, including letter spacing, no synthetic weight, and body/CTA line heights. This protects the public design contract from accidental Material defaults.
6. `clockRole_keepsApprovedMetrics_withoutUnsupportedFontFeatures` — clock metrics, weight 500 and unset feature settings, consistent with the inspected fonts. Check the factory at the requested family; actual uncapped 200% rendering is covered by the UI/golden tests, not inferred from this pure style test.

### 8.2. App UI and theme tests: fifteen additional tests

For the new component/theme classes use SDK 36, native graphics for rendered assertions, `RenderHostApplication`, and `createAndroidComposeRule<MainActivity>()` as in existing render tests. Override activity content with stateless samples. No real database, network, GL, alarms or overlay is needed for these classes. The two additions to existing `ShopInventoryUiTest` retain that class's `TestAsaLifeApplication`, `createEmptyComposeRule`, activity scenario and file-database setup/teardown; do not replace its harness or weaken its persistence checks.

`AsaComponentsUiTest` — ten methods:

1. `primaryButton_clicksOnceAndLoadingBlocksInput` — click once, set caller-controlled loading, repeated touch/semantic activation produces no further callback; label and busy state are correct. No claim that this replaces repository idempotency.
2. `secondaryAndTextButtons_exposeRoleAndDisabledState` — correct roles, enabled callbacks, no disabled callback, no duplicated child actions.
3. `iconButton_hasOneVietnameseLabelAndFortyEightDpBounds` — accessible action label, decorative icon excluded, both dimensions at least 48dp.
4. `singleChoiceChip_exposesSelectionAndVisibleCheck` — selected boolean and RadioButton role, one semantic action, check node exists only when selected; a click updates caller state. Check is visible decoration, not independently announced.
5. `multipleChoiceChip_exposesToggleStateAndVisibleCheck` — Checkbox/toggle state, selected boolean, one callback, stable width when selected changes.
6. `wrappedControls_haveNonOverlappingFortyEightDpTargets` — both viewports and scales 1.0/1.3/1.6/2.0; lay out long chips, check actual unclipped bounds and pairwise intersections. Scroll each target fully into view before measuring. Test edge taps inside each target with `performTouchInput`, not only semantic clicks. This follows the [Compose accessibility target guidance](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
7. `longPrimaryCta_atTwoHundredPercent_hasNoTextOverflow` — at 360dp and 411dp, retrieve `GetTextLayoutResult`, assert no visual overflow/ellipsis, full label and button inside viewport after scrolling; verify multi-line height rather than merely finding the text node.
8. `loadingButton_keepsWidthAndAnnouncesOneBusyState` — equal idle/loading width under the same bounded constraints, no hidden measuring text in the semantics tree, one busy state/live-region node.
9. `emptyAndErrorStates_atTwoHundredPercent_keepActionsReachable` — scrolling reaches action, labels have no layout overflow, error persists until caller removes it, retry fires once and external draft sentinel stays unchanged. Empty action’s nullable-pair contract is checked here too.
10. `statusAndCard_haveSingleReadableMessagesAndExplicitActions` — each tone has visible text and its distinct glyph; polite announcements are opt-in; card itself has no click role, nested action still works, and reading order follows heading/body/action.

`AsaThemeUiTest` — three methods:

11. `bundledResources_matchPinnedHashes_andRenderVietnameseWeights` — read the three font resources with `Res.readBytes("font/be_vietnam_pro_<weight>.ttf")` (weight names `regular`, `medium`, `semibold`) and OFL with `Res.readBytes("files/licenses/be_vietnam_pro/OFL.txt")`, assert §6 byte lengths/hashes, render the Vietnamese specimen at each weight. Font hashes prevent accidentally using a Latin-only subset. Reading the OFL also proves it survived resource packaging into the host resource bundle. The planning-time font inspection confirmed all specimen characters and Vietnamese combining marks U+0300/0301/0302/0303/0306/0309/031B/0323 are present in all three pinned fonts.
12. `systemFontFallback_rendersVietnameseWhenRequested` — explicit `useSystemFont = true` renders full labels, combining marks and mixed text offline, retaining the same scale/line-height contract.
13. `v2Theme_isOptIn_andRestoresTheOuterLegacyTheme` — capture outer/inner/after Material colors, type families/metrics and shapes in composition. Legacy matches the pre-WP1 values, inner matches v2, after matches outer. Both light/dark branches and nested composition are exercised; the old `AsaTheme { ... }` API still compiles unchanged.

Add to existing `ShopInventoryUiTest` — two methods:

14. `inventoryCategorySelection_exposesSelectedStateAndCheckmark` — exercise each category, assert only its chip is selected, existing tag/event payload unchanged, existing list filtering remains correct.
15. `inventoryCategories_atTwoHundredPercent_wrapAndKeepCallbacks` — actual inventory fixture at 360×640 and 411×891, legacy light/dark theme; scroll to chips, assert no overlap/overflow and 48dp bounds, select categories and verify filtering/callbacks. Preserve the existing pending-operation assertions; this adds no transaction behavior.

Use semantics/layout assertions for accessibility, and inspect a grayscale rendering of selected/unselected samples in review. A checkmark plus border and standard state semantics is the non-color evidence; color contrast alone cannot establish it. Host semantics do not prove TalkBack speech or focus behavior on a real phone.

### 8.3. Deterministic sample fixture API

Declare the following **internal, test-only** APIs in `fixtures/Wp1DesignSystemSamples.kt`:

```kotlin
internal enum class Wp1SamplePage { Typography, Controls, Status, Empty, Error }

internal data class Wp1Viewport(val widthDp: Int, val heightDp: Int)

internal val Wp1Compact: Wp1Viewport // (360, 640)
internal val Wp1Wide: Wp1Viewport    // (411, 891)

@Composable
internal fun Wp1DesignSystemSample(
    page: Wp1SamplePage,
    modifier: Modifier = Modifier,
)

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
    .showWp1Sample(
        viewport: Wp1Viewport,
        dark: Boolean,
        fontScale: Float,
        page: Wp1SamplePage,
        useSystemFont: Boolean = false,
    )
```

The composable is pure sample content with predictable local selection/loading demonstrations, and uses only §5.5 copy and existing optional art. The helper supplies `AsaV2Theme` and an opaque `Surface(background/onBackground)`; do not embed a theme inside every component.

Fixture rules:

- Qualifiers `w360dp-h640dp-mdpi` and `w411dp-h891dp-mdpi`, plus `night` when applicable. Use native graphics, SDK 36, vi-VN and font scale 1.0 or 2.0; 1.3 and 1.6 are additional UI-layout probes, not another full golden matrix.
- Capture a dedicated root with a test tag `wp1_sample`, explicitly sized to the requested dp viewport; at mdpi assert capture dimensions are 360×640 or 411×891 pixels. This avoids including a device’s status/navigation bars in a supposed content-size comparison. It is a component viewport, not evidence of app inset handling.
- Set qualifiers/font scale before composing, and wait for font loading and the first stable layout. Use `runOnIdle`/`waitForIdle` and actual text layout availability, not an arbitrary sleep.
- Typography page includes all eight approved semantic role examples, the three weight specimens, NFC/decomposed names and mixed text. Controls page includes all button variants, loading/disabled states, Single/Multiple chips and a plain card. Both pages have one vertical scroll owner and deterministic `wp1_top`/`wp1_bottom` anchors.
- Status page contains all four tones with the short text in §5.5. Empty and Error are separate pages so their CTA is independently reviewable on a short phone at 200%. Wrap each in one fixture scroll container if needed.
- No clock/date/randomness/network/SQLite. Display the literal `07:00` clock specimen. Use static glyphs and no animated progress; any optional Asa art uses a fixed frame.
- Save and restore process locale, qualifiers, font scale and any system animator setting changed by a test in teardown. Close the activity scenario following existing render-test practice. Do not rely on JUnit method order or a previous sandbox’s density.

### 8.4. Roborazzi names and exact matrix

`Wp1ComponentsGoldenTest` is in `io.github.tavantuan24.asalife`. Use **twelve** named matrix tests; each test explicitly captures light and dark, never relies on `isSystemInDarkTheme()` alone:

| Page group | 360×640 at 100% | 360×640 at 200% | 411×891 at 100% | 411×891 at 200% |
| --- | --- | --- | --- | --- |
| Typography | `typography_360_100_lightAndDark` | `typography_360_200_lightAndDark` | `typography_411_100_lightAndDark` | `typography_411_200_lightAndDark` |
| Controls | `controls_360_100_lightAndDark` | `controls_360_200_lightAndDark` | `controls_411_100_lightAndDark` | `controls_411_200_lightAndDark` |
| States | `states_360_100_lightAndDark` | `states_360_200_lightAndDark` | `states_411_100_lightAndDark` | `states_411_200_lightAndDark` |

Exact new path rule:

```text
androidApp/src/test/screenshots/wp1_<specimen>_<viewport>_<mode>_fs<scale>.png

specimen = typography_top | typography_bottom | controls_top | controls_bottom |
           status | empty | error
viewport = 360x640 | 411x891
mode     = light | dark
scale    = 100 | 200
```

This is a closed Cartesian set of **56 PNGs**: seven specimens × two sizes × two modes × two scales. Typography tests capture top/bottom anchors; controls likewise; states tests render Status, Empty, Error separately. At each anchor, assert the expected terminal label/action is fully visible before capture. Check every CTA via text-layout assertions even if it is between capture anchors. Do not enlarge the viewport to fit a gallery or count a top-only image as evidence that lower actions fit.

The thirteenth test, `fallbackAndDisabledMotion_360_200_lightAndDark`, uses `useSystemFont = true`, system animator duration scale 0 and the Controls page’s bottom anchor, including its static loading feedback. It produces exactly:

- `androidApp/src/test/screenshots/wp1_fallback_360x640_light_fs200.png`
- `androidApp/src/test/screenshots/wp1_fallback_360x640_dark_fs200.png`

Total: **58 new PNGs, four updated existing PNGs**. Keep existing test names and fixture sizes unchanged. This matrix is the WP1 sample gate only; it does not add later WPs’ screen matrices or claim to capture real GL.

### 8.5. Commands, floors and report evidence

Implementation prerequisites follow README: JDK 21, current Android SDK/build tools, and existing local SDK configuration. Do not add secrets. Run the existing baseline verification before edits and retain its counts/reports. Never present these commands as executed by this planning run.

Use targeted UI/shared checks during implementation, **without recording**, then deliberately record using the README’s exact full command:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

The command runs the full app suite. It may rewrite unchanged PNG bytes; compare with the pre-change tree, retain only the four allowed existing image changes and the 58 new images. Stop and diagnose if another existing screenshot’s pixels change. Inspect all changed/new PNGs at native size and compare existing images side by side before accepting them. Recording success establishes a baseline, not correctness.

Then verify with recording disabled:

```bash
./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
bash scripts/verify.sh
```

`verify.sh` must still run build, server tests, lint, debug/release assemble, asset/APK checks, and both host modules under **UTC, Asia/Saigon, America/Los_Angeles**, with failures/errors/skips all zero. Do not set a record flag in CI or verification. Do not skip tests or loosen golden tolerances.

Existing floors are **shared ≥324, app ≥162 per timezone**, regardless of historical README counts. The specified additions are six shared + 28 app (15 UI/theme/inventory + 13 golden test methods). Thus expect at least **330 shared / 190 app in every timezone**, or baseline actual counts +6/+28 if the starting suite is larger. The 58 PNGs are not 58 JUnit tests. Raise the script floors to 330/190 only after confirming the actual executed counts; never lower the old or newly ratcheted floors to get green. Keep the three-zone loop and every pre-existing required method/class intact.

Append exact class/method pairs for all new tests listed in §8.1, §8.2 and §8.4 to `required-tests.txt`, using the existing `shared <FQCN>|<method>` / `app <FQCN>|<method>` format. No parameterized test-name suffixes are needed. A loop over widths/scales inside a method still counts as one executed test.

Reviewer evidence is the fresh `build/verification/UTC`, `Asia_Saigon`, `America_Los_Angeles` JUnit/HTML/Roborazzi archives plus `build/verification/build` lint/APK reports. Include the verification output/counts, APK deltas, contrast results, new/changed image manifest, sample review decision and device status in the WP1 PR. Build evidence stays untracked; do not create a second committed plan/report file as part of this planning task.

## 9. Acceptance criteria and reviewer gate

This checklist maps one-to-one to the WP1 acceptance criteria in approved §7.5. Every box is initially unchecked.

| Approved WP1 criterion | Concrete evidence required |
| --- | --- |
| [ ] Purple/pink identity retained | Primary and secondary match §4.2; light/dark v2 samples reviewed, neutral surfaces do not erase the brand accents. |
| [ ] Vietnamese correct at three weights | Pinned 400/500/600 resources, glyph/name/combining-mark specimens and native-size PNG review; fallback test passes. |
| [ ] Main CTA not clipped at 200% | Both widths/modes, full text-layout/bounds checks, reachable empty/error and loading actions; no ellipsis, scale cap or fixed-height workaround. |
| [ ] Minimum 48dp touch targets | Actual width/height and no-overlap assertions for shared controls and inventory chip group, including edge taps and 200%. |
| [ ] Selected state is not color-only | Visible check, distinct border, Single/Multiple state semantics, grayscale inspection and inventory filtering tests. |
| [ ] State tokens used consistently | Status components own tone-to-pair mapping; four tones in sample; error roles agree with Material; no ad hoc semantic hex in components. |
| [ ] Actual color-pair contrast measured | Four automated contrast tests over actual token/state-layer pairs; table/report available, manual render review complete. |
| [ ] No added UI/animation library | Gradle/catalog/lockfile dependency diff empty; existing Compose/Material APIs used. |
| [ ] Roborazzi for components/sample surfaces | 58 new named PNGs and four reviewed inventory updates; all other existing image baselines retained. |
| [ ] Verification green | Fresh `VERIFY: PASS`, all three zones with counts ≥330/190 and no failures/errors/skips; baseline test coverage retained. |

Reviewer GO/NO-GO checklist:

- [ ] **Sample gate:** approve light/dark **360dp and 411dp**, at 100% and 200%, including typography, controls and states. Review the fallback/reduced-motion specimen. Approval is required before whole-screen adoption; that adoption is not a WP1 change.
- [ ] Scope and compatibility: the app root still uses legacy `AsaTheme`; no WP2–WP7 behavior/copy/layout redesign slipped in; inventory integration is limited to category controls.
- [ ] Exact paths/API contracts implemented; public components stateless; legacy defaults and nested-theme restoration verified.
- [ ] OFL/source/runtime paths, font hashes and exactly three bundled weights checked; measured debug/release APK growth explained.
- [ ] No new/relaxed permissions, services, backend/key configuration, product rules, destructive migrations, dependencies, test exclusions or screenshot tolerances.
- [ ] Old image changes match the four-path allowlist; all 58 new images inspected. The full existing suite still runs; required-test manifest additions match actual JUnit class/method pairs.
- [ ] Keyboard focus, single semantic actions, reading order, state announcements and touch bounds checked. On a real Android phone, smoke-test the inventory filters with TalkBack and system font scale 200%; record device/model/OS/result or mark this device gate pending. A host pass is not a device pass.
- [ ] Fresh three-zone verification and evidence archives reviewed, including build/lint/APK asset checks; no record flag in normal verification.
- [ ] Document remaining legacy accessibility findings under §7.3. Broader alarm/overlay/Live2D device QA and eight-user validation stay with their approved WPs; do not claim them from WP1 screenshots.

**GO** means the WP1 shared system/sample gate and regression checks are accepted, with device smoke evidence explicitly recorded. If device testing is unavailable, label that gate pending and do not mark WP1 fully complete. Any unexpected screen diff, clipped CTA, missing state semantics, contrast failure, count reduction or product-rule change is **NO-GO**. A recorded PNG cannot waive a failed acceptance criterion.

## 10. Risks and small-commit implementation order

| Risk | Mitigation and stop condition |
| --- | --- |
| Theme changes spread across old screens | Separate compatibility definitions and explicit v2 entry point; pre/post legacy render verification; four-image allowlist. Stop if another legacy image changes. |
| Dual themes persist or drift | One compatibility file, unchanged caller signature, nested-theme contract test. Later WPs explicitly own adoption; no new per-feature copies or flags. |
| Vietnamese metrics, combining marks or 200% text grow controls | Full Vietnamese fonts, three weight specimens, native rendering and text-layout assertions; wrap/grow shared controls and category group. Do not shrink type to pass. |
| New chip check/border changes geometry | Reserve check slot in both states, keep callback/tags, wrapping group and actual inventory tests. Inspect four old goldens for content displaced below the fold. |
| Material alpha/default roles undermine contrast | Explicit role mapping, opaque tested surfaces, state-layer composite tests and no tonal tint on shared cards. Fix the pair/implementation, not the threshold. |
| Font/license absent from packaged resources or duplicated | Pinned hashes, runtime resource-read test, debug/release ZIP inspection and size delta. No network loading or asset sync changes. |
| Font resource/native renderer flakiness | Stable SDK/density/locale; wait for actual layout; restore globals. Never mask font problems by re-recording a fallback or using sleeps. |
| Host tests overstate accessibility | Semantics/bounds tests plus separately recorded device smoke; preserve pending status when hardware is unavailable. |
| Foundation work expands into screen redesign | Use §3 file inventory and §7.3 ownership table; stop unrelated layout/behavior work and retain its existing tests. |

Proposed implementation commits, each coherent and reviewable; no commits are made during this planning run:

1. **Preserve the legacy theme boundary.** Move old definitions unchanged; keep all callers working. Verify existing goldens without recording. No PNG updates in this commit.
2. **Add pinned fonts, license and approved v2 tokens.** Add provenance/notice, typography factory, dimensions/shapes/motion constants and `AsaV2Theme`. Add six shared tests and three theme/resource UI tests, with their required-test entries. Existing screen images still match.
3. **Add the minimal shared controls and fixture surfaces.** Implement §5, ten component UI tests, and deterministic samples. Add required-test entries. No domain-specific card/screen API.
4. **Establish the sample gate.** Add thirteen golden tests and 58 new images, deliberately record with the README command and inspect all sizes/modes/scales. Run targeted verification without recording. Obtain a recorded sample-review GO before promoting components broadly; fixing review findings stays in the corresponding small change.
5. **Integrate inventory chips.** Change only the category control/group, add the two integration tests, and re-record the four allowed inventory/eating images. Verify callbacks, filtering, pending states and all legacy screenshots. Add the two required-test entries.
6. **Close verification and handoff.** Raise test floors to 330/190 after proving counts, update the short README entry, run `bash scripts/verify.sh`, inspect debug/release font/license packaging and size, and record device smoke/gate status in the PR. Cross-check every §9 box and leave unperformed gates unchecked.

At every step preserve §8.5 product rules: Vietnamese UI and package `io.github.tavantuan24.asalife`; KMP/Compose/Room/Cubism/Ktor stack; no Accessibility Service; exact alarms only through `SCHEDULE_EXACT_ALARM` plus consent and never `USE_EXACT_ALARM`; overlay only through `SYSTEM_ALERT_WINDOW` plus consent; no keys in APK/repo; no destructive migration, public server deployment or release requirement; no substitution of host tests for device QA. Gift/reward/prices/ledger/idempotency, stored user data and permission choices are untouched by this work package.
