# Data Manager

Data Manager is TheKami’s Android internet usage dashboard. It reads Android’s on-device network records and does not require an account or a connection to show usage.

## Dashboard

- **Overview:** Today, Yesterday, Last 7 Days, and This Month, with Wi-Fi, mobile, upload, download, and the top visible app when available.
- **Apps:** launcher-visible apps with real icons, network sorting, and per-app details. Packages that share a UID can share a measurement.
- **History:** interactive daily trends for the last 7 or 30 days. Missing measurements create gaps rather than zero-valued points.
- **Storage:** internal data partition and accessible mounted removable volumes. On Android 8 and newer, Usage Access enables per-app storage ranking and shared-media totals when Android supplies them. Cache is already part of app data and is not counted twice.
- **Widget:** one resizable home-screen widget. Resize vertically for network and storage metrics and, at the largest size, the top visible app. Refresh is scheduled by the launcher and is not real-time.

Android can delay recent network records and does not guarantee a full history. On Android 7–9, mobile usage requires optional phone permission and covers only the default SIM reported by Android. The app does not infer per-SIM, hotspot-only, or hourly measurements from aggregate totals. Scoped storage does not provide a complete device-wide view of documents, downloads, and other files.

## Screens and input

- Compact windows use bottom navigation. Wider windows use a navigation rail, two-panel Overview and Storage layouts, and readable maximum widths for long lists and charts. Panels stack when the available space or font scale calls for it.
- Android TV and Google TV have a launcher entry and a separate remote-first interface for totals, app usage, seven-day history, and accessible storage volumes. Network features depend on whether the TV exposes Usage Access. Widgets and detailed app-storage management remain part of the touch/desktop interface.
- Wear OS and Android Automotive are not dedicated targets. Fold posture, manufacturer-specific behavior, and Play device eligibility must be verified separately.

## Release smoke checks

Every branch push gets automatic build versioning. `main` keeps the APK release counter, `play` keeps the Play bundle counter, and other branches get a debug-only `versionCode` from the Branch Build workflow run number. Preview builds use no release signing secrets and do not publish a release. The preview version is set in CI, not committed back to the branch. Older branches must merge this workflow to use it.

GitHub Actions marks its release APKs as GitHub builds. These APKs show GitHub updates, source, and star actions even when opened from a browser or Files. Installs identified by Android as Google Play show the Play rating action instead. Other unmarked installs show neither set of links. A GitHub APK copied to another device remains a GitHub build; Android cannot prove its original download URL.

After the signed APK is published by the Release workflow, check Usage Access grant and revocation, network period changes, a History chart tap, per-app details and the Android settings shortcut, dark mode and large text, accessible SD storage, and widget resize/refresh. Try an Android 7 device for the storage API fallback and an Android 8+ device for per-app storage. The workflow bumps the installed version code; no signing changes are needed.

For the adaptive update, also check compact portrait and landscape, split screen, a tablet, a folding emulator, and a resizable desktop window. Use keyboard focus to change the chart day. On a TV emulator or device, start the app from the TV launcher and verify D-pad traversal, scrolling and back without touch, then grant or deny Usage Access if settings are available.

## Play Console bundles

- `main` continues to publish signed APKs. Push to `play` to build a signed `.aab` with the same repository signing secrets and package name. The bundle is attached directly to its GitHub Release, not marked as the latest APK release, and must be uploaded to Play Console manually.
- Before the first `play` push, set the repository Actions variable `PLAY_FIRST_VERSION_CODE` to the first code Play Console will accept: `1` only if no bundle or APK has ever been uploaded for this package, otherwise the highest code already used plus one. Keep this base fixed for the tag sequence.
- App versions progress from `1.0.1` through `1.0.10`, then `2.0.1` and so on. GitHub tags use `play-v1.0.1`, `play-v1.0.2`, etc. Each tag increments `versionCode` by one, including at the major-version rollover. Keep the Play tags intact; they drive this sequence.
