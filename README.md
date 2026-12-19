# Data Manager

Data Manager is TheKami’s Android internet usage dashboard. It reads Android’s on-device network records and does not require an account or a connection to show usage.

## Dashboard

- **Overview:** Today, Yesterday, Last 7 Days, and This Month, with Wi-Fi, mobile, upload, download, and the top visible app when available.
- **Apps:** launcher-visible apps with real icons, network sorting, and per-app details. Packages that share a UID can share a measurement.
- **History:** interactive daily trends for the last 7 or 30 days. Missing measurements create gaps rather than zero-valued points.
- **Storage:** internal data partition and accessible mounted removable volumes. On Android 8 and newer, Usage Access enables per-app storage ranking and shared-media totals when Android supplies them. Cache is already part of app data and is not counted twice.
- **Widgets:** choose the fixed-size Daily total (2×1), Network summary (4×2), or Usage and storage (4×4) in the widget picker. The 4×4 sections are configurable under Settings → Widgets. If the launcher keeps the old 2×2 footprint, replace it with Daily total. Every size has manual refresh; Android schedules background refreshes, which are not real-time.

Android can delay recent network records and does not guarantee a full history. On Android 7–9, mobile usage requires optional phone permission and covers only the default SIM reported by Android. The app does not infer per-SIM, hotspot-only, or hourly measurements from aggregate totals. Scoped storage does not provide a complete device-wide view of documents, downloads, and other files.

## Screens and input

- Appearance settings control the font and palette. Ubuntu is the default when no preference is saved. Phones use a solid bottom bar; wider windows use the navigation rail. The font license files are bundled alongside the app.
- Storage opens with a compact overview; choose an internal or mounted removable volume, app storage, or shared media for details. History's daily breakdown also opens as a separate view.
- Play Store installs check for updates automatically using Google Play. Verify results from a build actually installed through a Play track; a sideload does not exercise the Play update path.

- Compact windows use bottom navigation. Wider windows use a navigation rail, two-panel Overview and Storage layouts, and readable maximum widths for long lists and charts. Panels stack when the available space or font scale calls for it.
- Android TV and Google TV have a launcher entry and a separate remote-first interface for totals, app usage, seven-day history, and accessible storage volumes. Network features depend on whether the TV exposes Usage Access. Widgets and detailed app-storage management remain part of the touch/desktop interface.
- Wear OS and Android Automotive are not dedicated targets. Fold posture, manufacturer-specific behavior, and Play device eligibility must be verified separately.

## Play Console bundles

- `main` publishes signed APKs. Merge verified changes into `play` to build a signed `.aab` with the same repository signing secrets and package name. The bundle is attached directly to its GitHub Release, is not marked as the latest APK release, and must be uploaded to Play Console manually.
- Keep the repository Actions variable `PLAY_FIRST_VERSION_CODE` fixed for the Play tag sequence. Its initial value must exceed every version code already used in Play Console for this package.
- App versions progress from `1.0.1` through `1.0.10`, then `2.0.1` and so on. GitHub tags use `play-v1.0.1`, `play-v1.0.2`, etc. Each tag increments `versionCode` by one, including at the major-version rollover. Keep the Play tags intact; they drive this sequence.
- If a direct `main` → `play` PR conflicts, create a sync branch from `origin/play`, merge `origin/main` into it, and resolve the conflicts there. Open a PR from that branch into `play` rather than merging Play-only changes into `main`.

## Release smoke checks

Every branch push gets automatic build versioning. `main` keeps the APK release counter, `play` keeps the Play bundle counter, and other branches get a debug-only `versionCode` from the Branch Build workflow run number. Preview builds use no release signing secrets and do not publish a release. The preview version is set in CI, not committed back to the branch. Older branches must merge this workflow to use it.

GitHub Actions marks its release APKs as GitHub builds. These APKs show GitHub updates, source, and star actions even when opened from a browser or Files. Installs identified by Android as Google Play show the Play rating action instead. Other unmarked installs show neither set of links. A GitHub APK copied to another device remains a GitHub build; Android cannot prove its original download URL.

After the signed APK is published by the Release workflow, check Usage Access grant and revocation, network period changes, a History chart tap, per-app details and the Android settings shortcut, dark mode and large text, accessible SD storage, and widget resize/refresh. Try an Android 7 device for the storage API fallback and an Android 8+ device for per-app storage. The workflow bumps the installed version code; no signing changes are needed.

For the adaptive update, also check compact portrait and landscape, split screen, a tablet, a folding emulator, and a resizable desktop window. Use keyboard focus to change the chart day. On a TV emulator or device, start the app from the TV launcher and verify D-pad traversal, scrolling and back without touch, then grant or deny Usage Access if settings are available.

For widgets, add all three presets in light and dark mode and check that the launcher doesn't offer resize handles. Tap refresh repeatedly, revoke Usage Access, and test the Large Widget settings with and without an accessible SD card. Check that switches affect existing large widgets immediately and do not change small or medium ones.

### TV and large-screen behavior audit

| Behavior | What to verify on device |
| --- | --- |
| TV app icons and details | Open Apps, check installed icons (including TV-only launchers), select an app, then back out. Confirm the Apps list stays at its previous scroll position and the rail regains focus. |
| TV focus vs. selection | Move the D-pad without pressing Select. The focus outline should move, while the active page/period remains highlighted. Confirm the first and last items are reachable without being cropped. |
| TV permissions | Grant or revoke Usage Access from the TV settings panel, then close it. The usage screen should refresh even on TVs where the panel only takes window focus. Storage should remain available independently. |
| TV measurements | Compare a Wi-Fi-only TV's Apps ordering with its displayed Wi-Fi totals. Check Storage free space and used percentage, and check that unavailable days aren't drawn as bars in History. |
| Tablet and phone | On a wide tablet, select an app and verify list and details are side by side. Narrow the window: the detail should occupy its own screen. On phone, open an app near the bottom of a long list and verify Back restores the list position. |
