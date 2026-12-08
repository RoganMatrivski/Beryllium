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
2. `pwsh scripts/build-core.ps1` (or `-CorePath <checkout>`, or set `BERYLLIUM_CORE`). It reads the SDK from `local.properties`, picks the newest NDK, runs `boltffi pack android --release`, and copies the outputs into `core/src/main/`.
3. Re-run it after changing the core. Gradle fails with "Core native libs missing" if you skip it.

## M1: Core in Beryllium
- [x] Bring the core into the app: `:core` module fed from core's `dist/android`
- [x] Script that sets `ANDROID_NDK_HOME` and runs `boltffi pack android --release`
- [x] Core: `new()` / `new_with_transport()` return `Result` instead of panicking across FFI
- [x] Core: Kotlin package `id.my.rgmtrv.beryllium.core` instead of `com.example.beryllium_core`
- [x] Core: drop the `test*` debug exports
- [ ] Optional: OkHttp `PlatformHttpTransport` (lithium_alt has one to port)

## M2: Read a book from the cloud
- [ ] Storage profile: form per scheme (B2 / S3 / WebDAV), test via `check()`, secrets in Keystore-backed storage, the rest in Room
- [ ] `BookSource.Remote(profileId, path)` replaces the unused `S3` variant
- [ ] Remote book list: `get_books_meta_streamer` streams title, author and cover
- [ ] Open: download to `cacheDir/remote/<fingerprint>.epub`, hand it to `PublicationRepository`, key progress by fingerprint
  - shortcut: `get_book` buffers the whole file in memory; switch to a streaming write if large EPUBs cause trouble
  - alternative: Readium opens a presigned URL with range reads (no download, but no offline reading)

## M3: Reader settings actually apply
- [ ] Theme and alignment flow into `ReflowableWebPreferences`; one shared theme list
- [ ] Font family and size, line height, margins, paged vs scroll
- [ ] Settings in a bottom sheet; tap zones

## M4: Library shelf
- [ ] Library → Reader navigation
- [ ] Grid of local and remote books with covers and progress; sort, filter and search
- [ ] Multi-select actions; categories

## M5: In-book navigation
- [ ] TOC drawer, Readium search behind the existing search bar, footnote popups
- [ ] Keep screen on, volume-key paging

## M6: Local folders
- [ ] SAF tree folders, WorkManager scanner, dedupe by fingerprint

## M7: Annotations
- [ ] Bookmarks (table already exists), highlights and notes, TOC / bookmarks / highlights drawer, export

## M8: Custom themes
- [ ] Theme editor; app colors follow the reader theme

## M9: Backup and sync
- [ ] Core `write()`
- [ ] Backup and restore to a storage profile
- [ ] Per-book progress, bookmarks and highlights as JSON in the bucket, last-writer-wins on `updatedAt`
- [ ] Background sync with WorkManager

## M10: Polish
- [ ] Accessibility, large-screen layouts, R8 rules, signing, CI
