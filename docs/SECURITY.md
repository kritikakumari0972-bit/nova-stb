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
- Nova Home is installed as a normal user app; it does not request device-owner, root or system privileges.
- The user must approve any default Home app change in the TV's own settings. NovaSTB does not silently override the OEM launcher.
- Selected wallpaper photos remain in Nova Home's local app storage/preferences on the TV and are not uploaded by the launcher.
- Plain TCP ADB has a separate acknowledgement warning.
- No network port is opened by NovaSTB; the app connects outbound to the address and port entered by the user.

## Network warning

Legacy ADB over TCP is not encrypted. Only use it on a trusted private network. Do not port-forward ADB through a router or expose it to the public internet. Prefer TLS wireless debugging if the STB firmware supports it.

## Out of scope

No root escalation, bootloader unlocking, firmware flashing, operator-management service changes, credential collection or ADB activation exploit is included.
