# NovaSTB

**Phone-first Android companion for managing Android-based set-top boxes and Android/Google TV devices over an already-authorized ADB connection.**

NovaSTB is designed to run on an Android phone (including the Motorola G35 5G) and target a broad range of Jio and Airtel Android-based boxes, plus other Android/Google TV devices. It identifies device properties and TV feature flags at connection time instead of assuming one model. It does not require a PC-side ADB executable or desktop companion.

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
- Build and run path-safety unit tests in GitHub Actions.

Uploads use a temporary remote name and are renamed into place only after the transfer completes. Downloads are first staged in the app cache and copied to the selected destination only after the STB read completes. Folder transfers are bounded to 250 files/folders and 8 nested levels, and use one transfer at a time on the ADB sync connection. A cancelled or failed transfer avoids committing the current partial file, but already completed files and created folders remain; a temporary remote upload can also remain if the connection drops before cleanup.

## What NovaSTB does not do

- It does not enable ADB on the STB, unlock its bootloader, root it, bypass JioOS restrictions or change firmware.
- It does not access other apps' private data or protected system partitions.
- It does not guarantee that Google Play Store, Google Play Services, DRM apps or every sideloaded APK will work on JioOS.
- It does not yet support split APK bundles (.apks, .apkm, .xapk), OBB expansion data, backups of app-private data or automatic network-wide device scanning.
- It cannot connect until the STB already exposes an ADB endpoint and the user accepts its authorization prompt on the TV.

## Broad device compatibility

NovaSTB targets Android-based Jio and Airtel set-top boxes, Android TV devices and Google TV devices. It reads manufacturer, brand, model, product, build fingerprint, Android TV feature flags and operator-related package hints after a connection, then presents version-aware capability guidance.

There is no honest way to guarantee every model or firmware: some operator boxes disable ADB, require a vendor-only pairing flow, or block system-setting changes. NovaSTB never silently enables debugging, bypasses authorization, roots the box or modifies firmware. Samsung Tizen, LG webOS and other non-Android TV platforms are outside Android ADB support; basic network discovery or TV control would require separate vendor-specific integrations.

## Build

The project uses Android Gradle Plugin 9.3.0 with built-in Kotlin support, Kotlin Compose compiler plugin 2.4.21, Gradle 9.6.0, JDK 17, Android SDK 36, Jetpack Compose (BOM 2026.06.01, API 36-compatible) and adb-kt 1.0.13 from JitPack.

A GitHub Actions workflow installs Gradle and the Android SDK, runs unit tests, assembles a debug APK, runs lint and uploads the APK as a workflow artifact.

For local Android Studio use, open this repository as an Android Gradle project and select JDK 17 or newer. This repository currently invokes a provisioned Gradle distribution in CI rather than committing a Gradle Wrapper binary.

## Network safety

Plain TCP ADB is not encrypted. Use it only on a trusted private LAN, never expose the STB's ADB port to the public internet, and disconnect when finished. Prefer TLS wireless debugging when supported by the target. ADB authorization is still required.

## License

MIT. The ADB protocol dependency is a separate third-party project under its own license; see its repository and artifact metadata.

## Control the original STB interface

The Device tab can inspect the active Home component and firmware, apply DNS-based ad filtering with a saved restore point, review likely promo-package matches, and reboot the connected box after confirmation. The app does not install a replacement launcher.

DNS filtering reduces ads that use separately resolvable ad domains. It cannot guarantee removal of server-stitched video ads or ads served from the same host as app content. Package-name matches are only candidates, not proof; review the exact package on the running firmware before disabling it. NovaSTB tracks packages it disables and offers a re-enable action.

The stock Jio home screen may draw its own background instead of using Android wallpaper. Detecting the wallpaper service does not prove the OEM screen can be changed. NovaSTB reports service availability but does not advertise a working stock-background picker until a public OEM hook is verified on the exact firmware.

### System appearance and Jio promo detection

NovaSTB can set Android's global night mode to **dark**, **light** or **automatic**, and it saves the previous mode for restoration. This only changes apps and system surfaces that honour Android's night-mode configuration; a proprietary Jio home screen may ignore it. The AOSP command 'cmd uimode night' exposes these modes (see the [Android framework command implementation](https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r30/services/core/java/com/android/server/UiModeManagerService.java)).

One community-maintained Jio STB guide lists 'com.jio.stbadservice' among startup-promo components. NovaSTB surfaces this only if it is installed, labels it as a candidate, and asks for confirmation before disabling it; this is not an official Jio package guarantee. See the [community package notes](https://github.com/krishnasen2401/jiostb/blob/main/AGENTS.md).

### Experimental stock-wallpaper bridge

The Device tab can send a JPG, PNG or WebP image from the phone to the STB and install a small, non-launcher helper. That helper calls Android's public WallpaperManager API to set the **system wallpaper**. The helper does not become the Home app and does not replace Jio's interface.

This is a best-effort change to Android's wallpaper service, not a promise that Jio's proprietary home screen displays it. If the Jio launcher paints its own background, it may ignore the Android wallpaper. The app checks the helper's result and clearly reports when Android cannot set it. Reset clears the Android system wallpaper back to the device default; it does not restore an earlier custom photo. The selected source image remains on the phone, while NovaSTB removes its temporary STB copy after a successful apply.
