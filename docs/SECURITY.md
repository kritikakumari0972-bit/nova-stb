# Security model

NovaSTB uses ADB only after the STB has already enabled the service and authorized the app's ADB identity.

## Safeguards in this alpha

- The RSA ADB key is stored in the app's private no-backup directory.
- The app does not request broad storage permissions; Android's document picker grants access to individual files.
- The remote file browser is restricted to shared storage rooted at /sdcard.
- Remote paths are normalized and traversal outside /sdcard is rejected.
- The app does not expose an arbitrary shell/terminal screen.
- Uploads use a random temporary name before a final rename; downloads are staged in the app cache until the remote read succeeds.
- Folder traversal is limited to 250 entries and 8 nested levels; one transfer runs at a time on the ADB sync connection.
- Cancelling a folder job stops the queue, cleans the current temporary upload or incomplete downloaded file where possible, and leaves earlier completed files/folders intact.
- Transfer cancellation attempts best-effort cleanup of temporary remote uploads.
- Uninstall is limited to packages returned by Package Manager's third-party app list and requires an in-app confirmation.
- Plain TCP ADB has a separate acknowledgement warning.
- No network port is opened by NovaSTB; the app connects outbound to the address and port entered by the user.

## Network warning

Legacy ADB over TCP is not encrypted. Only use it on a trusted private network. Do not port-forward ADB through a router or expose it to the public internet. Prefer TLS wireless debugging if the STB firmware supports it.

## Out of scope

No root escalation, bootloader unlocking, firmware flashing, operator-management service changes, credential collection or ADB activation exploit is included.

## Stock system controls
- Private DNS changes save the previous mode and hostname locally on the phone and provide an explicit restore action.
- Ad/promo package matching is heuristic only. Core launcher, System UI, settings, installer and other protected-name components are excluded.
- Package disabling is one-at-a-time and user-confirmed. NovaSTB stores only packages it disabled itself and provides a re-enable action.
- Reboot always requires explicit confirmation.
- NovaSTB does not rewrite OEM launcher assets or protected system partitions to change a background.

- Android night-mode changes save the previous value on the phone and expose an explicit restore action.
- The Jio startup-ad service name is community-reported, not OEM-certified; it is only presented when installed and still requires explicit user confirmation.

- The wallpaper helper is a separate non-launcher package installed with the user's ADB authorization; it uses Android's normal wallpaper permission and requests no root access.
- Wallpaper images are limited to JPG/PNG/WebP and 24 MB, staged under the NovaSTB pictures folder, then removed after successful application. The original phone file is not modified or uploaded anywhere except to the connected STB.
- The helper rejects paths outside its dedicated Pictures/NovaSTB folder and writes a short status result for NovaSTB to verify.
- Reset clears the Android system wallpaper to the device default; it is not represented as restoring an earlier photo.
