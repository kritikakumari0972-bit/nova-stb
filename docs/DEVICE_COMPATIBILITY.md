# Device compatibility

## Target range

NovaSTB is a phone-first ADB companion for Android-based operator boxes and Android/Google TV devices. The target range includes:

- Jio Android-based set-top boxes, including JMSB200A where its firmware exposes an authorized ADB endpoint.
- Airtel Xstream Android TV boxes.
- Other Android TV and Google TV televisions or streaming boxes that expose user-authorized ADB.
- Android-based operator boxes from other manufacturers when they expose compatible ADB shell and file-transfer services.

The app does not identify compatibility from a hard-coded model whitelist. After connecting, it reads manufacturer, brand, model, device/product names, build fingerprint, Android version, Android TV feature flags and installed Jio/Airtel package hints. Feature availability is evaluated separately from the detected brand.

## Platform boundaries

| Device platform | NovaSTB support |
| --- | --- |
| Android TV / Google TV set-top box with authorized ADB | Target platform; feature support is probed per device |
| Jio or Airtel Android-based box with authorized ADB | Target platform; operator-specific controls are best-effort |
| Android smart TV with authorized ADB | Target platform; TV firmware may restrict features |
| Samsung Tizen / LG webOS / other non-Android TV OS | Not compatible with Android ADB; needs a separate vendor integration |
| Any box with ADB disabled or blocked | Cannot connect until the owner enables a supported, authorized debugging option |

## Connection prerequisites

NovaSTB is an ADB client. It does not turn on ADB or establish a first-time trust relationship unless the STB presents a supported ADB pairing or authorization flow.

For TCP mode:
1. The target must already have an ADB daemon listening on its local network address and port.
2. The phone and target must be able to reach each other on the same trusted network.
3. The user must accept the ADB RSA authorization prompt on the TV if the device asks for it.
4. Plain TCP ADB traffic is not encrypted.

For TLS wireless debugging:
1. The target must expose Android's wireless-debugging pairing service.
2. Enter the pairing port and six-digit code shown by the target.
3. After pairing, enter the separate connection port displayed by the target.
4. Android TV's documented wireless-debugging flow is available on supported Android TV versions; operator firmware may omit or hide it.

Some vendor firmware exposes only legacy ADB TCP, while other devices disable ADB entirely. NovaSTB supports only endpoints that the owner has enabled and authorized.

## Capability detection

The Device screen reports:
- Operator/brand match based on build properties and installed package hints; this is an identification hint, not an OEM certification.
- Android TV status based on TV/Leanback feature flags and build characteristics.
- Android-version gates for Private DNS, appearance mode, wallpaper service and wireless-debugging pairing.
- Device-specific data such as firmware fingerprint and security patch when the connected firmware exposes it.

An Android API level is only a prerequisite. A vendor may remove a service, restrict shell permissions or replace the home screen, so a feature is not considered verified until the device reports success and the visual/system result is checked.

## Feature expectations and limitations

- **ADB connection, file transfer, app listing and install/uninstall:** depend on an authorized ADB shell and the permissions granted to the shell user. Some firmware restricts package manager or shared-storage access.
- **Private DNS ad filtering:** requires Android 9 / API 28 or newer and permission to change the Private DNS settings. It blocks many network ad domains, not every in-app or server-delivered ad.
- **System appearance mode:** requires compatible Android system commands and vendor permission. Apps and home screens may ignore night mode.
- **Wallpaper:** requires the standard Android wallpaper service and permission to use it. An operator launcher may draw its own background and ignore the system wallpaper. The helper is experimental and must be tested on each firmware.
- **Reboot:** requires the connected ADB shell to be allowed to issue the reboot command.
- **Operator promo detection:** package-name matches are candidates only. NovaSTB does not assume that Jio/Airtel package names are the same across device models or firmware. Changes require explicit confirmation and are reversible where the shell permits.

## Known published examples

- Airtel's official Xstream Box product page describes an Android TV OS box based on Android 9. This does not certify every later hardware revision or software update.
- Jio publishes a Jio Set Top Box product description, but operator-specific firmware and ADB availability still need to be checked on the exact box in use.
- The user's reported Jio JMSB200A profile is JioOS 2.0, build `JioSTB-JMSB200A-25.1.9`, security patch `2024-02-05`, kernel `5.4.125`. The user reports that ADB is missing or greyed out. This is a reported profile, not an independently verified firmware capability record. NovaSTB must not guess a port or imply that a connection can be made while the firmware exposes no authorized ADB endpoint.
- When ADB is unavailable, the app explains the boundary and directs the owner to the operator for a supported debugging option. No remote-management feature is available until an authorized endpoint exists.

## Validation matrix

A device should move from "ADB-connected" to "tested" only after a physical test records its exact model, firmware fingerprint and results for:
- Connect/reconnect and reboot recovery.
- Small file upload/download with matching hashes.
- Folder traversal and transfer.
- APK install, app launch and uninstall boundaries.
- Private DNS read/change/restore.
- Night-mode read/change/restore.
- Wallpaper bridge apply/reset and a visual check of the original home screen.
- App/package list and any vendor-specific restrictions.

A GitHub Actions build or a successful shell command is not a substitute for physical testing on that model.
