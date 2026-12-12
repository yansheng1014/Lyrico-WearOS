# Changelog

## v1.1.0

### New Features
- **Cover Art Preview & Full-Screen Comparison**: Track detail screen now displays local/candidate album artwork previews; tap to open a native Wear M3 `Dialog` to zoom and toggle between the candidate cover and existing local cover.
- **Audio Specifications Card**: Added detailed technical specs on the track detail screen, showing format, bitrate (with VBR indicator), bit depth, sample rate, channel count, duration, file size, and lyric status.
- **Filter Short Tracks (< 1 min)**: Added an "Exclude tracks under 1 minute" toggle in Settings (enabled by default) to filter out `< 60s` ringtones/alerts in real time for both library browsing and batch enrichment.
- **First-Launch Disclaimer & Privacy Notice**: Added a native Wear M3 `DisclaimerScreen` shown on first launch (persisted once accepted, and accessible anytime from the About screen).

### Performance & UX Improvements
- **On-Demand Scanning & Searching**: Disabled automatic disk scanning on app launch and automatic online lyric searching upon opening a track; cached library opens instantly and scanning/searching are triggered on demand.
- **Faster Library Scanning & Lower Memory Footprint**: Upgraded `LibraryScanner` to 3-way coroutine concurrency with an incremental JSON index cache (`LibraryIndexCache`), zero-copy artwork detection during scans, downsampled bitmap decoding (`CoverPreviewDecoder`), OkHttp connection pooling, and a 4MB LRU cover byte cache to avoid redundant downloads.
- **Native Wear Compose M3 Feedback Animations**: Adopted `CircularProgressIndicator`, `SegmentedCircularProgressIndicator`, `SuccessConfirmationDialog`, and `FailureConfirmationDialog` across scanning, searching, writing, and batch enrichment flows.

### Fixes & Engineering
- **Fixed About Screen External Links**: Integrated `androidx.wear:wear-remote-interactions` (`RemoteActivityHelper`) with native `OpenOnPhoneDialog` to open repository/credit links on the paired phone, with automatic fallback to local browser or clipboard copy.
- **Persistent Release Signing**: Configured fixed PKCS12 release signing via GitHub Actions Secrets so all future cloud builds support seamless in-place updates (`adb install -r`).
- **85% Release APK Size Reduction**: Enabled R8 code minification (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), locale filtering (`zh`/`zh-rCN`/`en`), and `META-INF` cleanup, shrinking the Release APK from **14.8 MB** down to **2.19 MB** with zero feature loss.

## v1.0.1

- Updated Wear OS launcher icon to the new **Luminous Glass Beat** multi-density & adaptive icon (`mipmap-mdpi`..`xxxhdpi` + `mipmap-anydpi-v26`).
- Added native Wear Compose Material 3 **About** screen in Settings displaying author (`yansheng`), version, and project info.
- Standardized repository documentation (`README.md`, `LICENSE`, `CHANGELOG.md`) and sanitized configuration.

## v1.0.0

- Initial native Wear OS release built with **Wear Compose Material 3 (`1.7.2`)**.
- 5-source lyric & metadata aggregator: NetEase (YRC word-by-word + bilingual), Kugou (KRC word-by-word + bilingual), QQ Music, Kuwo (shifted bilingual timestamp re-anchoring), and LRCLIB (isolated fallback).
- Local audio library scanner (`MP3` / `FLAC` / `M4A` / `OGG` / `OPUS`) with filename-style `"Artist - Title"` parsing and unknown-artist normalization.
- Full tag & lyric persistence: writes/overwrites song title, artist, album, year, compressed cover art (<= 500px JPEG), embedded lyrics, and UTF-8 sidecar `.lrc`, followed by automatic `MediaScannerConnection` refresh.
- Added native Wear Material 3 **About** screen in Settings.
- GitHub Actions CI workflow for automated unit testing and APK builds.
