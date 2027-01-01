# Supported Formats

Playback is powered by Media3/ExoPlayer 1.5.0 plus the device's MediaCodec decoders and the bundled Jellyfin FFmpeg audio extension. Support for a specific codec depends on the device hardware/software decoder; the app exposes HW+ / HW / SW / FFMPEG preference and reports the active decoder.

## Containers
- Video: MP4/M4V, MKV (Matroska), WebM, TS, MPEG-TS, FLV (via RTMP), 3GP, MOV (device dependent).
- Audio: MP3, AAC/M4A, FLAC, Opus, Vorbis, WAV, OGG, AMR (device dependent).

## Bundled FFmpeg audio decoders
- `org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1` (LGPL FFmpeg audio build for Media3) is packaged in the APK.
- Decodes AC3, EAC3, DTS, TrueHD, FLAC, ALAC, Vorbis, Opus, MP3, AAC and PCM off the device MediaCodec path.
- `FFMPEG` decoder mode prefers extension renderers; `HW+` keeps hardware first and uses FFmpeg as fallback; `HW`/`SW` keep MediaCodec-only selection.

## Network protocols
- HTTP/HTTPS progressive media.
- WebDAV over HTTP/HTTPS (`PROPFIND` browsing on OkHttp, HTTP Basic auth, credentials encrypted with Android Keystore).
- SMBv2/SMBv3 shares (`smb://host/share/path`, pure-Java smbj 0.14.0 client + custom seekable Media3 `SmbDataSource`).
- HLS (`.m3u8`, `application/x-mpegURL`).
- MPEG-DASH (`.mpd`, `application/dash+xml`).
- RTSP (`rtsp://`) and RTMP (`rtmp://`) — live streams typically have limited seeking.
- DLNA/UPnP (local network discovery, ContentDirectory browse, AVTransport playback).

## Subtitles
- SRT, WebVTT (VTT), ASS/SSA (parsed to cues; full ASS styling not yet rendered).
- Encoding detection: UTF-8 (with/without BOM), UTF-16 LE/BE, fallback to Windows-1256 for legacy Arabic files.
- Embedded text tracks from the container (via ExoPlayer) and external files/pasted text; subtitle delay ±60 s.

## Not supported yet
- DVD/Blu-ray menus, DRM-protected content, NFS/FTPS/SFTP shares, video-codec FFmpeg (only the audio extension is bundled).
- Phase 3/4 features already shipped: timeline previews, dual subtitles, transcript export, LRC lyrics, 10-band DSP equalizer, skip silence, A-B loop, sleep timer, FFmpeg audio decoder, pinch zoom/pan, frame capture, audio delay, auto frame rate matching, preamp/soft limiter, bass boost/virtualizer, pitch control, queue editing, WebDAV/SMB streaming.
