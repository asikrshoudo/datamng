# Data Manager

Data Manager is TheKami’s Android internet usage dashboard. It reads Android’s on-device network records and does not require an account or a connection to show usage.

## Dashboard

- **Overview:** Today, Yesterday, Last 7 Days, and This Month, with Wi-Fi, mobile, upload, download, and the top visible app when available.
- **Apps:** launcher-visible apps with real icons, network sorting, and per-app details. Packages that share a UID can share a measurement.
- **History:** interactive daily trends for the last 7 or 30 days. Missing measurements create gaps rather than zero-valued points.
- **Storage:** internal data partition and accessible mounted removable volumes. On Android 8 and newer, Usage Access enables per-app storage ranking and shared-media totals when Android supplies them. Cache is already part of app data and is not counted twice.
- **Widget:** one resizable home-screen widget. Resize vertically for network and storage metrics and, at the largest size, the top visible app. Refresh is scheduled by the launcher and is not real-time.

Android can delay recent network records and does not guarantee a full history. On Android 7–9, mobile usage requires optional phone permission and covers only the default SIM reported by Android. The app does not infer per-SIM, hotspot-only, or hourly measurements from aggregate totals. Scoped storage does not provide a complete device-wide view of documents, downloads, and other files.

## Release smoke checks

After the signed APK is published by the Release workflow, check Usage Access grant and revocation, network period changes, a History chart tap, per-app details and the Android settings shortcut, dark mode and large text, accessible SD storage, and widget resize/refresh. Try an Android 7 device for the storage API fallback and an Android 8+ device for per-app storage. The workflow bumps the installed version code; no signing changes are needed.
