# 💰 Pulchi — Offline Personal Finance Tracker

[![Android Platform](https://img.shields.io/badge/Platform-Android_13%2B_--_API_33%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Room Database](https://img.shields.io/badge/Database-Room_v3-FF5A52?style=for-the-badge&logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![Dependency Injection](https://img.shields.io/badge/DI-Hilt-005C9E?style=for-the-badge&logo=dependencyinjection)](https://dagger.dev/hilt/)

> Quiet luxury for your money. 100% offline, zero accounts, zero `INTERNET` permission.

---

## 📖 Overview

**Pulchi** is an offline-first, zero-account personal finance app for Android built with **Kotlin 2.0**, **Jetpack Compose**, **Material 3**, **Room (v3)**, **DataStore**, **Hilt**, and **WorkManager**. Every calculation — spending forecasts, budget health scores, subscription detection, debt payoff simulations, and insight cards — runs locally on your device.

---

## 🎨 Design System

| Token | Hex Value | Usage / Semantic Role |
|---|---|---|
| **Dark Surface 0** | `#08080F` | Obsidian dark canvas (optional `#000000` AMOLED) |
| **Warm Light Surface 0** | `#F7F6F3` | Warm paper light canvas |
| **Primary Accent (Violet)** | `#8B78FF` | Default accent (6 curated presets + optional Material You) |
| **Positive / Income** | `#1DB87E` | Income, savings milestones, positive net worth |
| **Negative / Expense** | `#EB5353` | Expenses, over-budget alerts, liabilities |
| **Warning** | `#F59E0B` | Approaching budget thresholds (80%+) |

- **Bundled Offline Typography**: Variable `DM Sans` for headings/UI + `Inter` (`tnum, lnum`) for tabular financial figures (zero remote font fetches).
- **Motion & Haptics**: Physics-based `PulchiMotionSpecs` (`snappy`, `smooth`, `gentle`, `momentum`), API 33+ `PulchiHaptics`, and automatic `ANIMATOR_DURATION_SCALE` reduced-motion support.

---

## ✨ Key Features

- **Fast Capture**: Calculator keypad (`+ − × ÷`), 1-tap templates, wallet transfers, smart category ranking, tags, and 50/50 split transactions.
- **Budgets & Safe-to-Spend**: Daily Safe-to-Spend hero, Budget Health Score (0–100), 50/30/20 allocation wizard, per-category rollover, and on-device subscription detection.
- **Analytics ("Stats")**: Period switcher (`W / M / C / Y / Custom`), Net Worth card, scrubbable Canvas charts with haptic ticks, spend velocity forecast with confidence band, and Top Payees.
- **Goals, Debts & Recurring**: Segmented hub with 25/50/75/100% milestone particle celebrations, `I owe` / `Owed to me` tracking, Snowball vs. Avalanche payoff simulator, and recurring pause/skip-next controls.
- **Multi-Currency Wallets & Advanced Search**: Wallet CRUD, reorder, archive, and search supporting `>amount`, `<amount`, `#tag`, saved searches, and highlighted matches.
- **Privacy & System Integrations**: Biometric/PBKDF2 PIN lock, `FLAG_SECURE`, shake-to-hide `••••` Privacy Mode, AES-256-GCM `.pulchi` backup/restore + SAF auto-backup, CSV import wizard, local PDF monthly report, Glance widgets, App Shortcuts, Quick Settings tile, and EN/RU/UZ (Latin) localization.
