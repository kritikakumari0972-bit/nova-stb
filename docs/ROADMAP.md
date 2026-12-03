# Roadmap

## Phase 1 — phone-first core (current)
- [x] Native Android project and build workflow.
- [x] TCP ADB client connection.
- [x] Wireless Debugging TLS pairing/client path.
- [x] Single APK installation.
- [x] Shared-storage browse/upload/download.
- [x] Third-party app list, launch and uninstall.
- [x] Device properties.
- [x] Remote path safety tests.
- [ ] Physical test on Motorola G35 5G.
- [ ] Physical connection test on Jio JMSB200A.
- [x] Explain ADB-unavailable state and prevent guessed-port troubleshooting.
- [ ] Successful end-to-end APK install and file round-trip.

## Phase 2 — transfer and installer quality
- [x] Streaming single-file transfer progress and cancellation.
- [x] Folder upload/download with a bounded sequential queue (250 entries, 8 levels).
- [ ] Resume/retry for interrupted transfers.
- [ ] Split APK (.apks) installer with bundle validation.
- [ ] XAPK support including optional OBB payload handling.
- [ ] APK metadata: package name, version, min SDK and ABI.
- [ ] Transfer history and integrity checks.

## Phase 3 — device experience
- [ ] Remember multiple STB profiles.
- [ ] Local network discovery with clear user consent and bounded scanning.
- [ ] Storage usage view and file sorting.
- [ ] App icons and human-readable app labels where obtainable.
- [ ] Export installed APKs where Package Manager permits it.
- [ ] Optional TV remote controls only through documented public APIs.

## Explicit non-goals
- No firmware replacement, root or bootloader unlock.
- No bypass of operator management, DRM or app licensing.
- No claim of Google certification or Play Store compatibility.

### Stock-interface controls
- [x] Inspect Home component, firmware build, security patch and wallpaper-service availability.
- [x] DNS ad filtering with saved original settings and restore.
- [x] Review possible ad/promo package candidates and disable/restore one at a time.
- [x] User-confirmed STB reboot command.
- [ ] Verify exact boot-promo package identities on physical JMSB200A firmware before offering a preset.
- [ ] Support stock Jio UI background changes only if a public OEM interface is found and physically verified.

### Appearance and Jio-specific detection
- [x] Android night-mode selection (dark/light/automatic) with saved restore value.
- [x] Surface the community-reported 'com.jio.stbadservice' candidate only when installed, with explicit review.
- [ ] Physically verify that JMSB200A's Jio home screen follows Android night mode.
- [ ] Physically verify the startup promo candidate on the target firmware before considering a preset.

### Stock wallpaper experiment
- [x] Phone-to-STB image transfer with a size/type limit.
- [x] Separate non-launcher helper uses Android WallpaperManager API.
- [x] Verify helper result and clean up the temporary STB image after success.
- [x] Reset Android system wallpaper to the device default.
- [ ] Verify visually whether the stock Jio home screen displays Android system wallpaper on JMSB200A firmware.
