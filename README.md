<p align="center">
  <img src="docs/app-icon.png" width="108" height="108" alt="Lyrico Wear OS Icon" />
</p>

# Lyrico for Wear OS

[![Build Wear OS APK](https://github.com/yansheng1014/Lyrico-WearOS/actions/workflows/build.yml/badge.svg)](https://github.com/yansheng1014/Lyrico-WearOS/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/yansheng1014/Lyrico-WearOS?label=Release)](https://github.com/yansheng1014/Lyrico-WearOS/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

一款专为 **Wear OS 圆形智能手表** 打造的本地音乐标签、封面与逐字歌词补齐工具，基于 **Kotlin + Jetpack Compose for Wear OS Material 3** 原生构建（Release 包仅 **~2.2 MB**）。

灵感源自 [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico)，针对手表离线听歌场景做了深度适配——直接将补齐后的标签、封面、内嵌歌词与同名 `.lrc` 写入本地存储，让本地播放器在断网重进后也能永久离线显示逐字与双语歌词。

---

## 核心特性

- **原生 Wear OS Material 3 体验**
  - 基于 `androidx.wear.compose:compose-material3:1.7.2`，采用 `AppScaffold` + `ScreenScaffold` + 分段 `ScrollIndicator` + `FilledTonalButton` + `SwitchButton` + 底部弧形 `EdgeButton`。
  - 全面接入原生 `CircularProgressIndicator`、`SegmentedCircularProgressIndicator`、`SuccessConfirmationDialog`、`FailureConfirmationDialog` 与 `OpenOnPhoneDialog` 状态动效。
  - 纯黑 OLED 配色、支持表冠旋转滚动与原生右滑返回；内置初次使用「免责与隐私声明」与「关于」页（支持配对手机一键打开仓库链接）。
- **高性能按需交互**
  - **按需扫描与搜词**：关闭启动自动扫盘与进入曲目自动搜词；存在本地缓存时零扫盘秒开上次曲库，扫描与联网搜词完全按需触发。
  - **并发扫描 + 增量索引缓存**：3 路协程并发读标签，未改动音频与 `.lrc` 直接命中 JSON 缓存；扫描期零拷贝探测封面，详情页按需下采样解码并配合 4MB LRU 缓存复用下载结果。
  - **短音频过滤**：设置页内置「剔除 1 分钟以下」开关（默认开启），自动过滤 `< 60s` 铃声/提示音，切换即时生效并同步作用于批量补齐。
- **封面预览与音频规格详情**
  - 单曲详情页支持本地/候选封面预览，点击可全屏放大并在「候选新图 / 本地原图」间一键切换对比。
  - 内置附加音频信息卡片，清晰展示格式、码率（含 VBR）、位深、采样率、声道、时长、文件大小及歌词状态。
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
  - 写入完成后自动触发 `MediaScannerConnection` 通知系统媒体库刷新；支持**单曲候选挑选补齐**与**一键批量补齐**（分段进度环、实时日志、随时中止）。

---

## 界面预览

### 核心页面总览（v1.1.0）
![Lyrico Wear OS Screens](docs/preview-all-screens.png)

### 封面预览对比 & 新增交互细节
![Cover Preview & Comparison](docs/preview-cover-focus.png)
![New Additions](docs/preview-new-additions.png)

---

## 安装与权限授予

1. 前往 [GitHub Releases](https://github.com/yansheng1014/Lyrico-WearOS/releases) 直接下载最新版本的 `Lyrico-WearOS-vX.Y.Z-release.apk`（也可在 [GitHub Actions](https://github.com/yansheng1014/Lyrico-WearOS/actions) 下载最新构建产物）。
2. 通过 ADB 安装到手表：
   ```bash
   adb install -r Lyrico-WearOS-v1.1.0-release.apk
   ```
   > **覆盖安装说明**：自 `v1.1.0` 起已启用固定 Release 签名证书。若此前安装过早期随机 debug 签名版本，请先卸载旧版一次；从 `v1.1.0` 开始后续所有版本均可直接覆盖安装。
3. Wear OS 5 通常隐藏了「所有文件访问权限」系统开关，建议使用 `appops` 直接授予写入权限：
   ```bash
   adb shell appops set com.yansheng.lyrico.wear MANAGE_EXTERNAL_STORAGE allow
   ```

---

## 本地与云端构建

- **云端构建（推荐）**：推送到 `main` 分支或在 Actions 页手动触发 `Build Wear OS APK` 即可自动运行单元测试并生成经 R8 裁剪与固定签名的 Release APK（~2.2 MB）。
  - 如需在 Fork 仓库中启用固定签名，请在仓库 `Settings -> Secrets and variables -> Actions` 中配置 `RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`（未配置时自动回退 debug 签名）。
- **本地构建**（需 JDK 21 与 Android SDK API 37.0）：
  ```bash
  ./gradlew testDebugUnitTest assembleRelease
  ```

---

## 目录结构

```text
app/src/main/java/com/yansheng/lyrico/wear/
├── audio/        # 并发曲库扫描、JAudioTagger 标签/音频规格/封面/.lrc 读写、下采样解码与压缩
├── core/         # Enhanced LRC / YRC / KRC 转换、24KB 保护、智能匹配评分
├── data/         # 轻量偏好存储、增量曲库索引缓存 (LibraryIndexCache)
├── model/        # 数据模型、音频规格与写入配置
├── sources/      # 网易云 / 酷狗 / QQ / 酷我 / LRCLIB 五源、连接池与 LRU 封面缓存聚合器
└── ui/           # Wear Compose Material 3 界面（曲库/详情/批量/设置/关于/免责声明）、ViewModel、表冠滚动
```

---

## 更新日志

完整版本变更记录请参阅 [CHANGELOG.md](CHANGELOG.md)。

---

## 免责声明与开源协议

- 歌词源与产品设计灵感参考自 [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico)。
- 本应用仅用于个人本地正版音乐的标签、封面与歌词整理，不提供任何音频下载服务；所有网络请求仅在用户主动触发搜索时发送必要曲目关键词，不收集或上传用户个人隐私数据。
- 本项目采用 [MIT License](LICENSE) 开源。
