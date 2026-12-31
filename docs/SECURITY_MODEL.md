# Security Model

## Principles
- Local-only by default: no accounts, no ads, no telemetry/tracking, no silent uploads.
- Network access is limited to: user-requested streams (HTTP/HTTPS/HLS/DASH/RTSP/RTMP), DLNA casting on the local network, and GitHub Releases update checks/downloads.
- No secrets or signing keys are committed. Release signing secrets live only in GitHub Actions secrets; `tahadeab/noor-player-signing` stays private.

## Private vault (v1.5.0)
### What it protects
- Media moved into the vault is stored encrypted in app-private storage (`filesDir/vault/<id>.nvault`), unreadable by other apps and absent from MediaStore/gallery while deleted from the original location after user confirmation.
- `VaultContentProvider` (`${applicationId}.vault`) is not exported and read-only; it streams decrypted chunks directly to the in-app player, so no plaintext temporary file is written.
- PIN is never stored in plaintext: 16-byte random salt + PBKDF2-HMAC-SHA256 (120,000 iterations, 256-bit output). Legacy plaintext `app_settings.vaultPin` is migrated to a salted hash at startup and the column cleared. No default PIN is created.
- Five wrong attempts triggers a 30 s lockout with exponential backoff (up to ~8 minutes).
- Vault screen sets `FLAG_SECURE` (blocks screenshots and recent-apps preview) and locks on `ON_STOP`.

### Encryption format
`NVLT1` header + chunk size (4 bytes) followed by records: record length (4 bytes) + 12-byte IV + AES-256-GCM ciphertext+tag. Each 64 KiB plaintext chunk gets a fresh random IV from the Keystore cipher. Master key: AES-256 in Android Keystore alias `noor_vault_master_key_v1`, non-exportable.

### Integrity
Import writes to `<id>.tmp`, computes SHA-256 and size, decrypts the whole file and compares size + SHA-256 (`VaultStore.verify`) before committing the `vault_entries` row. On failure the encrypted file is deleted and no metadata is saved. Any tampered chunk fails GCM authentication during playback/export.

### Known limitations / roadmap
- The Keystore key is currently not PIN-bound (no `setUserAuthenticationRequired`, no per-vault key derivation from the PIN). The PIN gates the UI; someone with root access to the unlocked device could call the Keystore key. M5 hardens this (PIN-derived key wrapping / biometric-bound key) and adds encrypted backups/export.
- Biometric unlock is planned (M5); `androidx.biometric` dependency is present but not wired.
- Legacy hidden items (`isHiddenInVault=1` in `media_items`) from v1.4.0 remain plaintext files until the user explicitly encrypts them into the vault or unhides them; the vault screen presents them separately with a clear warning.

## Deletion safety
- Android 11+: `MediaStore.createDeleteRequest` requires system confirmation; the Room row is deleted only after `RESULT_OK` (vault `originalDeleted` marked only then). Cancel/failure keeps both file and record.
- Android 10 and below: direct resolver delete with success check before DB update.

## Update security
- Checks `https://api.github.com/repos/tahadeab/noor-player/releases/latest` (public, non-draft, non-prerelease).
- Requires the release `.sha256` asset; missing/invalid checksum aborts.
- Before install: package name must equal current package, versionCode and versionName must be newer, APK must not be debuggable, signing certificate SHA-256 set must match the installed app.
- Release workflow: refuses to build/publish without signing secrets; verifies APK signature with `apksigner` and package name with `aapt2`.

## Network configuration
- Manifest currently allows cleartext traffic (`usesCleartextTraffic="true"`) because HTTP streams are a supported user feature. M5 will scope cleartext via `network_security_config` (DOMAIN config for user streams is not dynamic; evaluate per-request policy) and document it.

## Reporting
See `SECURITY.md` for vulnerability reporting.

## v1.9.0 additions
- Network: `network_security_config.xml` denies cleartext by default; exceptions only for loopback/emulator and `*.local` (local NAS/router names). RTSP/RTMP are not governed by NetworkSecurityPolicy.
- Android backup: database, SharedPreferences and app files excluded from cloud backup and device transfer (Keystore keys never leave the device, so encrypted vault entries could not be restored elsewhere anyway).
- User-initiated backup (`Settings > Backup & restore`) exports only non-secret preferences/streams/playlists/favorite IDs; vault PIN salt/hash, vault entries and keys are never written. Import overwrites only non-secret preference fields and merges streams/playlists/favorites without deleting anything.
- Biometric vault unlock (optional, default off) uses `BiometricPrompt` with `BIOMETRIC_WEAK`; it is a UI convenience gate — vault files remain encrypted with Keystore keys, and the PIN still unlocks when biometrics are unavailable.
