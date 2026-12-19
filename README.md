<p align="center">
  <img src="docs/assets/data-manager-logo.svg" alt="Data Manager bird logo" width="112" height="112">
</p>

<h1 align="center">Data Manager</h1>

<p align="center">See where your mobile data, Wi-Fi, and storage go.<br>Free and open source for Android, by <a href="https://thekami.tech/">TheKami</a>.</p>

<p align="center">
  <a href="https://github.com/asikrshoudo/datamng/releases/latest"><img src="https://img.shields.io/github/v/release/asikrshoudo/datamng?label=Download%20APK" alt="Download the latest APK"></a>
  <a href="https://github.com/asikrshoudo/datamng/actions/workflows/release.yml"><img src="https://github.com/asikrshoudo/datamng/actions/workflows/release.yml/badge.svg?branch=main" alt="Release workflow status"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
</p>

## Install

1. Download `DataManager-v*.apk` from the **[latest GitHub Release](https://github.com/asikrshoudo/datamng/releases/latest)**. The signed universal APK supports Android 7.0 and newer. Android TV and Google TV use the same APK.
2. Open Data Manager. To see network statistics, select **Open settings** and grant **Usage Access**. Basic storage totals and free space work without it.

The `.aab` in the release is for Play Console, not direct installation.

## Features

| Area | What you can see |
| --- | --- |
| **Overview** | Wi-Fi and mobile totals, uploads and downloads, and top visible apps for Today, Yesterday, Last 7 Days, or This Month. |
| **Apps** | Usage rankings with installed app icons, sorting by network, and per-app details. On wide screens the list and details can sit side by side. |
| **History** | Interactive daily charts for 7 or 30 days on phones and tablets. Missing data appears as a gap, not zero. |
| **Storage** | Used and free space at a glance, with separate capacity bars for internal storage and each accessible SD card or removable drive. On Android 8+, Usage Access also enables app and shared-media storage details. |
| **Android TV** | Remote-friendly Overview, Apps, seven-day History, and Storage. Usage figures depend on the TV's support for Usage Access. |

## Home-screen widgets

Add a widget from your Android launcher's widget picker. The presets adapt to the space your launcher provides.

| Preset | Content |
| --- | --- |
| **2×1 · Daily total** | Today's reported data usage and refresh. |
| **4×2 · Network summary** | Today's total with separate Wi-Fi and mobile readings. |
| **4×4 · Usage and storage** | Network summary, seven-day usage chart, and storage. A removable drive is shown only when accessible. |

Once a widget is active, **Settings → Widgets** lets you customize that instance. Large widgets also have chart and storage toggles.

## Language and appearance

Data Manager follows Android's language preferences. The interface is available in **English**, **日本語** (Japanese), and **Русский** (Russian). English is the fallback when none of the preferred languages is supported.

The app follows system light and dark mode. **Wallpaper colors** uses the device palette on Android 12+; other palettes are available in Appearance. The launcher icon also supports **Themed icons** on compatible Android 13+ launchers.

## What Android can measure

Android can delay or limit usage history. Apps that share an Android UID can share a reading, and some apps aren't visible to the launcher. On Android 7–9, mobile readings require optional phone permission and cover only the default SIM. Data Manager doesn't infer per-SIM, hotspot-only, or hourly measurements. Storage figures describe the volumes Android exposes, not necessarily the full capacity printed on the device. Android Auto, Android Automotive, and Wear OS aren't dedicated targets.

## Privacy

Usage and storage readings are processed on the device. No account is required, and those features work offline. Update checks and external links may use the internet. See the [Privacy Policy](https://blog.thekami.tech/posts/data-manager-privacy-policy) and [Terms of Service](https://blog.thekami.tech/posts/data-manager-terms).

## Contribute

- **[Report a bug or suggest a feature](https://github.com/asikrshoudo/datamng/issues/new).** For bugs, include your Data Manager version, device model, Android version, steps to reproduce, and what you expected. Remove sensitive details from screenshots or logs.
- **Send a pull request against `main`.** Keep changes focused and describe which device sizes or input methods you tested. See [build and release notes](docs/development.md) for the toolchain and smoke-test checklist.
- **[Join the community on Discord](https://www.thekami.tech/discord/)** or visit the [official site](https://thekami.tech/).

## License

Data Manager is available under the [MIT License](LICENSE). The bundled Ubuntu fonts use the [Ubuntu Font License](app/src/main/assets/font-licenses/Ubuntu-UFL.txt).
