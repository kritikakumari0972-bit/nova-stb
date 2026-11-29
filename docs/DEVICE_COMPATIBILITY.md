# Device compatibility

## Target devices

| Device | Intended role | Status |
| --- | --- | --- |
| Motorola G35 5G | Host phone running NovaSTB | Android app target; not yet tested on physical hardware |
| Jio JMSB200A | Remote Android STB | Community reports describe network-ADB support; not tested by this project |

## Connection prerequisites

NovaSTB is an ADB client. It does not turn on ADB or establish a first-time trust relationship unless the STB presents a supported ADB pairing or authorization flow.

For TCP mode:
1. The STB must already have an ADB daemon listening on the entered LAN address and port.
2. The phone and STB must be able to reach each other on the same trusted network.
3. The user must accept the ADB RSA authorization prompt on the TV if the device asks for it.
4. Plain TCP ADB traffic is not encrypted.

For TLS wireless debugging:
1. The target must expose Android's wireless-debugging pairing service.
2. Enter the pairing port and six-digit code shown by the target.
3. After pairing, enter the separate connection port displayed by the target.

Some vendor STB firmware exposes only legacy ADB TCP, not Android's TLS wireless-pairing UI. In that case the TLS flow will not work.

## Nova Home launcher compatibility

Nova Home is a separate Android application that declares the standard HOME, DEFAULT and Leanback launcher categories. It can be installed only when the target already permits user-app installation over an authorized ADB session. Android TV-style devices that support third-party Home apps may allow the user to select Nova Home in Home app settings. Vendor firmware can hide this selector, prohibit alternate launchers, or continue to force its own shell; in that case Nova Home may remain installable but cannot replace the TV's default home screen through this app. It does not reskin OEM Settings, the status bar or protected system panels. D-pad navigation, app visibility and wallpaper-provider behavior still need physical testing on each target model.

## File access

The first release deliberately browses only /sdcard shared storage. ADB permissions and the target Android version determine which entries are visible. App-private directories and protected partitions are outside the feature scope.

## Validation still required

- Build and CI pass.
- Install and first-launch on a Motorola G35 5G.
- Successful user-authorized ADB connection to JMSB200A.
- Confirm APK install result and package-list refresh.
- Upload and download a small file, then compare hashes.
- Check folder navigation, spaces and apostrophes in file names.
- Confirm app uninstall is limited to third-party packages.
