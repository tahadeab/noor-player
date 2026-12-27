# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [v1.1.0] - 2026-12-27

### Added
- Automatic in-app update checker against GitHub Releases (once every 12 hours and on demand from Settings → Updates).
- In-app APK download with progress, SHA-256 checksum verification, install-permission flow and system installer launch.
- Release workflow now stamps `versionName` from the release tag and a monotonic `versionCode`, then publishes the signed APK and checksum.
- Unit tests for semantic version comparison (`VersionUtilsTest`).

## [v1.0.0] - 2026-12-24

### Added
- GitHub Actions CI workflow and grouped Dependabot configuration.
- Security policy, issue/PR templates, and README status badges.
- Offline-first Android media player built with Kotlin, Jetpack Compose, Media3 and Room, supporting local/network playback, subtitles, gestures, vault and equalizer.

### Security
- Enabled secret scanning, push protection, and private vulnerability reporting.
- Protected the default branch against deletion and force pushes.
