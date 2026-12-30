# Supported Formats

Playback is powered by Media3/ExoPlayer 1.4.1 plus the device's MediaCodec decoders. Support for a specific codec depends on the device hardware/software decoder; the app exposes HW / HW+ / SW preference and reports the active decoder.

## Containers
- Video: MP4/M4V, MKV (Matroska), WebM, TS, MPEG-TS, FLV (via RTMP), 3GP, MOV (device dependent).
- Audio: MP3, AAC/M4A, FLAC, Opus, Vorbis, WAV, OGG, AMR (device dependent).

## Network protocols
- HTTP/HTTPS progressive media.
- HLS (`.m3u8`, `application/x-mpegURL`).
- MPEG-DASH (`.mpd`, `application/dash+xml`).
- RTSP (`rtsp://`) and RTMP (`rtmp://`) — live streams typically have limited seeking.
- DLNA/UPnP (local network discovery, ContentDirectory browse, AVTransport playback).

## Subtitles
- SRT, WebVTT (VTT), ASS/SSA (parsed to cues; full ASS styling not yet rendered).
- Encoding detection: UTF-8 (with/without BOM), UTF-16 LE/BE, fallback to Windows-1256 for legacy Arabic files.
- Embedded text tracks from the container (via ExoPlayer) and external files/pasted text; subtitle delay ±60 s.

## Not supported yet
- Timeline thumbnail previews (M3), dual subtitles and transcript export (M4), LRC lyrics (M4), DVD/Blu-ray menus, DRM-protected content.
