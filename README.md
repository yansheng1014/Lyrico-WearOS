<p align="center">
  <img src="docs/app-icon.png" width="108" height="108" alt="Lyrico Wear OS Icon" />
</p>

# Lyrico for Wear OS

[![Build Wear OS APK](https://github.com/yansheng1014/Lyrico-WearOS/actions/workflows/build.yml/badge.svg)](https://github.com/yansheng1014/Lyrico-WearOS/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

一款专为 **Wear OS 圆形智能手表** 打造的本地音乐标签、封面与逐字歌词补齐工具，基于 **Kotlin + Jetpack Compose for Wear OS Material 3** 原生构建。

灵感源自 [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico)，针对手表离线听歌场景做了深度适配——直接将补齐后的标签、封面、内嵌歌词与同名 `.lrc` 写入本地存储，让本地播放器在断网重进后也能永久离线显示逐字与双语歌词。

---

## 核心特性

- **原生 Wear OS Material 3 体验**
  - 基于 `androidx.wear.compose:compose-material3:1.7.2`，采用 `AppScaffold` + `ScreenScaffold` + 分段 `ScrollIndicator` + `FilledTonalButton` + `SwitchButton` + 底部弧形 `EdgeButton`。
  - 纯黑 OLED 配色、支持表冠旋转滚动与原生右滑返回，内置「关于」页展示作者与项目信息。
- **5 源聚合与逐字/双语引擎**
  - **网易云音乐**：支持 YRC 转 Enhanced LRC 逐字歌词、双语/音译时间戳对齐、过滤富文本元信息行、512px 专辑封面。
  - **酷狗音乐**：内置 KRC 解密解压（`krc1` + XOR + Inflater）转 Enhanced LRC 逐字与 `[language]` 双语对齐，广泛覆盖华语曲库；失败自动降级 LRC。
  - **QQ 音乐**：支持同步歌词、双语翻译与 500px 专辑封面。
  - **酷我音乐**：支持歌词检索，并内置外语双语时间戳偏移自动修正（兼容英文、日文含汉字、韩文）。
  - **LRCLIB**：作为第二梯队独立隔离兜底，单源超时或异常绝不拖垮国内源。
  - **智能匹配与逐字优选**：自动处理「未知歌手」与 `歌手 - 歌名` 文件名格式，过滤伴奏/Live/Remix 误配；开启逐字模式时在高置信度候选中自动优选逐字源。
- **完整信息写入与强制覆盖**
  - 支持 `MP3`、`FLAC`、`M4A`、`OGG`、`OPUS` 本地音频文件。
  - 支持写入与强制覆盖：**歌名（TITLE）**、**歌手（ARTIST）**、**专辑（ALBUM）**、**年份**、**内嵌封面（自动压缩至 ≤ 500px JPEG）**、**内嵌歌词** 与 **同目录同名 `.lrc` 旁挂文件**。
  - 写入完成后自动触发 `MediaScannerConnection` 通知系统媒体库刷新。
  - 支持**单曲候选挑选补齐**与**一键批量补齐**（实时进度、随时中止）。

---

## 界面预览

![Lyrico Wear OS UX Preview](docs/ux-preview.png)

> 可在浏览器中打开 [docs/ux-preview.html](docs/ux-preview.html) 体验交互式单表模拟。

---

## 安装与权限授予

1. 前往 [GitHub Actions](https://github.com/yansheng1014/Lyrico-WearOS/actions) 下载最新一次构建产物中的 `lyrico-wearos-release-apk` 并解压得到 `app-release.apk`。
2. 通过 ADB 安装到手表：
   ```bash
   adb install -r app-release.apk
   ```
3. Wear OS 5 通常隐藏了「所有文件访问权限」系统开关，建议使用 `appops` 直接授予写入权限：
   ```bash
   adb shell appops set com.yansheng.lyrico.wear MANAGE_EXTERNAL_STORAGE allow
   ```

---

## 本地与云端构建

- **云端构建（推荐）**：推送到 `main` 分支或在 Actions 页手动触发 `Build Wear OS APK` 即可自动运行单元测试并生成 Debug / Release APK。
- **本地构建**（需 JDK 21 与 Android SDK API 37.0）：
  ```bash
  ./gradlew testDebugUnitTest assembleRelease
  ```

---

## 目录结构

```text
app/src/main/java/com/yansheng/lyrico/wear/
├── audio/        # 本地曲库扫描、JAudioTagger 标签/封面/.lrc 读写、图片压缩
├── core/         # Enhanced LRC / YRC / KRC 转换、24KB 保护、智能匹配评分
├── data/         # 轻量偏好存储
├── model/        # 数据模型与写入配置
├── sources/      # 网易云 / 酷狗 / QQ / 酷我 / LRCLIB 五源与聚合器
└── ui/           # Wear Compose Material 3 界面（含设置/关于）、ViewModel、表冠滚动
```

---

## 致谢与协议

- 歌词源与产品设计灵感参考自 [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico)。
- 本项目仅供个人学习与本地曲库整理使用，采用 [MIT License](LICENSE) 开源。
