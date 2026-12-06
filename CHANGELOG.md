# Changelog

## 2.4

### New
- **Exchange rates page**: Every currency against your base (readable direction first), live/offline status with refresh, and a converter that starts on a meaningful amount. Opens from Profile → Exchange rates and from the new widget.
- **Exchange rates widget**: Base currency, key rates (UZS first), update status and a refresh button; 2×1 to 4×3 layouts. Tapping opens the rates page.
- **Liquid-glass widgets**: All widgets restyled as frosted glass with sheen, rim and glow (light and dark); large amounts shrink instead of being cut off.
- **Recurring in any currency**: Recurring payments can use a currency different from their wallet; they're converted at the current rate when posted (original amount kept), and totals convert to your base currency. Database v9.
- **New numpad**: Wide soft-glass digit keys plus one operator rail (÷ × − + =); a smart "." / "000" key by currency; hold ⌫ to keep deleting.

### Fixes
- Toggles are compact (50×28) instead of stretched.
- "Ask me before recording rec…" is now "Confirm recurring payments", and settings titles can wrap to two lines.
- Auto-capture: the add-app button sits inside the field, aligned, and the keyboard's Done adds too; the cards hint no longer truncates.
- Today and This month widget previews no longer show "Can't load widget".

## 2.3.2

### Fixes
- **Notifications**: Pulchi now asks for notification permission once after onboarding (and when turning on loan reminders) — before, budget alerts, bill and loan reminders were silently blocked on Android 13+. Settings shows a "Notifications are off" row linking to system settings when blocked.
- **Daily reminder on time**: Fired by an alarm at the chosen time instead of a drifting 24h background job; re-armed after reboot, app update and clock changes. When exact timing isn't allowed, Settings offers "On-time reminders".
- **Add sheet swipe glitch**: Swiping up no longer drags the whole sheet past its resting place and snaps it back; the sheet is opaque (no ghosted Home text behind the fields) and covers the gesture-bar strip, so the swipe-home animation is clean. The details area fades at its edges instead of slicing rows.

## 2.3.1

### Fixes
- **Rotation**: Rotating, unfolding or resizing no longer recreates the screen, so an entry in progress (and every other screen's state) survives. A receipt photo taken while Android killed Pulchi in the background is kept.
- **Stats heatmap**: With a month start day other than the 1st, the heatmap draws the real cycle (e.g. 25 Nov – 24 Dec, with month markers) instead of folding December onto November's grid; the selected-day caption shows the right date.
- **Search**: Finds built-in categories and the Cash wallet by their translated names ("Еда", "Oziq", "Наличные").
- **Backup**: Backups now include the monthly budget and its currency; restoring converts it when the base currency changes (old backups convert the device budget). Merging the same backup twice no longer fuses split groups.

## 2.3

### Fixes
- **Tab bar labels**: The open tab measured its label in the default font but drew it in Inter, cutting labels to "Ho…". It now measures with the exact drawn style, steps down 13→10.5sp before ellipsizing, reveals the label as the capsule springs open, and gives ru/uz labels more room on 360dp phones.
- **Text & sizing pass**: Long ru/uz labels and large UZS amounts now fit at 360dp and 1.3× font scale — buttons, segmented controls, filter chips, swipe actions, Profile tiles, goal/recurring/loan card actions, hero and stat amounts shrink to fit instead of clipping.
- **Money & data**: Deleting a spread loan repayment only restores loans in that currency; detected-subscription and recurring "Skip next" dates no longer drift on the 29th–31st; the daily reminder ignores future-dated entries; FX "refreshing" no longer sticks after a cancelled refresh.
- **Double taps**: Save/confirm in loans, goals, splits, capture inbox, CSV import, restore and duplicate can no longer run twice; bulk delete keeps a correct Undo.
- **Robustness**: A failed save shows an error and keeps your input instead of crashing; a failed CSV import re-enables the button; a pending notification deep link survives rotation behind the lock screen; Stats opens the current week/cycle when switching period kinds mid-cycle.
- **Performance**: Segmented control, swipe rows and the FX spinner no longer recompose every animation frame.


## 2.0

### Highlights
- **Quiet Luxury Redesign**: New 3-layer `PulchiTheme` token system (Obsidian Dark, optional AMOLED `#000000`, Warm Light `#F7F6F3`, 6 curated accent presets, optional Material You dynamic color), bundled `DM Sans` + tabular `Inter` fonts, and `PulchiMotionSpecs` + API 33+ `PulchiHaptics`.
- **Safe-to-Spend & Budgets**: Dedicated `BudgetsScreen` with Budget Health Score (0–100), 50/30/20 wizard, per-category rollover, and detected subscriptions.
- **Fast Capture & Ledger**: Quick-Add calculator keypad (`+ − × ÷`), templates, first-class wallet transfers, split transactions, swipe-to-delete/duplicate, and `TransactionDetailScreen`.
- **Stats & Net Worth**: Period switcher, Net Worth summary, scrubbable Canvas charts with haptic ticks, spend velocity forecast band, and Top Payees.
- **Goals, Debts & Recurring**: Segmented hub with 25/50/75/100% milestone celebrations, `I owe` / `Owed to me` split, Snowball vs. Avalanche debt payoff simulator, and recurring skip-next.
- **Privacy & Portability**: Biometric + salted PBKDF2 PIN lock, `FLAG_SECURE`, shake-to-hide Privacy Mode, AES-256-GCM `.pulchi` encrypted backup/restore + SAF auto-backup, CSV import wizard, and local `PdfDocument` monthly report.
- **Android Integrations & Localization**: Glance Home Widgets (Small/Medium/Large), App Shortcuts, Quick Settings tile, and English, Russian, and Uzbek (Latin) translations with Android 13+ per-app language picker.
- **Architecture & Foundations**: `PulchiApplication` Hilt `WorkManager` wiring, `@JvmInline value class Money(Long)` minor-unit storage, Room v3 migration (`MIGRATION_2_3`), focused repositories, unit-tested domain use cases, R8 release minification, and `:benchmark` Baseline Profile module.
