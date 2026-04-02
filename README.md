# 💰 Flo — Personal Budget Tracker

> Refined dark minimalism meets personal finance. No accounts. No backend. Just your money.

---

## Overview

**Flo** is an offline-first, no-authentication personal budget tracker for Android built entirely with Jetpack Compose. It targets users who want a premium-feeling app to track income and expenses without signing up for anything or surrendering their data to a server. Everything lives on-device.

The design philosophy is *Bloomberg terminal meets consumer app* — deep navy/charcoal surfaces, a single electric green accent for positive numbers, red-coral for expenses, and large bold typography for financial figures. No clutter, no onboarding walls, just your money at a glance.

---

## Design System

| Token | Value | Usage |
|---|---|---|
| Background | `#0E0F14` | Root screen background |
| Surface | `#16181F` | Card and container fills |
| Surface Elevated | `#1E2029` | Modal / bottom sheets |
| Border | `#2A2D3A` | Dividers and outlines |
| Text Primary | `#F0F2FF` | Headings and amounts |
| Text Secondary | `#6B7080` | Labels and hints |
| **Accent Green** | `#00E5A0` | Income, positive balance, FAB |
| **Accent Red** | `#FF5C5C` | Expenses, over-budget warnings |
| **Accent Amber** | `#F5A623` | Limit warnings (70–90% used) |

**Fonts:**
- `DM Serif Display` — money amounts only (via Google Fonts)
- `DM Sans` — all other text (via Google Fonts)

**Shape:** 16dp cards · 12dp chips/buttons · 50% FAB

---

## Architecture

```
app/
├── ui/
│   ├── theme/          ← Color, Type, Shape, Theme
│   ├── components/     ← Reusable composables
│   └── screens/
│       ├── home/
│       ├── transactions/
│       ├── analytics/
│       └── settings/
├── domain/model/       ← Transaction, Category, BudgetLimit, TransactionType
├── data/
│   ├── local/          ← Room database, DAOs, DefaultData
│   ├── repository/     ← BudgetRepository
│   └── datastore/      ← UserPreferences
└── di/                 ← Hilt AppModule
```

**Stack:** Hilt DI · ViewModel · StateFlow · `collectAsStateWithLifecycle()` · Room · DataStore · Jetpack Navigation Compose

**Rules:**
- One ViewModel per screen
- All UI state exposed as `StateFlow<ScreenState>`
- Room returns `Flow<List<T>>` — ViewModels map to UI state
- No mutable state in Composables except local UI state (dialogs, etc.)
- No network calls. No auth. Fully offline.

---

## Data Models

```kotlin
@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: TransactionType,       // INCOME or EXPENSE
    val categoryId: Long,
    val note: String = "",
    val date: Long,                  // epoch millis (stored as local noon)
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,                // emoji string e.g. "🍔"
    val colorHex: String,            // e.g. "#FF5C5C"
    val type: TransactionType,
    val isDefault: Boolean = false
)

@Entity(tableName = "budget_limits")
data class BudgetLimit(
    @PrimaryKey val categoryId: Long,
    val monthlyLimit: Double
)
```

> **Date storage note:** Dates from `DatePickerDialog` are returned as UTC midnight. Flo converts them to local noon before storing (`utcMidnightToLocalNoon()`) to prevent timezone drift from shifting a date into the wrong month.

---

## Screens

### 1. Bottom Navigation
Four tabs — icon only, active tab gets accent green indicator tint:

| Tab | Icon | Route |
|---|---|---|
| Home | House | `home` |
| Transactions | List | `transactions` |
| Analytics | Bar chart | `analytics` |
| Settings | Gear | `settings` |

---

### 2. Home Screen
- **Balance** — large DM Serif Display (40sp), animated counter via `animateFloatAsState`, green if positive / red if negative
- **Income & Expense cards** — side-by-side metric cards showing current month totals
- **Budget health bar** — horizontal progress bar, color shifts green → amber (70%) → red (90%), animated fill
- **Recent transactions** — last 5 items, tap to open Edit sheet
- **Empty state** — centered illustration + message when no data
- **FAB** — opens Add Transaction bottom sheet

---

### 3. Add / Edit Transaction (Bottom Sheet)
Full-screen `ModalBottomSheet` — the most-used surface in the app.

- **Amount display** — large DM Serif Display, color-coded by type
- **Custom number keypad** — digits 0–9, backspace, decimal; haptic feedback on every tap
- **Type toggle** — Expense / Income segmented pill, recolors amount and filters categories
- **Category picker** — horizontally scrollable emoji chips, filtered by type; **+ New** chip to create a custom category inline
- **Date picker** — shows "Today" / "Yesterday" / formatted date; tap opens `DatePickerDialog`
- **Note field** — optional single-line text
- **Save button** — disabled until amount > 0 and category selected
- **Delete button** (edit mode only) — red outlined button with confirmation dialog

---

### 4. Transactions Screen
- **Month selector** — `< Month Year >` arrow navigation
- **Type filter chips** — All / Income / Expense
- **Sort dropdown** — Newest / Oldest / Highest / Lowest
- **Monthly summary strip** — Income + Expenses + Net in 3 pills
- **Grouped list** — transactions grouped by date ("Today", "Yesterday", "Apr 3")
- **Swipe to delete** — swipe left reveals red delete zone; SnackBar with 4s Undo
- **Tap to edit** — opens pre-filled Add/Edit sheet

---

### 5. Analytics Screen
- **Month selector** — same navigation as Transactions
- **Donut chart** — custom Canvas composable; segments animated on load (`tween 800ms`); legend with color dot + name + amount + %; segments < 2% grouped into "Other"
- **Spend Velocity card** — bordered amber/red card showing projected end-of-month spend; turns red and shows exact overage if projected > income
- **Bar chart** — last 6 months of expenses, current month highlighted in AccentGreen; bars grow from baseline via spring animation; amount labels above each bar
- **Category breakdown** — per-category spend with animated budget progress bars (green/amber/red thresholds)

#### Spend Velocity Formula
```
projected = (totalSpent / daysElapsed) × daysInMonth
```
If `projected > totalIncome` → card border turns red, shows:
*"⚠ Projected to exceed income by $X"*

---

### 6. Settings Screen
- **Preferences** — currency picker ($, €, £, ₸, UZS, ₩, ¥), month start day (1–28), theme (Dark / Light / System)
- **Expense Categories** — full list with colored emoji circle, edit tap, lock icon for defaults, delete icon for custom
- **Income Categories** — same management as expense
- **Category edit dialog** — change name, emoji, pick from 14-color palette
- **Budget Limits** — per expense category monthly limit; tap to set/remove
- **Data** — Export to CSV (Android share sheet) · Clear all data (confirmation dialog)

---

## Default Categories

### Expense
| Emoji | Name | Color |
|---|---|---|
| 🍔 | Food | `#FF6B6B` |
| 🚗 | Transport | `#4ECDC4` |
| 🛍️ | Shopping | `#A78BFA` |
| ⚡ | Bills | `#F5A623` |
| 💊 | Health | `#34D399` |
| 🎮 | Entertainment | `#60A5FA` |
| 📚 | Education | `#F472B6` |
| 🏋️ | Fitness | `#FB923C` |
| ✈️ | Travel | `#38BDF8` |
| 📦 | Other | `#9CA3AF` |

### Income
| Emoji | Name | Color |
|---|---|---|
| 💼 | Salary | `#00E5A0` |
| 💻 | Freelance | `#00E5A0` |
| 🎁 | Gift | `#00E5A0` |
| 💰 | Other | `#00E5A0` |

---

## Dependencies

| Library | Purpose | Version |
|---|---|---|
| `room-runtime` + `room-ktx` | Local SQLite via Room ORM | 2.6.1 |
| `room-compiler` (KSP) | DAO code generation | 2.6.1 |
| `hilt-android` | Dependency injection | 2.50 |
| `hilt-compiler` (KSP) | Hilt code generation | 2.50 |
| `hilt-navigation-compose` | Inject ViewModels into Composables | 1.1.0 |
| `datastore-preferences` | Persist user preferences | 1.0.0 |
| `navigation-compose` | Screen navigation and back stack | 2.7.7 |
| `lifecycle-viewmodel-compose` | ViewModel scoped to Compose lifecycle | 2.7.0 |
| `lifecycle-runtime-compose` | `collectAsStateWithLifecycle()` | 2.7.0 |
| `ui-text-google-fonts` | DM Serif Display + DM Sans | 1.6.4 |
| `material3` | Material 3 components and theming | 1.2.0 |
| `core-ktx` | Kotlin extensions for Android core | 1.12.0 |

**Annotation processing:** KSP (not KAPT)

---

## Unique Features

| Feature | Why it's different |
|---|---|
| **Spend Velocity** | Projects end-of-month spend from daily rate — shows exact income overage |
| **Budget health bar** on Home | Single glance, no need to open Analytics |
| **Swipe to delete + undo** | Most budget apps on the Play Store skip this |
| **Mid-month start day** | Useful for people paid on the 15th or 25th |
| **CSV export** | Data ownership differentiator for Play Store listing |
| **Animated donut chart** | Custom Canvas with arc draw-on animation |
| **Animated bar chart** | Spring grow-from-baseline on each data change |
| **Inline + New category** | Add a category without leaving the transaction sheet |
| **Haptic keypad** | Every digit tap gives tactile feedback |
| **Light / Dark / System theme** | Full MaterialTheme token compliance — no hardcoded colors |

---

## Permissions

```xml
<uses-permission android:name="android.permission.VIBRATE" />
```

No internet, no location, no camera, no contacts. Privacy policy: all data stored locally, nothing transmitted.

---

## Play Store Info

- **Package:** `uz.angrykitten.pulchi`
- **Target SDK:** 34 (Android 14)
- **Min SDK:** 33 (Android 13)
- **Short description:** Track income and expenses offline. No account needed.
- **Privacy policy required:** Yes (local-storage-only template sufficient)

---

## Project Structure — Key Files

```
app/src/main/java/uz/angrykitten/pulchi/
├── FloApplication.kt                        ← Hilt entry point + DB seed
├── MainActivity.kt
├── data/
│   ├── datastore/UserPreferences.kt         ← currency, theme, monthStartDay
│   ├── local/
│   │   ├── AppDatabase.kt
│   │   ├── TransactionDao.kt
│   │   ├── CategoryDao.kt
│   │   ├── BudgetLimitDao.kt
│   │   ├── Converters.kt
│   │   └── DefaultData.kt                   ← 14 seed categories
│   └── repository/BudgetRepository.kt
├── di/AppModule.kt
├── domain/model/
│   ├── Transaction.kt
│   ├── Category.kt
│   ├── BudgetLimit.kt
│   └── TransactionType.kt
└── ui/
    ├── components/
    │   ├── BarChart.kt                       ← Custom Canvas, spring animation
    │   ├── DonutChart.kt                     ← Custom Canvas, tween animation
    │   ├── BudgetLimitBar.kt
    │   ├── CategoryChip.kt
    │   ├── TransactionCard.kt
    │   └── EmptyState.kt
    ├── navigation/NavGraph.kt
    ├── screens/
    │   ├── home/HomeScreen.kt + HomeViewModel.kt
    │   ├── transactions/
    │   │   ├── TransactionsScreen.kt
    │   │   ├── AddEditTransactionScreen.kt   ← ModalBottomSheet
    │   │   └── TransactionsViewModel.kt
    │   ├── analytics/AnalyticsScreen.kt + AnalyticsViewModel.kt
    │   └── settings/SettingsScreen.kt + SettingsViewModel.kt
    ├── theme/
    │   ├── Color.kt
    │   ├── Type.kt
    │   ├── Shape.kt
    │   └── Theme.kt
    └── util/
        └── DateUtils.kt                      ← getMonthRange, utcMidnightToLocalNoon, formatters
```
