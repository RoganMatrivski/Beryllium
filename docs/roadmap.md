# Beryllium roadmap

Beryllium is a Compose + M3 Expressive EPUB reader on Readium. It uses Lithium as a
feature reference, not as a template. Where it differs:

- Readium navigator and preferences instead of Lithium's own JS/WebView engine
- EPUB only
- BYOC (bring your own cloud) storage through
  [beryllium-core](https://github.com/RoganMatrivski/beryllium-core) (Rust, OpenDAL, BoltFFI)

Priority: read a book from the cloud first. Sync and backup come last.

## Building

The `:core` module's native libraries and Kotlin bindings are generated (and gitignored), so build the core once before Gradle:

1. Requirements: Rust with the Android targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `i686-linux-android`, `x86_64-linux-android`), the boltffi CLI matching the core crate's `boltffi` version (0.32.1), an NDK installed through the SDK Manager, and a beryllium-core checkout.
2. `pwsh scripts/build-core.ps1` (or `-CorePath <checkout>`, or set `BERYLLIUM_CORE`). It takes `ANDROID_HOME`/`ANDROID_NDK_HOME` from the environment if both are set (CI), otherwise reads the SDK from `local.properties` and picks the newest NDK, then runs `boltffi pack android --release`, and copies the outputs into `core/src/main/`.
3. Re-run it after changing the core. Gradle fails with "Core native libs missing" if you skip it.

CI (`.github/workflows/android.yml`) builds the core at the commit in `core.ref`, then runs `assembleDebug testDebugUnitTest lintDebug` on every push to master and on PRs. Instrumented tests (`connectedDebugAndroidTest`) are run locally only.

## Releasing

1. Release signing reads `BERYLLIUM_KEYSTORE`, `BERYLLIUM_STORE_PASSWORD`, `BERYLLIUM_KEY_ALIAS` and `BERYLLIUM_KEY_PASSWORD` from the environment. Locally, it can instead read a properties file named in `local.properties` as `beryllium.signing=<path>`, with keys `storePassword`, `keyAlias`, `keyPassword` and an optional `storeFile` (default: `beryllium-release.jks` next to the properties file). Without either, release builds are unsigned.
2. GitHub secrets for the release workflow: `SIGNING_KEYSTORE_B64` (base64 of the `.jks`), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.
3. If the core changed, push it and put its commit SHA in `core.ref`.
4. Tag and push: `git tag v1.2.3 && git push origin v1.2.3`. `.github/workflows/release.yml` builds the signed, R8-minified APK (`versionName` from the tag, `versionCode` from the workflow run number) and attaches it and `mapping.txt` to a GitHub Release. Tags with a `-` (like `v1.0.0-rc1`) become pre-releases.

## M1: Core in Beryllium
- [x] Bring the core into the app: `:core` module fed from core's `dist/android`
- [x] Script that sets `ANDROID_NDK_HOME` and runs `boltffi pack android --release`
- [x] Core: `new()` / `new_with_transport()` return `Result` instead of panicking across FFI
- [x] Core: Kotlin package `id.my.rgmtrv.beryllium.core` instead of `com.example.beryllium_core`
- [x] Core: drop the `test*` debug exports
- [ ] Optional: OkHttp `PlatformHttpTransport` (lithium_alt has one to port)

## M2: Read a book from the cloud
- [x] Storage profiles: form per scheme (B2 / S3 / WebDAV), test via `check()`, whole config AES-GCM encrypted with an Android Keystore key and stored in Room
- [x] `BookSource.Remote(profileId, path)` replaces the unused `S3` variant
- [x] Remote book grid: `get_books_meta_streamer` streams title, author and cover
- [x] Open: download to `cacheDir/remote/<fingerprint>.epub`, then open it like a local file. Progress is keyed by the book's identity (`BookIdentifier`: EPUB identifier, else content hash), so every copy of a book shares its position (restored in M6)
  - shortcut: `get_book` buffers the whole file in memory; switch to a streaming write if large EPUBs cause trouble
- [ ] Core: `get_epub_streamer` snapshots the scan before it finishes, and the scan swallows listing errors. The app works around both (waits for the count stream, calls `check()` first); fix them in core
- Later: presigned URL with range reads (no download, but no offline reading), profile editing, cache eviction

## M3: Reader settings actually apply
- [x] Theme and alignment flow into `ReflowableWebPreferences` (applied live); one shared theme list
- [x] Font family (publisher, serif, sans, mono, OpenDyslexic, AccessibleDfA), size, line height, margins, paged vs scroll
- [x] Settings in a bottom sheet; tap zones (edges turn pages, center toggles the bars)
- Later: bars overlay the page, so they cover the first and last lines while shown; per-book settings; custom fonts

## M4: Library shelf
- [x] Library → Reader navigation; the library is the home screen
- [x] Grid of local and remote books with covers and progress; sort, filter and search; Continue reading
- [x] Cloud storage synced into the library in the background (WorkManager); only new or changed files are re-read
- [x] Multi-select actions; categories
- Later: rename categories, book detail page, grid/list toggle, sort by progress

## M5: In-book navigation
- [x] TOC drawer, Readium search behind the existing search bar, footnote popups (only `epub:type="noteref"` links, which Readium detects)
- [x] Keep screen on, volume-key paging (paged layout only; Readium 3.4 can't page by screen in scroll mode)

## M6: Local folders
- [x] Folders picked with the system picker are a "Folder" storage kind: own chip, rescanned on launch and by Sync, unchanged files skipped by size + modified time
- [x] Copies of a book (folder, Add EPUB, cloud) keep their own tiles but share one reading position (`books.identity`, DB v4)
- Later: merge copies into one tile; cloud identity is a guess from the core (first `dc:identifier`) until the book is opened

## M7: Annotations
- [x] Bookmarks and highlights (4 colours, notes) in one `annotations` table keyed by book identity, so every copy shares them (DB v5, replaces the unused `bookmarks` table)
- [x] Selection menu (Highlight / Note / Copy); tap a highlight to recolour, annotate or delete it
- [x] Drawer tabs: Contents / Bookmarks / Highlights; Markdown export through the share sheet
- Later: underline style, overlapping highlights, searching annotations, per-annotation sync (M9)

## M8: Custom themes
- [x] Theme editor (name + page, text, link colours; HSV sliders, hex, contrast warning); custom themes live in `ReadingSettings`
- [x] App colors follow the reader theme (Material scheme built from it, status-bar icons flip for dark themes)

## M9: Backup and sync
- [x] Core `write()`, `list()`, and `NotFound` errors
- [x] Backup snapshots (`.beryllium/backups/`) and restore (snapshot wins, later additions stay)
- [x] Progress, bookmarks/highlights (tombstoned deletes), finished/categories and reader settings in one `.beryllium/sync.json`, last-writer-wins per item on `updatedAt` (one file instead of per-book files: 1 read + 1 write per sync)
- [x] Background sync with WorkManager: app start, leaving the reader, after a library sync, every 6 h, Sync now
- Later: conditional writes; purge old tombstones and snapshots; encrypt `sync.json` (notes are plain text in the bucket)

## M10: Polish
- [x] Accessibility: labels on icon-only controls, one TalkBack stop per book tile (title, author, progress), slider and option labels, checked at 200% font scale
- [x] Large screens: bigger covers at >= 840dp, storage list and form capped at 640dp, "Pages per screen" (Auto / One / Two; Auto is two on a wide landscape window)
- [x] R8 for release (`optimization { enable = true }`), keep rules for the BoltFFI bindings in `app/src/main/keepRules/`
- [x] Release signing from env or local properties; GitHub Actions CI and tagged releases
