# 💰 Pulchi (Flo) — Personal Budget Tracker

[![Android Platform](https://img.shields.io/badge/Platform-Android_13%2B_--_API_33%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.22-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Room Database](https://img.shields.io/badge/Database-Room_v2.6.1-FF5A52?style=for-the-badge&logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![Dependency Injection](https://img.shields.io/badge/DI-Hilt-005C9E?style=for-the-badge&logo=dependencyinjection)](https://dagger.dev/hilt/)

> Refined dark minimalism meets personal finance. No accounts. No cloud databases. Just your money, completely private on your device.

---

## 📖 Overview

**Pulchi** (branded as **Flo**) is an offline-first, zero-auth personal budget tracker for Android built entirely with **Jetpack Compose**. It targets privacy-conscious users who want a premium, high-fidelity experience to track wealth, income, debts, and budgets without signing up for third-party services or surrendering financial records to remote servers. Everything lives and processes strictly on the user's device.

The app's design philosophy is *"Bloomberg terminal meets premium consumer app"* — featuring deep navy/charcoal surfaces, a single electric-green accent for incomes and positive balances, coral-red for expenses, and bold typography for key financial figures. No onboarding walls or setup delays: you open the app and instantly manage your cash.

---

## 🎨 Design System

Our custom styling uses a highly-tuned palette mapping to Material 3 design tokens:

| Token | Hex Value | Usage / Semantic Role |
|---|---|---|
| **Background** | `#0E0F14` | Main screen backdrop |
| **Surface** | `#16181F` | Cards, dashboard lists, container fills |
| **Surface Elevated** | `#1E2029` | Modals, dialogs, and bottom sheets |
| **Border** | `#2A2D3A` | Dividers, outlines, state borders |
| **Text Primary** | `#F0F2FF` | Headers, cash figures, important metrics |
| **Text Secondary** | `#6B7080` | Labels, timestamps, input placeholders |
| **Accent Green** | `#00E5A0` | Incomes, positive balances, action FAB |
| **Accent Red** | `#FF5C5C` | Expenses, debt categories, over-budget warnings |
| **Accent Amber** | `#F5A623` | Budget warning thresholds (70%–90% consumption) |

- **Typography**:
  - `DM Serif Display` — Used exclusively for big financial figures (adds premium feel).
  - `DM Sans` — Used for standard reading, forms, labels, and secondary texts.
- **Shapes**: `16dp` rounded cards, `12dp` chips and input outlines, and `50%` round floating buttons.
- **Theme Support**: Fully compliant dynamic switching supporting **Dark Mode**, **Light Mode**, and **System Default** standard bindings.

---

## 🛠️ Architecture & Technical Stack

```
app/src/main/java/uz/angrykitten/pulchi/
├── FloApplication.kt                        ← Application entry point & Hilt Setup
├── MainActivity.kt                          ← Root Activity handling system bars & dynamic themes
├── worker/                                  ← Background WorkManager periodic operations
│   ├── DailyReminderWorker.kt
│   ├── MonthlyBudgetAlertWorker.kt
│   └── RecurringTransactionWorker.kt
├── data/
│   ├── datastore/UserPreferences.kt         ← Datastore-managed preferences (currency, mode)
│   ├── local/
│   │   ├── AppDatabase.kt                   ← Room Database setup (version 2 schema)
│   │   ├── TransactionDao.kt / CategoryDao.kt / BudgetLimitDao.kt
│   │   ├── WalletDao.kt / RecurringTransactionDao.kt / SavingsGoalDao.kt / DebtDao.kt / TagDao.kt
│   │   ├── Converters.kt                    ← Custom Date & Enum parsing
│   │   └── DefaultData.kt                   ← Default categories & assets seed config
│   └── repository/BudgetRepository.kt       ← Main data repository coordinating all local tables
├── domain/model/                            ← SQLite Entities & Domain Data models
│   ├── Transaction.kt / Category.kt / BudgetLimit.kt / Wallet.kt
│   ├── Debt.kt / SavingsGoal.kt / Tag.kt / TransactionTag.kt / TransactionTemplate.kt
│   └── RecurringFrequency.kt / TransactionType.kt
├── di/AppModule.kt                          ← Hilt Dependency Injection module
└── ui/
    ├── components/                          ← Reusable Canvas charts & design system views
    │   ├── BarChart.kt                       ← Custom Canvas animated monthly bars
    │   ├── DonutChart.kt                     ← Custom Canvas animated expense segments
    │   ├── BudgetLimitBar.kt / CategoryChip.kt / TransactionCard.kt / EmptyState.kt
    ├── navigation/NavGraph.kt               ← Jetpack Compose Navigation destinations
    └── screens/
        ├── home/                            ← HomeScreen & HomeViewModel
        ├── transactions/                    ← TransactionsScreen, AddEditTransactionSheet, ViewModel
        ├── analytics/                       ← AnalyticsScreen & AnalyticsViewModel
        └── settings/                        ← SettingsScreen & SettingsViewModel
```

### Core Architecture Rules
1. **Single Source of Truth**: Exposed ViewModels connect to Room using continuous Kotlin flows. Data changes in SQLite automatically cascade updates up to the Jetpack Compose composables.
2. **State-Driven UI**: All screen components derive from a single unified state object (e.g., `StateFlow<ScreenState>`) utilizing `collectAsStateWithLifecycle()` to preserve resources when the app is in the background.
3. **No External Services**: External network calls are strictly absent. User settings are handled locally by Jetpack `DataStore Preferences`, and databases are managed by Room SQLite.

---

## 💾 Database Schema (Room v2)

The application utilizes a local SQLite database named `flo_database`. In **Version 2**, the schema was expanded significantly to support complex wallet configurations, recurring transactions, debt management, savings goals, and tags.

```mermaid
erDiagram
    WALLETS ||--o{ TRANSACTIONS : "holds"
    CATEGORIES ||--o{ TRANSACTIONS : "classifies"
    TRANSACTIONS ||--o{ TRANSACTION_TAGS : "tagged with"
    TAGS ||--o{ TRANSACTION_TAGS : "tags"
    CATEGORIES ||--o| BUDGET_LIMITS : "defines"
    WALLETS ||--o{ RECURRING_TRANSACTIONS : "schedules"
    CATEGORIES ||--o{ RECURRING_TRANSACTIONS : "categorizes"

    TRANSACTIONS {
        Long id PK
        Double amount
        String type
        Long categoryId FK
        String note
        Long date
        Long createdAt
        Long walletId FK
        String splitGroupId
        Long parentId
    }

    CATEGORIES {
        Long id PK
        String name
        String icon
        String colorHex
        String type
        Boolean isDefault
    }

    BUDGET_LIMITS {
        Long categoryId PK
        Double monthlyLimit
    }

    WALLETS {
        Long id PK
        String name
        String icon
        Double startingBalance
        String currency
    }

    RECURRING_TRANSACTIONS {
        Long id PK
        Long categoryId FK
        Double amount
        String type
        Long walletId FK
        String frequency
        Long startDate
        Long endDate
        Long nextDue
        String note
        Boolean isPaused
    }

    SAVINGS_GOALS {
        Long id PK
        String name
        String icon
        Double targetAmount
        Double savedAmount
        Long deadline
        String colorHex
    }

    DEBTS {
        Long id PK
        String name
        Double totalAmount
        Double remainingAmount
        Double interestRate
        Long dueDate
        String colorHex
    }

    TAGS {
        Long id PK
        String name
        String colorHex
    }
```

### Date Storage Management
Dates selected via picker interfaces return as UTC midnight values. To avoid timezone shifts moving a transaction into the wrong month, Pulchi converts dates to local noon before insertion using:
```kotlin
fun utcMidnightToLocalNoon(utcMs: Long): Long {
    val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
        timeInMillis = utcMs
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
```

---

## ⚡ Background Processing (WorkManager Engine)

WorkManager runs offline background tasks integrated with Hilt DI via `@HiltWorker`.

1. **`DailyReminderWorker`**: Schedules a check at the end of the day. If no transaction has been logged since midnight, it fires a local notification reminding the user to update their records.
2. **`MonthlyBudgetAlertWorker`**: Monitors aggregate budget limits. If the user's expenses exceed **80%** of their monthly limit, it launches a local budget alert warning.
3. **`RecurringTransactionWorker`**: Periodically scans recurring schedule models. If the system time passes `nextDue`, it automatically copies the parameters, writes a new transaction to the database, and schedules the next occurrence:
   - **Daily** / **Weekly** / **Monthly** / **Yearly** intervals.
   - Automatically cleans up and terminates when passing optional `endDate` parameters.

---

## 🖥️ Screen Features & Interactions

### 1. Home Dashboard
* **Dynamic Balances**: Displays a large balance counter using `DM Serif Display`. Balance values update with smooth, spring-based text scrolling (`animateFloatAsState`). Numbers color-code dynamically: Green (Positive) or Red (Negative).
* **Side-by-Side Metrics**: Clear summary cards for total income and total expenses of the current cycle.
* **Smart Budget Progress**: A smooth, animated progress bar measuring aggregate spending. Shifts colors dynamically: **Green** (under 70%) → **Amber** (70%-90%) → **Red** (above 90% budget limit).
* **Recent Transactions Feed**: Shows the last 5 transactions. Tapping a card opens the bottom sheet editor.

### 2. Quick-Log Sheet (Modal Bottom Sheet)
* **Custom Number Keypad**: An on-screen decimal numeric keypad designed specifically for single-handed entry. Every tap triggers physical haptic feedback.
* **Segmented Type Selector**: Double-segmented pill toggle to shift context between Expenses and Incomes, updating visual themes instantly.
* **Horizontal Emoji Categories**: Dynamic chip selector displaying emoji badges (e.g., 🍔 Food, ⚡ Bills). Includes an inline **+ New** category button.

### 3. Analytics Engine
* **Interactive Donut Chart**: Written from scratch on a Compose `Canvas`. Draws arc slices using ease-in animation curves (`tween`). Features a detailed color legend reporting percentages, labels, and net numbers. Categories representing <2% are grouped into a secondary **Other** category automatically.
* **Monthly Spending Velocity**: Runs an active projection formula to estimate your end-of-month expenses:
  $$\text{Projected Spend} = \left(\frac{\text{Total Spent}}{\text{Days Elapsed}}\right) \times \text{Days in Month}$$
  If the projection exceeds total monthly income, the metric border highlights red with warning notices: *“⚠ Projected to exceed income by $X”*.
* **Spring Bar Chart**: Compares expenses over the last 6 months. Bars slide and scale from the baseline using spring animations, highlighting the current month in green.

### 4. Customization & Settings
* **App Preferences**: Customize core settings:
  - Currency symbol configuration (`$`, `€`, `£`, `₸`, `UZS`, `₩`, `¥`).
  - Adjustable month start dates (ideal for users paid on mid-month intervals).
  - Dynamic App Accent Color palette customization.
* **Category Manager**: Add, delete, and modify categories. Custom category items feature emoji assigners and a 14-color palette picker. System-default categories (e.g., Salary, Food) display lock icons to prevent unintended deletion.
* **Budget Limits**: Define custom limits per category.
* **CSV Exporter**: Generates formatted `.csv` reports and invokes Android's standard sharing sheet to transfer data easily.
* **Demo Data Seeding**: Tap to populate the database with dummy transactions to test dashboard visual features.

---

## 📦 Dependencies

The app uses modern, lightweight libraries to maintain an offline profile:

| Library | Group / Package | Version | Purpose |
|---|---|---|---|
| **Room KTX** | `androidx.room:room-ktx` | `2.6.1` | Local SQLite database mapper |
| **Hilt Android** | `com.google.dagger:hilt-android` | `2.50` | Dependency injection compiler |
| **Hilt Navigation** | `androidx.hilt:hilt-navigation-compose` | `1.1.0` | Injects ViewModels into navigation routes |
| **DataStore** | `androidx.datastore:datastore-preferences` | `1.0.0` | XML-free settings key-value persistence |
| **Navigation Compose** | `androidx.navigation:navigation-compose` | `2.7.7` | UI navigation and backstack manager |
| **Lifecycle Compose** | `androidx.lifecycle:lifecycle-runtime-compose` | `2.7.0` | Lifecycle-aware flows (`collectAsStateWithLifecycle`) |
| **Google Fonts** | `androidx.compose.ui:ui-text-google-fonts` | `1.6.4` | Google Font provider for DM Sans and DM Serif |
| **Material 3** | `androidx.compose.material3:material3` | `1.2.0` | Material components, dynamic cards, sheets |
| **WorkManager** | `androidx.work:work-runtime-ktx` | `2.9.0` | Background task scheduling |
| **Biometrics** | `androidx.biometric:biometric` | `1.2.0-alpha05` | Local app lock security checks |
| **Coil** | `io.coil-kt:coil-compose` | `2.6.0` | Asynchronous image loading |

---

## 🚀 Local Development & Build Setup

### Prerequisites
* **Android Studio**: Jellyfish (2023.3.1) or newer.
* **JDK**: Java 17 configured in Android Studio Gradle settings.
* **SDK Tooling**: Android SDK 34 (API 34) or 36 (API 36).

### Quick Start
1. **Clone the repository**:
   ```bash
   git clone https://github.com/Akbarshoh404/Budget-Tracker.git
   cd Budget-Tracker
   ```

2. **Open in Android Studio**:
   - Go to `File -> Open` and select the cloned root directory.
   - Let Gradle sync completely.

3. **Compile and Run**:
   - Select your connected emulator or device.
   - Click the green **Run** button or use CLI Gradle wrapper scripts:
     ```powershell
     # Build debug APK
     ./gradlew assembleDebug

     # Install debug APK directly to active device
     ./gradlew installDebug
     ```

---

## 🔒 Privacy & Security

* **100% Offline**: No network permissions are declared in `AndroidManifest.xml` (except local features like vibration notifications). The application is physically incapable of transmitting tracking data.
* **App Lock Protection**: Leverages Android Biometric Prompt APIs. If enabled in Settings, the database and screen UI remain obscured behind fingerprint/face unlock prompts on cold starts.
* **Export & Backup**: Standard CSV output keeps data under user ownership. Data can be exported at any time or completely deleted using the **Clear All Data** setting.

---

## 📄 License

This project is licensed under the **MIT License**. Check the codebase root directory for licensing terms.
