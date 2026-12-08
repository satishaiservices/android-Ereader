# ePustak

An offline-first native Android e-reader built with **Kotlin**, **Jetpack Compose Material 3**, and **MVVM Clean Architecture**, configured for cloud compilation via **GitHub Actions** (`ubuntu-latest`, Temurin JDK 21) with zero local Android SDK required.

## Highlights

- **Application ID**: `in.satishyadav.epustak` (`versionName = 1.0.0`, `versionCode = 1`)
- **Toolchain**: Gradle `9.3.1`, AGP `9.1.0`, Kotlin `2.4.20`, KSP `2.3.14`, Compose BOM `2026.09.00`, Room `2.7.1`, DataStore Preferences `1.1.7`
- **SDK Targets**: `minSdk = 29` (Android 10), `targetSdk = 36`, `compileSdk = 37`
- **Minimalist Kindle-Inspired UI & Annotation Controls**:
  - 7-item uncluttered Top Bar (`24.dp` ePustak icon, single-line title, Day/Night toggle, Pen/Pencil with color dot, Highlighter with color dot, About `i`, and Three-Dot menu)
  - 5-color Day/Night adaptive Highlighter + Off option (`Warm Yellow`, `Mint Green`, `Sky Blue`, `Rose Pink`, `Soft Amber`)
  - Dual-mode 5-color Pen/Pencil (`Freehand Drawing` + `Typed Note/Comment` + Off option)
  - Three-Dot menu housing Home, Open File/Folder, Go To, Mark/Unmark Favourite, Export Annotated PDF, Undo Highlighting, Undo Comments, Select Theme, and Text & Display Settings
  - About `i` dialog with developer bio and clickable + copyable Email, Website, Phone/WhatsApp, and LinkedIn links
- **Multi-Format Offline Rendering Engine**:
  - **PDF (`.pdf`)**: Native `PdfRenderer` with LRU tile caching (screen width & zoom) + `pdfbox-android` text extraction, selection coordinates, and search
  - **EPUB (`.epub`)**: Pure Kotlin ZIP + XML/XHTML parser (`container.xml`, OPF spine/manifest, NCX/Nav TOC, embedded images)
  - **Word (`.docx`, `.doc`)**: Apache POI (`XWPFDocument` / `HWPFDocument`) rendering headings, bold/italic styles, lists, tables, and embedded images
  - **Excel & CSV (`.xlsx`, `.xls`, `.csv`)**: Multi-sheet tabs with frozen header row and 2D horizontal/vertical scrolling grid
  - **PowerPoint (`.pptx`, `.ppt`)**: Slide cards with text, bullets, tables, embedded images, and speaker notes
  - **Text & Markup (`.txt`, `.md`, `.html`, `.htm`, `.rtf`)**: Styled formatting using the active theme colors
- **Unified Text Interaction & 1.5s Kindle Dictionary Popup**:
  - Preserves standard Android drag-to-select & Copy (`SelectionContainer`)
  - 1500 ms stationary touch-and-hold on any word triggers haptic feedback and opens a Kindle-style Dictionary Bottom Card (IPA phonetic, part of speech, meanings, examples, synonyms, Copy button)
- **Offline Storage & WAL Room Database**:
  - Room `2.7.1` configured in SQLite WAL mode (`PRAGMA journal_mode=WAL; PRAGMA synchronous=NORMAL; PRAGMA foreign_keys=ON;`) with strictly parameterized queries
  - `BookEntity` (SHA-256 `fileHash` PK), `HighlightEntity` (CASCADE FK, 5 highlight colors), and `AnnotationNoteEntity` (`INK_STROKE` normalized `0.0..1.0` coordinates + `MARGIN_NOTE`)
  - Auto-Bookmark persists `lastPositionIndex` and `lastScrollOffset` (`0.0..1.0`) on page turns, scroll pauses, and `ON_PAUSE` / `ON_STOP` lifecycle events
- **Local SAF Browser & Favorites**:
  - Supports `OpenDocument`, `OpenMultipleDocuments`, and `OpenDocumentTree` with persistent read permissions
  - Library tabs for **Recent**, **Favorites** (one-tap star toggle), and **All Files**, plus search & format chips
- **~120,000-Word Offline WordNet 3.1 Dictionary**:
  - Gradle task `:app:generateOfflineDictionary` compiles `app/src/main/assets/dictionary.db` from WordNet 3.1 lexical data (`word`, `lemma`, `phonetic` IPA, `part_of_speech`, `definition`, `usage_example`, `synonyms`)
  - Atomically copied to `noBackupFilesDir` on first launch and queried read-only via indexed `COLLATE NOCASE` lookups in <15 ms
- **Offline Security Hardening**:
  - Zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions in `AndroidManifest.xml`
  - `android:usesCleartextTraffic="false"` and `android:allowBackup="false"`
  - Toggleable `FLAG_SECURE` screen-capture privacy option in Settings
  - `SafUriValidator` guards all Storage Access Framework URIs & EPUB archive entries against path traversal / Zip Slip
  - All document parsers (EPUB, PDF via `PdfRenderer`, TXT, Markdown, HTML) run in isolated `Dispatchers.IO` coroutines with structured `try-catch` guards
- **7-Theme Engine & 06:00 / 18:00 Auto-Scheduler**:
  - `DayNightScheduler` switches between Day (`06:00–17:59`) and Night (`18:00–05:59`) via coroutine boundary timers and `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_DATE_CHANGED` broadcast receivers, plus manual Day/Night/Auto override
  - 7 selectable themes: Coffee (Default), Aquatic Blue, Lavender, Emerald Sage, Crimson Slate, Sepia E-Ink (flat matte), and Pure Black & White (OLED Night)
- **Adaptive UI**: Smooth Portrait and Landscape support on phones and tablets (`NavigationBar` / `NavigationRail`, adaptive grids, centered reading column)
- **Release Optimization**: R8 code shrinking and resource shrinking enabled with strict ProGuard rules

## Cloud Compilation (GitHub Actions)

Workflow: [android.yml](.github/workflows/android.yml)

1. Sets up Temurin JDK 21 on `ubuntu-latest`
2. Provisions Android SDK API 37 (`platforms;android-37.0`, `build-tools;37.0.0`)
3. Provisions Gradle `9.3.1`
4. Runs `gradle testDebugUnitTest lintDebug` (Robolectric SDK 35 QA & security suite + Android Lint)
5. Builds `assembleDebug` and `assembleRelease` (with R8 + resource shrinking)
6. Verifies zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions in the merged release manifest
7. Uploads debug and release APKs as GitHub Actions artifacts
