# NovaSTB

**Phone-first Android companion for managing an Android-based set-top box over an already-authorized ADB connection.**

NovaSTB is being built for a Motorola G35 5G phone and the Jio JMSB200A set-top box. The app is designed to run on the phone itself; it does not require a PC-side ADB executable or desktop companion.

## Alpha 0.1 scope

- Connect to an ADB endpoint using TCP with the device's existing ADB authorization.
- Pair and connect using Android Wireless Debugging TLS when the target exposes that feature.
- Install one APK selected with Android's Storage Access Framework.
- Browse shared storage under /sdcard.
- Upload a phone file to the current STB folder.
- Upload a selected phone folder recursively, preserving its subfolders.
- Download an STB file to a phone-selected location.
- Download an STB folder recursively into a phone-selected folder.
- Show live byte progress for file transfers and allow the current operation to be cancelled.
- List third-party packages, launch an app, and uninstall a listed user app.
- Read basic manufacturer, model, Android release and SDK properties.
- Install the bundled Nova Home TV launcher over the authorized ADB session.
- Provide a separate Android TV HOME experience with five themes, custom photo wallpaper, ambient animations, focus effects and a grid of launchable TV apps.
- Build, test and lint both Android apps in GitHub Actions.

Uploads use a temporary remote name and are renamed into place only after the transfer completes. Downloads are first staged in the app cache and copied to the selected destination only after the STB read completes. Folder transfers are bounded to 250 files/folders and 8 nested levels, and use one transfer at a time on the ADB sync connection. A cancelled or failed transfer avoids committing the current partial file, but already completed files and created folders remain; a temporary remote upload can also remain if the connection drops before cleanup.

## Nova Home TV launcher

The repository also builds a separate `com.nova.tvhome` Android TV-style HOME app. NovaSTB bundles its debug APK as an asset and can install it on a connected, already-authorized STB. Nova Home offers Aurora, Ocean, Sunset, Forest and Lavender palettes, a locally selected photo wallpaper, an ambient motion toggle, animated D-pad focus states and a grid of installed Leanback/launcher apps. Theme and wallpaper choices are stored locally on the TV.

The first switch is not fully silent: Android or the STB vendor may require the user to approve Nova Home under Home app / default launcher settings. NovaSTB opens Android's Home settings page where supported and gives manual settings guidance otherwise. Nova Home changes the home screen only; it does not replace the Settings app, notification shade, system navigation, boot animation, OEM system theme or protected vendor UI.

## What NovaSTB does not do

- It does not enable ADB on the STB, unlock its bootloader, root it, bypass JioOS restrictions or change firmware.
- It does not access other apps' private data or protected system partitions.
- It does not guarantee that Google Play Store, Google Play Services, DRM apps or every sideloaded APK will work on JioOS.
- Nova Home is not guaranteed to become the default launcher on every branded STB. Some firmware blocks third-party HOME apps or hides the default-app setting.
- It does not yet support split APK bundles (.apks, .apkm, .xapk), OBB expansion data, backups of app-private data or automatic network-wide device scanning.
- It cannot connect until the STB already exposes an ADB endpoint and the user accepts its authorization prompt on the TV.

## Important JMSB200A note

Community-maintained Jio STB documentation lists JMSB200A as a model with reported network-ADB support, but the published initial-activation workflow is separate from an ADB client and has PC-oriented steps. NovaSTB intentionally implements the client side only. Do not assume that installing NovaSTB will activate ADB on a stock box.

## Build

The project uses Android Gradle Plugin 9.3.0 with built-in Kotlin support, Kotlin Compose compiler plugin 2.4.21, Gradle 9.6.0, JDK 17, Android SDK 36, Jetpack Compose (BOM 2026.06.01, API 36-compatible) and adb-kt 1.0.13 from JitPack.

A GitHub Actions workflow installs Gradle and the Android SDK, runs unit tests, assembles a debug APK, runs lint and uploads the APK as a workflow artifact.

For local Android Studio use, open this repository as an Android Gradle project and select JDK 17 or newer. This repository currently invokes a provisioned Gradle distribution in CI rather than committing a Gradle Wrapper binary.

## Network safety

Plain TCP ADB is not encrypted. Use it only on a trusted private LAN, never expose the STB's ADB port to the public internet, and disconnect when finished. Prefer TLS wireless debugging when supported by the target. ADB authorization is still required.

## License

MIT. The ADB protocol dependency is a separate third-party project under its own license; see its repository and artifact metadata.
