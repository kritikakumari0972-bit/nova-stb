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

## Stock-interface customization notes

Private DNS can filter many DNS-resolvable ad and tracker domains on Android-based Jio STBs, but it will not remove every in-app or server-stitched ad. Boot-promo removal depends on identifying the exact package on the running firmware; NovaSTB does not assume package names from another Jio model. Its package action is user-reviewed and reversible, and filters out obvious core components.

The standard Android wallpaper service may exist while the proprietary Jio home screen still draws its own background. Detecting the service is not proof that a custom picture can change the original Jio screen. A public OEM interface and physical verification are required before implementing that feature.

## Android appearance mode

On Android builds exposing the AOSP UiModeManager shell command, NovaSTB can request dark, light or automatic night mode. The setting affects system UI surfaces and apps that honour Android's night-mode configuration; it does not guarantee that Jio's proprietary home screen changes appearance. A community report for JMSB200A on Android 11 / build 25.1.9 identifies the Jio HOME component as a privileged launcher, so NovaSTB reads the actual HOME component on each connected device rather than assuming it is the generic Android TV launcher. See the [JMSB200A report](https://github.com/udhaykumarbala/cleanyourtv-app/issues/2028).

## Experimental system wallpaper bridge

The phone app can install a separate helper on the STB and invoke Android's WallpaperManager to set the system wallpaper from a photo uploaded by ADB. This does not replace the Home activity. A proprietary Jio launcher may ignore Android's system wallpaper and draw its own background; visual confirmation on each exact firmware is still required. The helper targets the Android 9/11 generation used by the documented JMSB200A family and needs ADB to grant its external-storage runtime permissions during installation.
