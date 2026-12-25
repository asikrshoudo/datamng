# Development and releases

[Back to the README](../README.md)

## Toolchain and source layout

Data Manager uses Kotlin and Jetpack Compose. The release CI uses JDK 17, Gradle 8.13, and Android SDK 36. The app targets API 36 and supports API 24 and up. See the [version catalog](../gradle/libs.versions.toml) for library versions.

Android Studio contributors can open the repository as an Android project. On a machine with the toolchain installed, `gradle :app:assembleDebug` builds a debug APK without release credentials.

- [`app/src/main/java/com/thekami/datamanager/data/`](../app/src/main/java/com/thekami/datamanager/data) — Android network and storage stats, app metadata, and updates.
- [`app/src/main/java/com/thekami/datamanager/ui/`](../app/src/main/java/com/thekami/datamanager/ui) — phone, tablet, and TV interfaces.
- [`app/src/main/java/com/thekami/datamanager/widget/`](../app/src/main/java/com/thekami/datamanager/widget) — home-screen widget data and rendering.

## Release process

`main` is the only release branch. On a push to `main`, the single [Release workflow](../.github/workflows/release.yml) builds and verifies one signed universal APK and one signed AAB, then publishes both in the same GitHub Release. The assets share a signing configuration and an incremented `versionCode`; the APK is for sideloading and the AAB is for manual Play Console upload. There is no separate Play branch or release workflow.

GitHub APKs show GitHub updates and repository actions. Installs identified by Android as Google Play use Play update checks and the rating action instead. Test Play behavior with an install from a Play testing track; sideloading doesn't exercise that path. Never commit signing credentials or `local.properties`.

Before shipping user-visible changes, update [the bundled release notes](../app/src/main/res/values/release_notes.xml). Set `release_notes_version_code` to the next shared `VERSION_CODE` (the value in `version.properties` plus one) and replace the list with that release’s changes. Both channels use these offline notes but display their own version name. If the code does not match, the app does not reuse older notes.

The [branding guide](branding/README.md) has the original logo, adaptive icon layers and PNG exports for the Play listing. Store artwork is kept out of the app bundle.

## Smoke-test checklist

| Area | What to verify |
| --- | --- |
| Usage and permissions | Grant and revoke Usage Access, switch periods, inspect per-app data and a History chart point. Test the optional mobile permission and storage fallback on Android 7–9. |
| Storage and widgets | Check that the internal meter, App storage, Shared media, and one mounted SD card fit in a typical portrait window without scrolling. Each card must still open its details. Try large text, landscape, split screen, and multiple removable volumes; when the cards no longer fit, they should remain reachable by scrolling. Open the Android app-settings shortcut, add all three widget presets, and verify refresh and large-widget preferences. |
| Settings and motion | Open Settings with Extra animations off, then enable it, restart and check that the circle starts at the gear and covers the navigation bar. Try Back during the reveal. Confirm horizontal tab transitions, the Overview and Android icons, and the Discord, policy, terms and website links. |
| Branding | Change the app color theme and confirm the Settings mark updates. On Android 13+ with a compatible launcher, toggle Themed icons and change the wallpaper palette; confirm both full-color and tinted launcher versions render without clipping. |
| Update notices | Fresh install: no automatic What’s new. Upgrade in place: dismiss What’s new, restart and confirm it stays dismissed; reopen it from Settings and check the version and notes offline. With a newer release available, dismiss the update popup, restart and confirm it does not repeat, while manual update access stays available. Repeat from a Play test track. |
| Bug regressions | Start the GitHub build offline and wait for the check to fail; after 30 seconds, reconnect and bring the app to the foreground without restarting it. Confirm the update status refreshes. On Android 7–9 without a working telephony service, grant the optional phone permission if offered and confirm Wi-Fi usage still loads. On TV, reopen app details after a permission change or while measurements reload, and verify the focused Back action works with the remote. |
| Phone and tablet | Test portrait, landscape, dark mode, large text, and split screen. On a wide tablet, select an app and check the side-by-side details. Narrow the window and confirm the details still work. On a phone, Back from app details should restore the list position. |
| TV and remote | Launch from the TV launcher. Navigate using D-pad only; focus should move without changing the selected page or period until Select is pressed. Verify app icons, app details and Back, and test granting or revoking Usage Access in the system panel. Storage should remain available independently. |
| Data availability | Confirm a Wi-Fi-only TV ranks Apps by Wi-Fi usage. Check that unavailable days don't appear as zero-valued readings and that home-screen widgets remain readable in light and dark mode. |

Widget CI tests cover size policy and gaps in measured history. They do not render a launcher. Before rollout, add all three presets in a pre-Android 12 and an Android 12+ launcher, rotate and resize, and check large text, night mode and wallpaper colors. Add two large instances; customize one and verify that the other remains unchanged, including after reboot. Test refresh and Overview/History/Storage taps, missing usage permission and SD insertion/removal. Delete all instances and confirm Widget Settings disappears. Verify tablet/ChromeOS split windows and TV D-pad focus separately on those platforms.

For localization and startup, cold-launch on Android 7–11 and Android 12+ and confirm the branded splash exits without delaying navigation. Switch the device language to Japanese, Russian, and an unsupported language (with no supported secondary preference). Check the app, launcher widgets, and What’s new for locale selection and clipped labels. With an SD card or USB drive attached, verify its capacity bar appears below internal storage and opens that drive’s details.

For Storage, compare the App storage card with the sum of measured rows, including zero and excluding unavailable values. Check Photos/Images, Videos and Audio with and without Usage Access. Select a small local folder containing a document, a media file and a ZIP; only the document and ZIP should count in the folder section. Check nested folders, cancellation, revoked access, and Remove folder access. On phone and tablet, check each Apps sort for no unavailable rows and a usable empty state. On TV, use the D-pad in a short viewport or with large text and reach every rail item; the TV Storage screen continues to present volume stats.

## Play-managed translations

Maintain English source strings and plurals in [`res/values/strings.xml`](../app/src/main/res/values/strings.xml), with positional placeholders for variable content. What’s new references regular string resources so its entries are available to string translation tools. The existing Japanese and Russian resources stay in the project; don’t add local translations for the languages managed by Play Console. Unavailable translations fall back to the default resources. Data Manager does not translate text at runtime.

Android 13+ App Languages uses [`locales_config.xml`](../app/src/main/res/xml/locales_config.xml) for the independently bundled languages (English, Japanese and Russian). Earlier Android versions use the device language. Don’t list Play-managed locales in the source manifest until their availability and App Languages behavior have been verified on a Play-installed build. In a Play test track, verify delivery of selected translations, plurals, right-to-left layouts, per-app language settings and offline use after installation. The debug bundle cannot verify Play delivery.

End a commit message with `[validate-only]` when pushing to `main` for localization validation without a release. CI runs targeted lint, widget tests, and a debug bundle packaging check. It does not use production signing, bump a version, upload an artifact, or publish a release.
