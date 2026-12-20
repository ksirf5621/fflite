# FFLite · 图形化轻量 ffmpeg（Android 原生 / Kotlin）

> 参考 **escrcpy** 的理念：把强大的命令行工具，包装成“对象优先、控制栏、预设复用、命令透明”的图形工作流。
> 本项目先做 **GUI 设计**，优先适配 **Android 原生 Kotlin + Jetpack Compose**。

## 下载

- [v0.2.0-alpha debug APK（Prism 设计语言版，推荐）](https://github.com/ksirf5621/fflite/releases/tag/v0.2.0-alpha)
- [v0.1.0-alpha debug APK](https://github.com/ksirf5621/fflite/releases/tag/v0.1.0-alpha)
- 源码：[github.com/ksirf5621/fflite](https://github.com/ksirf5621/fflite)

> 当前为 debug 构建，仅用于测试；真机已验证单文件 H.264 MP4 转码与 Prism 全套视觉，批量流程验证中。

## 先看这里

| 内容 | 位置 |
| --- | --- |
| 主界面总览（任务中心 / 预设选择 / 编辑器 / 运行中） | [`mockups/overview-main.png`](mockups/overview-main.png) |
| 更多界面（队列 / 预设 / 设置 / 命令预览 / 自定义命令） | [`mockups/overview-more.png`](mockups/overview-more.png) |
| 深色主题总览 | [`mockups/overview-dark.png`](mockups/overview-dark.png) |
| 单屏设计稿（SVG + PNG） | [`mockups/`](mockups/) |
| 产品定位与 escrcpy 理念映射 | [`docs/00-产品定位与escrcpy理念.md`](docs/00-产品定位与escrcpy理念.md) |
| 信息架构与交互流程 | [`docs/01-信息架构与交互流程.md`](docs/01-信息架构与交互流程.md) |
| GUI 设计规范（颜色 / 字体 / 组件 / 页面标注） | [`docs/02-GUI设计规范.md`](docs/02-GUI设计规范.md) |
| Android Kotlin/Compose 实现映射 | [`docs/03-Android-Kotlin实现映射.md`](docs/03-Android-Kotlin实现映射.md) |
| MVP 范围与路线图 | [`docs/04-MVP与路线图.md`](docs/04-MVP与路线图.md) |
| Prism 设计语言（HCT 配色 / 连续圆角 / 液态玻璃 / 弹簧动效） | [`docs/05-Prism设计语言.md`](docs/05-Prism设计语言.md) |
| Prism 落地规范（给改代码的人） | [`docs/05-Prism设计语言落地规范.md`](docs/05-Prism设计语言落地规范.md) |
| **真机界面截图（Prism 版）** | [`docs/screenshots/`](docs/screenshots/) |
| v0.1 版真机界面截图 | [`screenshot-home.png`](screenshot-home.png) |

## 一句话产品

**FFLite** 是一个 Android 原生的轻量 ffmpeg 图形前端：选媒体 → 选预设 → 开始处理；高级用户随时展开并编辑最终 ffmpeg 命令。

## 核心设计决策

1. **三步完成**：选择媒体（SAF）→ 选择预设 → 参数确认并开始。首页快捷任务可再少一步。
2. **任务优先，而不是参数优先**：首页是“任务中心”，不是一堆编码器表单；参数按场景预设组织。
3. **命令透明**：每个任务都能查看最终 ffmpeg 命令，支持复制、编辑、另存为预设；不做黑盒。
4. **可拖拽控制栏**：运行页底部提供类似 escrcpy 的可拖拽控制栏（暂停 / 取消 / 日志 / 后台），离开页面任务继续。
5. **原生轻量**：Kotlin + Compose + Material 3，无 Electron / WebView；使用 SAF 不申请全盘存储权限；按 ABI 拆分、按需编解码器。
6. **队列与批量**：任务持久化、串行/并行、失败重试；进度通知与系统分享接入。
7. **预设即能力**：内置压缩 / 转码 / 音频 / GIF / 裁剪预设，支持自定义与导入导出。

## 设计稿索引

| 编号 | 界面 | 文件 |
| --- | --- | --- |
| 01 | 任务中心（浅色） | `mockups/01-home.png` |
| 02 | 任务中心（深色） | `mockups/02-home-dark.png` |
| 03 | 预设选择 | `mockups/03-preset-picker.png` |
| 04 | 任务编辑器（压缩） | `mockups/04-editor.png` |
| 05 | 任务编辑器（深色） | `mockups/05-editor-dark.png` |
| 06 | 运行中 + 可拖拽控制栏（深色） | `mockups/06-running-dark.png` |
| 07 | 队列与历史 | `mockups/07-queue.png` |
| 08 | 预设管理 | `mockups/08-presets.png` |
| 09 | 设置 | `mockups/09-settings.png` |
| 10 | ffmpeg 命令预览 Bottom Sheet | `mockups/10-command-preview.png` |
| 11 | 自定义命令（深色） | `mockups/11-custom-command-dark.png` |

## 工作假设（待你确认）

- 暂定名 **FFLite**，包名示例 `com.fflite.app`，可随时替换。
- 首发只做 **Android 手机**（竖屏），同时给出平板/折叠屏的双栏适配规则。
- `minSdk 26`，当前 `targetSdk 35`；UI 用 Jetpack Compose + Material 3。
- ffmpeg 执行引擎：当前使用 Maven 上的维护版 `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9`（LGPL，`arm64-v8a` + `x86_64`）；长期评估自建 **JNI 封装**。
- “暂停”是目标态设计；FFmpegKit 系封装原生只支持取消，若 MVP 采用 FFmpegKitNext/fork，暂停按钮先禁用/隐藏，等自建进程引擎后再启用。
- 输出目录使用 SAF；MVP 可先用应用缓存中转（实现简单），长期推荐 fd 直通 AVIO，避免大文件二次拷贝（详见实现映射文档）。

## 设计稿怎么生成的

`mockups/generate_mockups.py` 用 Python 生成 11 张 SVG（360×800 dp 逻辑尺寸），再通过 `rsvg-convert` 转成 800×1720 PNG；`mockups/make_board.py` 用 PIL 拼成三张总览板。修改文案或布局后重新运行即可：

```bash
cd mockups
python3 generate_mockups.py
python3 make_board.py
```

## 构建与安装

要求：JDK 17、Android SDK Platform 35、Build-Tools 35.0.1。

```bash
./gradlew assembleDebug
# 输出：app/build/outputs/apk/debug/app-debug.apk
```

首次构建需要下载 Gradle 与 Maven 依赖；`local.properties` 不提交，需在本机指向 Android SDK（例如 `sdk.dir=/path/to/Android/Sdk`）。

## 当前实现进度

Android 工程源码位于本仓库根目录，首发引擎采用 Maven 上的维护版 `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9`（LGPL，`arm64-v8a` + `x86_64`），不包含原 FFmpegKit 社区版的 GPL 编码器。

已实现：

1. Jetpack Compose + Material 3（动态取色 / 浅色 / 深色 / 跟随系统）、单 Activity + Navigation Compose。
2. 流程：SAF 选择媒体（**支持多选**）→ 预设选择 → 参数编辑器（命令透明、命令预览/复制、存为预设）→ 处理页。
3. 任务页：进度、日志 Bottom Sheet、取消/重试、分享/打开输出、前台通知、SAF 输出目录、应用专属输出目录兜底。
4. 队列与历史：Room 持久化、串行处理、批量 `groupId` 分组卡片、批量取消；服务空闲后自动退出；重启后恢复 `QUEUED` 任务。
5. 设置：主题、文件名模板、硬件加速开关、高级参数默认展开、输出目录、清空历史；通知权限引导。
6. 已编译并安装到真机（realme RMX5200，Android 17 / API 37）；单文件 H.264 MP4 转码闭环已跑通（`ffmpeg-kit-full`，输出 3.9 MB）。批量真机验证仍待完成。
7. **Prism 设计语言**（Kotlin + Compose 原生重写，未复制 GPL 源码）：自研 HCT 取色引擎（8 个文件，与 Dart 原版逐位一致）、超椭圆连续圆角、液态玻璃材质、极光背景、弹簧动效；设置页可选四种配色风格（鲜明 / 染色 / 柔和 / 单色）与种子色，并可切回 Material You 系统动态取色。全套界面已在真机逐屏复验（任务中心 / 队列 / 预设 / 预设选择 / 任务详情 / 设置），连续圆角、玻璃导航条、状态色与极光背景均正常。

单元测试覆盖 HCT 保真度与超椭圆几何（28 个用例，`./gradlew :app:testDebugUnitTest --offline --no-configuration-cache`）。

已知待做：

1. 真机验证批量选择、批量队列卡片与批量取消；验证系统文件选择器多选、旋转/后台切换、分享/打开输出在 Android 17 上的行为。
2. 把裁剪精度、输出大小估算和硬件编码回退做得更准确；补充异常/中断恢复和更多编码器能力探测。
3. 自定义命令编辑器、预设导入导出、系统分享入口（ACTION_SEND）等后续能力。
