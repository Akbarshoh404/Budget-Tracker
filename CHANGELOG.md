# Changelog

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
