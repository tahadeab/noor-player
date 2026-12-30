# Privacy Policy

Noor Player is offline-first and privacy-first.

- **No accounts, no ads, no analytics, no tracking SDKs.**
- **Media stays on your device.** The library is read from Android MediaStore; files, favourites, playlists, positions and vault contents are stored only on the device.
- **Network use is limited to what you request:**
  - opening a stream URL you enter or save (HTTP/HTTPS/HLS/DASH/RTSP/RTMP);
  - DLNA/UPnP discovery and casting on your local network;
  - automatic update checks against the public GitHub Releases API for `tahadeab/noor-player`, and downloading a release APK + `.sha256` when you choose to update. No personal data is sent; like any HTTPS request, GitHub receives your IP address.
- **Private vault:** encrypted on device with Android Keystore; PIN stored only as a salted PBKDF2 hash. Nothing is uploaded.
- **Deletion:** files are deleted only after your confirmation (system dialog on Android 11+).
- **Backups/export:** only created when you explicitly choose to export a vault item.

Contact the repository owner via GitHub for privacy questions.
