# Pulchi improvement programme — shared context for all agents

Project: Android Kotlin / Jetpack Compose budget app at `D:\Projects\Mobile Development\Pulchi`
(module `app`, package `uz.angrykitten.pulchi`, code in `app/src/main/java/uz/angrykitten/pulchi`,
tests in `app/src/test/java/uz/angrykitten/pulchi`).

Primary user: lives in Uzbekistan, mixes UZS and USD, phone may be in English, Russian or Uzbek (Latin).

## Stack and conventions
- Hilt, Room (current DB version in `data/local/AppDatabase.kt`; schemas exported to `app/schemas`; every
  migration needs a test in `AppDatabaseMigrationTest.kt`), DataStore (`data/datastore/UserPreferences.kt`),
  WorkManager (`worker/`), Glance widgets (`widget/`).
- Money: `Long` minor units = major × 100 for EVERY currency (`domain/model/Money.kt`). Format only via
  `MoneyFormatter` (comma grouping). Numeric inputs use `ThousandsSeparatorTransformation`
  (`ui/util/ThousandsSeparator.kt`) and helpers in `ui/components/PulchiAmountInput.kt`.
- Currency: transactions store `amountMinor` in their WALLET's currency (+ optional `originalAmountMinor` /
  `originalCurrency` = what the user typed). Totals convert to base currency (`UserPreferences.currencySymbol`)
  through `data/fx/BaseCurrencyConverter.kt` (`CurrencySnapshot`). Rates: `data/fx/ExchangeRateRepository.kt`
  (offline-first, cached). Only code in `data/fx/` may touch the network (enforced by `OfflineManifestTest`).
- UI: liquid-glass design system — `Modifier.glass` (`ui/glass/Glass.kt`), `PulchiTheme.colors`, components in
  `ui/components` (PulchiKit.kt, PulchiGlassControls.kt incl. `PulchiTextField`, `GlassIconButton`,
  PulchiChip.kt, PulchiSwipeActions.kt, PulchiToastHost.kt, PulchiFxStatus.kt), motion in `ui/motion`
  (`PulchiMotionModifiers.kt`, honour `LocalPulchiReducedMotion`), haptics `LocalPulchiHaptics`.
  Privacy masking: `Modifier.privacyRedact` / `PulchiMoneyText`.
- Strings: every user-visible string in English + Russian + Uzbek Latin (`res/values`, `values-ru`, `values-uz`).
  Each agent puts NEW strings in its OWN new file `strings_<agentname>.xml` in all three folders, so agents
  never edit the same string file. Russian plurals need one/few/many/other.
- Text fields show example placeholders ("e.g. …"). Names auto-capitalise the first letter.

## Working rules (several agents edit this checkout at the same time)
- Edit ONLY files your brief says you own. If you truly need a small additive change elsewhere, re-read the
  file immediately before a minimal edit and mention it in your report.
- Verify with `cd "D:/Projects/Mobile Development/Pulchi" && ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --console=plain -q`.
  Gradle may wait on another agent's build lock — fine. If KSP fails with a NoSuchFileException from a
  concurrent build, just retry. Errors in files you don't own come from other agents: report, don't fix.
- Add unit tests for logic you change (Robolectric + in-memory Room is available; see existing tests).
- Do not commit, push, or change Gradle dependency versions unless your brief says so.
- Final report: per-file changes, decisions you made, test/compile result, anything unfinished.
