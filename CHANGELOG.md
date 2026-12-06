# Changelog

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
