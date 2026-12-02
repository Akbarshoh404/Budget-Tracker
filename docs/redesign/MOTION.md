# Pulchi Motion & Interaction Specification

> **Philosophy:** Motion explains where things came from and where they go. Fast (150–300ms for everyday UI), physical (springs on touch/gestures), interruptible, and GPU-bound (`graphicsLayer`).

---

## 1. Motion Tokens (`PulchiMotion`)

| Token | Compose Spec | Use Cases |
|---|---|---|
| `Snappy` | `spring(dampingRatio = 0.85f, stiffness = 600f)` | Button/key press-scale, toggles, chips, segmented control indicator |
| `Smooth` | `spring(dampingRatio = 0.90f, stiffness = 380f)` | Bottom sheets, card expand/collapse, list gap closure, island nav hide/show |
| `Gentle` | `spring(dampingRatio = 1.00f, stiffness = 200f)` | Hero odometer rolls, chart data morphs, progress rings (no overshoot) |
| `Momentum` | `spring(dampingRatio = 0.80f, stiffness = 360f)` | Gesture flick release (swipe-to-delete snap-back, sheet drag release) |
| `EnterEasing` | `CubicBezierEasing(0.23f, 1.0f, 0.32f, 1.0f)` (`240ms`) | Non-gesture screen/overlay entrances (strong ease-out) |
| `ExitEasing` | `CubicBezierEasing(0.32f, 0.72f, 0.0f, 1.0f)` (`180ms`) | Non-gesture exits (shorter than enter) |

### Reduced-Motion & Animator Scale Compliance
`LocalPulchiReducedMotion` reads:
1. Android `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`
2. Accessibility *Remove animations* / `AccessibilityManager` state

When active:
- Replace positional slides, springs, parallax, and particle bursts with **150ms opacity crossfades** or instant state updates.
- Direct-manipulation 1:1 finger tracking (swipe/scrub) remains responsive without overshoot/fling bounce.

---

## 2. Choreography & Signature Moments

### 2.1 Odometer Balance Count-Up
- **Trigger:** Balance / Safe-to-spend changes (new transaction, cycle change, wallet switch).
- **Behavior:** Individual numeric columns roll vertically inside a clipped box (`graphicsLayer { translationY }`) using `Gentle` spring (`tnum, lnum` prevents horizontal jitter). Currency symbol and separator stay static.
- **Reduced Motion:** Instant crossfade (`120ms`).

### 2.2 Quick-Add Flow (FAB → Sheet → Drop-in)
- **Container / Origin:** Central `+` FAB scales (`0.93f` on press with `Snappy`), then launches the Quick-Add sheet (`Smooth` spring / container morph).
- **Keypad:** Each key responds on pointer-down (`scale = 0.94f` in `graphicsLayer`) + `PulchiHaptics.tick()`.
- **Commit:** On Save, sheet dismisses downward, a Sonner-style toast confirms with **Undo**, and the Home hero odometer rolls to the updated Safe-to-Spend / Balance.

### 2.3 Shared-Element Transitions (`SharedTransitionLayout`)
Enabled across Compose Navigation routes for:
- Transaction row → `TransactionDetailScreen` (amount, category badge, title)
- Goal card → `GoalDetailScreen` (progress ring, title, icon)
- Wallet card → `WalletDetailScreen` (card surface, wallet name, balance)
- Category breakdown row → filtered `TransactionsScreen` / `CategoryDetail`

### 2.4 Floating Island Navigation (`PulchiIslandNav`)
- **Active Pill:** Elastic `layout`/offset indicator slides between tabs using `Snappy` spring; icons crossfade between outline and filled vector variants.
- **Scroll Behavior:** Nested scroll connection translates the island smoothly off-screen (`graphicsLayer { translationY }`) on downward scroll (`> 12dp` delta) and brings it back on upward scroll or near bottom.

### 2.5 Charts & Period Morphing
- **Entrance (first view):** Donut segments sweep sequentially (`40ms` non-uniform stagger, total ≤ `320ms`); bars grow from baseline (`Smooth`); dual lines draw via `PathMeasure` path-trim.
- **Period Switch:** Morphs existing segments/bars/lines smoothly to the new dataset values rather than resetting to `0`.
- **Interactive Scrubbing:** `pointerInput` horizontal drag snaps to nearest data point/slice, fires `PulchiHaptics.tick()` when the active index changes, and renders a floating value tooltip clamped within canvas bounds.

### 2.6 Swipe Actions on Transaction Rows
- **Track phase:** 1:1 `translationX` via `graphicsLayer` (no spring lag while finger is down).
- **Left swipe (Delete):** Progressive red reveal + trash icon scaling up from `0.8f` to `1.0f`; crossing commit threshold (`40%` width) fires `PulchiHaptics.threshold()`. On commit, row collapses smoothly (`Smooth`) and Sonner toast offers **Undo**.
- **Right swipe (Duplicate):** Progressive violet/green reveal; crossing threshold duplicates the transaction with today's date + toast confirmation.

### 2.7 Goal Milestone Celebration
- **Trigger:** Goal deposit crosses `25%`, `50%`, `75%`, or `100%` for the **first time** (recorded per goal milestone flag so it never repeats).
- **Behavior:** Progress ring fills (`Gentle`), followed by a `≤ 40`-particle Canvas burst (`800ms`, `alpha` + `translation` only, `graphicsLayer`) synced on the same frame with `PulchiHaptics.success()`.

### 2.8 Privacy Mode & Home Overscroll Easter Egg
- **Privacy Toggle (Eye icon / Shake):** Amounts crossfade/blur (`RenderEffect` on API 33+ or crossfade fallback) into `••••`.
- **Home Overscroll:** Because Pulchi is 100% offline with no network refresh, pulling down past the top of Home reveals a calm inline banner explaining the exact **Safe to spend today** formula `(Remaining Budget ÷ Days Left in Cycle)` + cycle days remaining.

### 2.9 Predictive Back & Stagger Discipline
- **Predictive Back:** Android 14+ `PredictiveBackHandler` / Navigation Compose predictive back animations on all pushed routes and sheets.
- **List Stagger:** Applied **only** on cold/first load of a list (capped at first 8 visible items, `30ms` non-uniform decaying delay), **never** on recomposition, filter change, or scroll recycling.
- **Skeleton Shimmer:** Delayed by `150ms` (`LaunchedEffect`); since local Room queries normally resolve in `< 30ms`, users almost never see a flash of shimmer.

---

## 3. Haptics Contract (`PulchiHaptics`)

Centralized helper respecting a user toggle (`UserPreferences.hapticsEnabled`, default `true`) and system haptic settings:

| Semantic Event | API 33+ Primitive / Constant | Trigger Sites |
|---|---|---|
| `tick()` | `VibrationEffect.Composition.PRIMITIVE_TICK` (fallback `CLOCK_TICK`) | Keypad digits, chart scrub index change, wheel/day pickers |
| `confirm()` | `HapticFeedbackConstants.CONFIRM` / `PRIMITIVE_CLICK` | Save transaction, toggle switch, filter selection |
| `threshold()` | `PRIMITIVE_THUD` / `GESTURE_THRESHOLD_ACTIVATE` | Swipe-to-delete/duplicate threshold crossed, 100% budget crossed |
| `success()` | Two-pulse `PRIMITIVE_QUICK_RISE` + `PRIMITIVE_TICK` | Goal milestone (25/50/75/100%), `.pulchi` backup restored |

---

## 4. GPU & Performance Checklist

- All animated translation, scale, rotation, and alpha must happen inside `Modifier.graphicsLayer { ... }`.
- Never animate `Dp` width/height/padding inside scrolling list items except controlled collapse on delete.
- Use `Modifier.drawWithCache { }` for all Canvas charts (`Path`, `PathMeasure`, `Shader`, `Brush` cached across draw frames).
- Annotate UI models with `@Immutable` and supply stable `key = { ... }` and `contentType = { ... }` on every `LazyColumn`/`LazyRow`.
- Verify 0 janky frames and `< 500ms` cold start via `Macrobenchmark` (`docs/redesign/PERF.md`).
