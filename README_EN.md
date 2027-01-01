<p align="center">
  <img src="README_FILES/logo.png" width="128" alt="Tally Ledger app icon">
</p>

<h1 align="center">Tally Ledger (专注记账)</h1>

<p align="center">
  <strong>Keep your ledger clear. Keep your data yours.</strong><br>
  A local-first, open-source personal finance and asset app for Android
</p>

> **Origin & Acknowledgements**: This project is a fork of [Murchey/inkqilin-ledger](https://github.com/Murchey/inkqilin-ledger) (墨麒麟记账 · InkQilin Ledger). We sincerely thank the original author Murchey and all upstream contributors for their open-source work. Copyright of the upstream project remains with its original author. This fork is a derivative work distributed under [GNU GPL-3.0](LICENSE); all modifications are likewise licensed under GPL-3.0, and the complete source is public at [superxyline/Tally-Ledger](https://github.com/superxyline/Tally-Ledger). Under GPL-3.0 you are free to use, modify, and redistribute this software, provided you preserve the same license and copyright notices.
>
> **Fork changes (v0.1.0)**: renamed to 专注记账 (Tally Ledger) with package `com.superxyline.tally` and a new app icon; added the notification-shade quick record tile with a bottom quick-entry sheet; removed notification-based automatic bookkeeping; expanded default categories, common note presets, currencies, bank issuers, and platform monthly-pay brands; update checks now use only this fork's GitHub repository (Gitee removed).

<p align="center">
  <a href="README.md">中文</a> ·
  <a href="#download">Download</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#features">Features</a> ·
  <a href="#quick-start">Quick Start</a> ·
  <a href="#contributing">Contributing</a>
</p>

<p align="center">
  <a href="https://github.com/superxyline/Tally-Ledger/releases"><img src="https://img.shields.io/github/v/release/superxyline/Tally-Ledger?style=flat-square&label=release" alt="GitHub Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square" alt="License: GPL-3.0"></a>
  <a href="#requirements"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+"></a>
  <a href="#tech-stack"><img src="https://img.shields.io/badge/Kotlin-1.9.22-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 1.9.22"></a>
</p>

Tally Ledger (专注记账, forked from InkQilin Ledger) is an open-source Android personal finance app built with Kotlin, Jetpack Compose, and Material 3. It keeps everyday income and expenses, bank cards and assets, budgets, recurring bills, statistics, a relationship gift ledger, and a bookkeeping photo album in one ledger. A notification-shade quick record tile, AI analysis, and batch OCR can be enabled as needed.

The project is **local-first**: there is no account system, ad SDK, or analytics, and ledger data is stored on your device by default. In Basic mode, AI is not part of the ledger flow; network features such as AI, OCR, and cloud backup only use services you configure and trigger yourself.

> English companion to [README.md](README.md). The old [README_CN.md](README_CN.md) file is kept only as a redirect.

## Download

- [GitHub Releases](https://github.com/superxyline/Tally-Ledger/releases) (the only release channel for this fork)
- Current version: **v0.1.0**; release asset `Tally-ledgerV0.1.0.apk`; **Android 8.0 (API 26)** or later is required.

> **Signing and updates**: release APKs use the **public debug key** in this repository (`signing/public-debug.keystore`). Anyone can create an APK with the same signature; download from the official release above. If a differently signed build is installed, export or back up your data before switching: Android requires uninstalling it, which removes app data.

## Screenshots

> Screenshots were captured on an Android test device running v1.8.0. The sample data is for demonstration only.

| Home | Add transaction | Statistics |
| :---: | :---: | :---: |
| <img src="README_FILES/screenshots/01-home.png" width="250" alt="Home: bank card stack, monthly income and expenses, budget, and a seven-day trend"> | <img src="README_FILES/screenshots/02-add-transaction.png" width="250" alt="Add transaction: the keypad evaluates (20+5)*2 and shows 50"> | <img src="README_FILES/screenshots/03-statistics.png" width="250" alt="Statistics: monthly spending, period comparison, daily average, and a trend chart"> |
| Home · bank cards, monthly totals, budget, and a 7-day trend | Add transaction · arithmetic keypad with a live result | Statistics · period and account filters, comparison, and trends |

| Assets | RenQing ledger | Calculators |
| :---: | :---: | :---: |
| <img src="README_FILES/screenshots/04-assets.png" width="250" alt="Assets: bank balances, non-balance assets, and asset allocation"> | <img src="README_FILES/screenshots/05-renqing.png" width="250" alt="RenQing: yearly net amount, received and given totals, and gift records"> | <img src="README_FILES/screenshots/06-calculators.png" width="250" alt="Calculators: compound interest, income tax, savings goal, installments, and DCA"> |
| Assets · bank balances, other assets, and allocation | RenQing · yearly net amount, records, and contacts | Calculators · compound interest, tax, savings, installments, and DCA |

## Features

### Bookkeeping, Budgets, and Home

- **Entries and linked accounts**: expense, income, and repayment/transfer, with source and destination accounts for repayment/transfer. Payment accounts link to bank card and wallet balances.
- **Arithmetic keypad**: supports `+`, `−`, `×`, `÷`, and parentheses (for example `(20+5)×2`), with a live result.
- **Home and budgets**: monthly income, expenses, and net balance with month selection; a swipeable bank-card stack; budget progress and overspending warnings; a 7-day trend.
- **Bills and configuration**: keyword search, swipe actions to edit or delete with the browsing position preserved; configurable accounting-month start day; optional multi-currency without automatic exchange-rate conversion.

### Bank Cards, Assets, and Recurring Bills

- **Bank cards**: debit and credit cards with bank, account name, currency, optional last four digits, current balance, and bank brand icon.
- **Linked balances and assets**: card and wallet balances follow linked transactions, and Assets summarizes bank balances by currency. Non-balance assets cover real estate, vehicles, stocks, funds, insurance, deposits, digital assets, and other (8 types), with value history kept.
- **Recurring bills**: daily, weekly, monthly, and yearly schedules; due reminders; one-tap generation; pause/resume; deleted bills go to a recycle bin for restore or permanent deletion.

### Statistics and AI

- **Period statistics**: weekly, monthly, yearly, and custom ranges; account filters including unlinked entries; trend and share views; category ranking and drill-down; period comparison and daily average.
- **AI analysis** (Smart mode): a financial score and spending hints for the selected period. A confirmation dialog appears before sending, and only per-currency totals (amounts, counts, and category sums) are sent; raw transactions, notes, account names, and contacts are not.
- **AI and OCR**: separate API URL, model, and key for analysis and OCR, with OpenAI Chat Completions, OpenAI Responses, and Anthropic Messages support. Batch OCR works on images or the bookkeeping album, and each result can be edited before import.

### Quick Record Tile and Categories

- **Notification-shade quick record**: after adding the 「快捷记账」 tile to Quick Settings, tap it on a payment success or bill detail page to open a bottom quick-entry sheet; with the optional screen-read permission enabled, the amount, merchant, time, and category recognized from the current page are prefilled for you to adjust and save.
- **Categories**: built-in expense categories (food, transport, shopping, daily necessities, clothing, housing, medical, education, entertainment, and more) plus income categories (salary, bonus, part-time, investment, red packet, reimbursement, and more); custom keyword rules are supported and notes take part in categorization.

### RenQing Ledger and Bookkeeping Album

- **RenQing (relationship gift ledger, optional tab)**: record weddings, funerals, birthdays, housewarmings, graduations, baby celebrations, and more; manage contacts, relationships, and search; use tags with icons and colors; view yearly net amounts, monthly trends, and rankings; export gift records and contacts to Excel.
- **Bookkeeping album (optional tab)**: capture with the system camera or pick images from the gallery, swipe between photos, select and delete in batches, and use photos directly as an OCR source.

### Data, Import/Export, and Backup

- **Import/export**: export the main ledger by date range to Excel or CSV and gift records/contacts to Excel; download templates and import the app format, WeChat bill format, and Alipay bill format (bill imports skip fully refunded or closed records).
- **Local and cloud backup**: local zip export, restore, and delete; Tencent Cloud COS and WebDAV with your own credentials, including weekly or monthly automatic backups.
- **Encryption and safety**: optional AES-256-GCM encryption (PBKDF2-HmacSHA256-derived key); a safety copy before restore; local backups overwritten before deletion; COS deletions verified gone; transactions hard-deleted with SQLite `secure_delete` enabled.
- **Storage**: inspect and clear space used by the album, backups, and cache.

### Personalization, Tools, and Widgets

- **Basic / Smart and feature switches**: Basic hides smart features, Smart exposes AI analysis; RenQing, bookkeeping album, OCR, and multi-currency can each be enabled or disabled.
- **Appearance**: light, dark, or follow-system; custom primary color, income/expense colors, home background and opacity, and primary currency card color.
- **Widgets and calculators**: overview, quick entry, and multi-tool calculator widgets refresh after theme changes; compound interest, Chinese personal income tax, savings goal, installment true APR, and DCA calculators are built in.
- **Update checks**: releases are checked and downloaded only from this project's GitHub repository [superxyline/Tally-Ledger](https://github.com/superxyline/Tally-Ledger); optional automatic startup check, manual check, configurable repository, and GitHub proxy sources.

## Privacy and Data Safety

- **Local and controllable**: no account, ad SDK, or analytics. Ledger, gift, asset, category, settings, and album data are stored in app-private storage by default; in Basic mode, ledger data does not leave the device.
- **Optional network use**: update checks can be turned off; AI analysis, OCR, and COS/WebDAV backup only use the services you configure and trigger, and the developer does not store your ledger or keys.
- **Permissions and boundaries**: camera/storage are used for photos, image selection, and import/export; optional accessibility access is used only by quick record to read the current payment page text and can be revoked at any time; AI analysis sends only per-currency aggregates (not raw transactions or notes); OCR sends the images you select; backups can use AES-256-GCM and restores create a safety copy first.
- **Deletion and reporting**: transactions are hard-deleted with SQLite `secure_delete`; local backups are overwritten before deletion, and COS deletions are verified. The in-app **Settings → About → Privacy Policy** is authoritative; source: [PrivacyPolicy.kt](app/src/main/java/com/superxyline/tally/ui/screens/PrivacyPolicy.kt). Report security issues through GitHub private vulnerability reporting, not with sensitive data in a public issue.

## Tech Stack

Kotlin 1.9.22 · Jetpack Compose / Material 3 · Room 2.6.1 · DataStore · Navigation Compose · WorkManager · Apache POI 5.2.3 · OkHttp 4.12.0 · KoalaPlot · Android Gradle Plugin 8.2.2 / Gradle 8.5

## Requirements

- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17; Android SDK compileSdk 34 and build-tools 34.0.0
- Minimum device: Android 8.0 (API 26)
- Optional ADB for installing debug builds and collecting logs

## Quick Start

~~~bash
git clone https://github.com/superxyline/Tally-Ledger.git
cd Tally-Ledger

# Unit tests
./gradlew testDebugUnitTest

# Debug and release APKs (release is signed with the public debug key)
./gradlew assembleDebug assembleRelease

# Install on a connected device
./gradlew installDebug
~~~

On Windows, use `.\gradlew.bat` instead of `./gradlew`, or open the project in Android Studio and click **Run**. Local build scripts:

- `build_debug_apk.bat`: builds a debug APK under `dist/`;
- `build_release_apk.bat [versionName] [versionCode]`: builds a release APK under `dist/release/`. Versions default to the values in `app/build.gradle.kts`; pass arguments only for temporary local testing, and an upgrade install needs a `versionCode` higher than the installed one.

Outputs: `app/build/outputs/apk/debug/app-debug.apk` and `app/build/outputs/apk/release/app-release.apk`.

> `settings.gradle.kts` configures Alibaba Cloud Maven mirrors for builds in China; GitHub Actions prefers the official repositories.
>
> GitHub Actions is used for manual builds and releases only (see [RELEASING.md](.github/RELEASING.md); supports release and debug build types). It does not run on pull requests or normal pushes, so run tests locally before opening a PR.

## Contributing

Bug reports, feature suggestions, documentation fixes, and pull requests are welcome on this fork's GitHub repository.

1. Search existing issues first; discuss larger feature, data-model, or behavior changes before implementing. Include the app version, device/OS, reproduction steps, and redact private data.
2. Fork this repository and create a focused branch from `main`.
3. Before merging, pass `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`; attach screenshots or recordings for UI changes; do not commit API keys, signing keys, real bills, or real contacts.
4. General issues are also welcome upstream at [Murchey/inkqilin-ledger](https://github.com/Murchey/inkqilin-ledger).

## Recent Updates

- **v0.1.0 (2027-01-01)**: first open-source release of this fork. Based on upstream InkQilin Ledger with secondary development: renamed to Tally Ledger with a new icon, notification-shade quick record tile, automatic bookkeeping removed, expanded default categories/common notes/currencies/banks and monthly-pay platforms, and GitHub-only update repository.
- Upstream history (V1.8.x etc.) is available in [upstream Releases](https://github.com/Murchey/inkqilin-ledger/releases).

## Support

If this fork helps you, please give [superxyline/Tally-Ledger](https://github.com/superxyline/Tally-Ledger) a star. Please also support and thank the upstream project: [Murchey/inkqilin-ledger](https://github.com/Murchey/inkqilin-ledger).

## License

Licensed under the [GNU General Public License v3.0](LICENSE), consistent with the upstream project [Murchey/inkqilin-ledger](https://github.com/Murchey/inkqilin-ledger). You may use, modify, and redistribute this software under GPL-3.0; derivative distributions must retain the GPL-3.0 license, copyright notices, and corresponding source code. Upstream copyright remains with its original author, and modifications in this fork are likewise licensed under GPL-3.0.
