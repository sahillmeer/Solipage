# Solipage

Solipage is a free, open-source, offline-first universal reading application for Android, built natively with **Kotlin** and **Jetpack Compose**.

No advertisements. No AI features. No mandatory accounts. No tracking.

---

## Current Release

| Field | Value |
| --- | --- |
| **Version** | `0.1.0` (`versionCode` `1`) |
| **Package ID** | `org.solipage.app` |
| **Minimum Android** | Android 8.0 (`minSdk 26`) |
| **Target / Compile SDK** | Android 16 (`targetSdk 36`, `compileSdk 36`) |
| **Supported ABIs** | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` |
| **Release APK Size** | `3,717,480` bytes (~3.55 MB, R8 minified & resource-shrunk) |
| **Release APK SHA-256** | `2a54eac880e18515c614b36a35f6940071c6c34cadcece21ef0842d4e9a4fc7e` |
| **Signing Certificate SHA-256** | `578f2284305b03dd751782b0c2c0118708d0f98b5b1ad528de0d6bb0dd30e56e` |

---

## Overview

Solipage is designed for everyday readers, students, and researchers who want a calm, minimal, and distraction-free reading environment. Documents stay on your device and are opened exclusively through Android's **Storage Access Framework (SAF)** with persisted URI permissions.

The main interface uses a floating glass-style bottom navigation dock with swipe switching across five destinations—**Home**, **Library**, **Collections**, **Notes**, and **Activity**—and hides all application chrome completely when reading.

---

## Features

### PDF & EPUB Reading
- **Native PDF engine** built on Android's `PdfRenderer` with off-thread page rendering, LRU bitmap caching, vertical scrolling and horizontal paginated modes, pinch-to-zoom, double-tap zoom, pan, fit-to-width, and page-jump navigation.
- **Native EPUB engine** powered by [Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) `3.1.2` (`EpubParser` + `EpubNavigatorFragment`), with paginated and scrolling modes, table of contents navigation, previous/next chapter controls, and an offline-only HTTP client that rejects remote requests. *(EPUB 2, EPUB 3, and fixed-layout handling are delegated to Readium `3.1.2`; Solipage does not add custom fixed-layout logic.)*
- **Persistent reading position** storing page indices for PDFs and Readium Locators + progression for EPUBs.

### Reading Themes & Typography
- **PDF appearance modes:** `Original`, `Warm Paper`, and `Dark Reading` using luminance/chroma-based bitmap transformation with separate transformed-page caching (defaults to `Original`).
- **EPUB typography controls:** font size, font family (including bundled `OpenDyslexic`, `AccessibleDfA`, and `iA Writer Duospace`), line spacing, paragraph spacing, page margins, text alignment, and publisher default styling toggle.
- **Reading presets:** four built-in presets (`Comfort`, `Study`, `Night`, `Classic`) that keep PDF and EPUB settings independent.

### Page-Turn Animations
- Four selectable page-turn modes for both PDF and EPUB:
  - `Instant` — immediate page switch with no transition
  - `Slide` — smooth horizontal transition
  - `Page Curl` — custom curl animation with curvature and shading
  - `3D Flip` — perspective vertical-axis page rotation
- Respects Android's reduced-motion setting (`ANIMATOR_DURATION_SCALE`) and in-app animation preferences.

### Highlights & Annotations
- **Cross-format highlighting** in five colours (`Amber`, `Sage`, `Sky`, `Rose`, `Lavender`) with optional attached annotations.
- **EPUB highlighting** using Readium's `SelectableNavigator` and `DecorableNavigator` with persistent locator-based decorations.
- **PDF highlighting** using native `PdfRenderer` text selection on supported Android versions (API 35+ and API 31–34 with S SDK Extension ≥ 13) and zero-dependency manual region highlighting on unsupported devices or scanned PDFs.
- **In-reader highlights sheet** for browsing, filtering by colour, editing, deleting, and jumping directly to a highlighted passage inside both PDF and EPUB readers.

### Unified Notes Management
- Central **Notes** screen combining standalone notes with highlights from both PDF and EPUB.
- Content tabs (`All`, `Highlights`, `Notes`), live search, and filtering by document, highlight colour, and format.
- Sorting (`Recent`, `Oldest`, `Book`, `Colour`), copyable excerpt text, delete confirmation dialogs, and one-tap navigation back to the original document location.

### Reading Statistics & Activity Tracking
- Lifecycle-aware reading session tracking (starts when a document is ready, pauses in the background, resumes in the foreground, finalizes on exit) without counting background time.
- **Activity** screen featuring:
  - Date-range filters (`Today`, `7 days`, `30 days`, `90 days`, `All time`)
  - Interactive daily and weekly reading activity bar charts
  - Book-comparison bar chart
  - Interactive reading-time distribution donut chart with tap selection and percentages
  - Full **Most Read** list with sorting
  - Per-book detail sheets showing total reading time, session count, average duration, progress, and last opened date

### Personalization Options
- **App theme:** `Light`, `Dark`, `AMOLED`, or `System default`
- **Accent colour:** 8 predefined accent options
- **Interface font:** `System`, `Sans-serif`, or `Serif`
- **Animation preference:** `Full`, `Subtle`, or `Off`
- **Haptic feedback:** `On` / `Off`
- **Interface density:** `Comfortable` or `Compact`
- **Reading behaviour:** keep screen awake, orientation lock (`Auto`, `Portrait`, `Landscape`), volume-button page navigation, auto-hiding reader controls, and visibility toggles for clock, battery, and page/progress indicators.

### Library & Collections
- **Library** with grid/list toggle, live search, format filtering, sorting, recently added shelf, generated cover thumbnails, and multi-file SAF import.
- **Collections** for organizing documents into user-created collections stored locally in Room.

### Offline-First & Ad-Free
- Operates completely offline with no accounts, no cloud sync, no advertisements, and no analytics or telemetry SDKs in the app or its dependencies.

---

## Screenshots

Genuine screenshots captured directly from Solipage `v0.1.0` on Android:

| Home | Library | PDF Reader & Highlighting | Reading Settings |
| :---: | :---: | :---: | :---: |
| <img src="https://github.com/user-attachments/assets/33002758-0474-470a-b5ac-e5a8df80e12a" width="210" alt="Solipage Home screen" /> | <img src="https://github.com/user-attachments/assets/2e3719f4-3809-43f4-8194-1922679cd5ad" width="210" alt="Solipage Library screen" /> | <img src="https://github.com/user-attachments/assets/67649ce8-d8b5-485e-b126-dbcc1639689c" width="210" alt="Solipage PDF reader with Warm Paper theme and highlight toolbar" /> | <img src="https://github.com/user-attachments/assets/92493806-9294-48ca-8e3c-a3aba676681c" width="210" alt="Solipage Reading Settings sheet" /> |
| Continue Reading, Recently Opened & Quick Access | Offline document grid, search & format filters | Warm Paper mode with multi-line highlight toolbar | Presets, appearance, desk tone & page transitions |

| Notes & Highlights | Collections | Reading Statistics |
| :---: | :---: | :---: |
| <img src="https://github.com/user-attachments/assets/a503df28-00ba-4c7f-afbf-e85d7c136253" width="210" alt="Solipage Notes and Highlights screen" /> | <img src="https://github.com/user-attachments/assets/1b5614de-fbbf-4b41-bf21-e4ccb5c9b639" width="210" alt="Solipage Collections screen" /> | <img src="https://github.com/user-attachments/assets/b2b6059d-808c-4214-98f5-5b9b8c4aeea3" width="210" alt="Solipage Reading Statistics screen" /> |
| Unified highlights, filters, sorting & actions | User-created collections for organizing books | Book comparison bar chart, donut chart & breakdown |

---

## Installation

### From a Release APK
1. Download `app-release.apk` from the GitHub Releases page.
2. *(Optional)* Verify the file checksum:
   ```bash
   sha256sum app-release.apk
   ```
   Compare the output against the SHA-256 listed in the release notes (`2a54eac880e18515c614b36a35f6940071c6c34cadcece21ef0842d4e9a4fc7e` for `v0.1.0`).
3. On your Android device, allow installation from the app you used to download the APK (when prompted) and install it.

> [!NOTE]
> Debug builds use package ID `org.solipage.app.debug` and can be installed side-by-side with the release build (`org.solipage.app`).

### Building from Source
Requirements:
- JDK 17 or 21
- Android SDK with `compileSdk 36`
- *(ARM64 Linux hosts only)* Set `android.aapt2FromMavenOverride` in your user-level `~/.gradle/gradle.properties` to a native `aarch64` `aapt2` binary.

```bash
# Run unit tests and build a debug APK
./gradlew testDebugUnitTest assembleDebug
```

To build a **signed release APK**, configure your own keystore using environment variables:
- `SOLIPAGE_KEYSTORE_PATH`
- `SOLIPAGE_STORE_PASSWORD`
- `SOLIPAGE_KEY_ALIAS`
- `SOLIPAGE_KEY_PASSWORD`

Alternatively, place an untracked `keystore.properties` file in the project root or at `~/.solipage/signing/keystore.properties`, then run:
```bash
./gradlew testDebugUnitTest assembleRelease
```

Release builds fail explicitly if signing credentials are missing so an unsigned release APK is not produced silently. Debug builds and unit tests do not require signing credentials.

---

## Technical Stack

- **Language:** Kotlin `2.2.21`
- **UI:** Jetpack Compose (BOM `2026.03.01`), Material 3, Navigation Compose `2.9.5`
- **PDF Rendering:** Android `android.graphics.pdf.PdfRenderer`
- **EPUB Engine:** Readium Kotlin Toolkit `3.1.2` (`readium-shared`, `readium-streamer`, `readium-navigator`)
- **Local Storage:** Room `2.8.1` (schema v4 with explicit migrations, KSP `2.2.21-2.0.5`) and `SharedPreferences`
- **Async:** Kotlin Coroutines `1.10.2` & Flow
- **Core Library Desugaring:** `desugar_jdk_libs` `2.1.5`
- **Build System:** Gradle `8.13` / Android Gradle Plugin `8.13.2` (R8 minification & resource shrinking enabled for release)
- **Testing:** JUnit `4.13.2` & `kotlinx-coroutines-test` (`118` unit tests passing)

---

## Privacy & Permissions

The merged release manifest declares **only** the standard AndroidX internal permission:
- `org.solipage.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`

Solipage does **not** request:
- `INTERNET` or `ACCESS_NETWORK_STATE`
- `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, or `MANAGE_EXTERNAL_STORAGE`

All documents are opened via Android's Storage Access Framework (SAF). Readium's network layer is configured with an offline-only HTTP client that rejects remote requests. All library metadata, collections, notes, highlights, reading positions, and session statistics are stored locally on your device.

---

## Known Notes & Limitations

- Release verification has been completed with automated unit tests, R8/resource-shrinking checks, and `apksigner` verification. Physical-device testing of the signed `v0.1.0` release APK is still pending for final confirmation of rendering, EPUB 2/3 & fixed-layout compatibility, `Page Curl`/`3D Flip` transitions, and touch interactions across devices.
- Native PDF text selection requires Android 15 (API 35+) or Android 12–14 (API 31–34) with S SDK Extension ≥ 13; older devices and scanned PDFs use manual rectangular region highlighting.
- Only PDF and EPUB formats are supported in `v0.1.0`.

---

## License

Solipage's original source code is licensed under the **MIT License** — see [LICENSE](LICENSE).

Third-party libraries, Readium assets, and bundled fonts retain their respective original licences — see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
