# 03 · Android / Kotlin 实现映射

> 目标：把设计稿落地成可维护的 Android 原生工程。本文给出技术选型、模块边界、关键接口与风险；版本号仅作示例，落地时按项目实际升级。

## 1. 技术栈（建议）

| 层 | 选型 | 说明 |
| --- | --- | --- |
| 语言 | Kotlin 2.x | 协程、Flow、Serialization |
| UI | Jetpack Compose + Material 3 | 单 Activity；`enableEdgeToEdge()` |
| 导航 | Navigation Compose（类型安全路由） | 与底部 Tab + 详情页结构匹配；支持预测性返回 |
| 状态 | ViewModel + `StateFlow`（UDF） | 单向数据流；`collectAsStateWithLifecycle` |
| 持久化 | Room（任务/预设/队列） + DataStore（设置） | 任务状态可恢复；预设 JSON 快照 |
| 后台 | 前台服务 `ProcessingService` | 通知栏进度/取消；Android 14+ 声明 FGS 类型 |
| 媒体预览 | Media3 `ExoPlayer` + `PlayerView`（Compose `AndroidView`）或 `MediaMetadataRetriever` 抽帧 | 预览/缩略图；不要引入重型播放器 UI |
| 图像加载 | Coil | 缩略图、封面 |
| 引擎 | JNI libffmpeg（首选）或 FFmpegKitNext / FFmpegKit 社区 fork（快速验证） | 见第 4 节 |
| DI | 手动 `AppContainer`（MVP）或 Hilt | 轻量优先；团队熟悉 Hilt 时可用 |
| 测试 | JUnit + Turbine + Compose UI Test + 真机引擎测试 | 命令构建器与状态机必须单测 |
| 构建 | Gradle Kotlin DSL + Version Catalog；App Bundle + ABI 拆分 | `minSdk 26`，`targetSdk/compileSdk` 取当时最新稳定 |

- 包名示例：`com.fflite.app`。单模块 `:app` 起步，按 `ui/`、`domain/`、`data/`、`engine/`、`service/`、`platform/` 分包；引擎若独立构建，可拆 `:engine` 模块。
- 不使用 WebView / Electron / Flutter；不做多模块过度设计。

## 2. 分层与目录

```text
app/src/main/java/com/fflite/app/
├─ FFLiteApp.kt                 // Application + AppContainer
├─ MainActivity.kt              // 单 Activity，edge-to-edge，NavHost
├─ ui/
│  ├─ theme/                    // Color/Type/Shape/Motion（对应 02 文档 token）
│  ├─ components/               // 按钮、Chip、任务卡、命令块、底部控制栏
│  ├─ home/                     // 首页
│  ├─ picker/                   // 预设选择
│  ├─ editor/                   // 任务编辑器
│  ├─ running/                  // 运行页
│  ├─ queue/                    // 队列与历史
│  ├─ presets/                  // 预设管理/编辑
│  ├─ settings/                 // 设置
│  ├─ command/                  // 命令预览/自定义命令
│  └─ navigation/               // 路由、Scaffold、WindowSizeClass 适配
├─ domain/
│  ├─ model/                    // Task、TaskStatus、EncodeSpec、Preset、MediaInfo
│  ├─ command/                  // CommandBuilder（唯一命令生成入口）
│  ├─ preset/                   // 内置预设定义、校验、导入导出
│  └─ task/                     // TaskRepository 接口、TaskScheduler、错误映射
├─ data/
│  ├─ db/                       // Room Entity/DAO/Database
│  ├─ prefs/                    // DataStore
│  ├─ saf/                      // SAF URI 解析、输出文件命名、权限检查
│  └─ repo/                     // 实现
├─ engine/
│  ├─ ProcessingEngine.kt       // 接口
│  ├─ FfmpegKitEngine.kt        // 方案 A
│  ├─ NativeFfmpegEngine.kt     // 方案 B（JNI）
│  ├─ ProgressParser.kt         // -progress 解析 / 回调映射
│  └─ cpp/ + CMakeLists.txt     // 若自建 JNI
├─ service/
│  └─ ProcessingService.kt      // 前台服务、通知、任务调度
└─ platform/
   ├─ notifications/            // 渠道、通知构建
   ├─ share/                    // ACTION_SEND 接收
   └─ shortcuts/                // 静态快捷方式
```

## 3. 关键领域模型

```kotlin
enum class TaskStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELED, INTERRUPTED }

data class Task(
    val id: String,
    val groupId: String?,
    val inputUri: String,
    val inputName: String,
    val presetId: String,
    val presetSnapshot: Preset,
    val spec: EncodeSpec,
    val outputUri: String?,
    val outputName: String,
    val status: TaskStatus,
    val progress: Float,
    val speed: String?,
    val etaSeconds: Long?,
    val commandArgs: List<String>,   // 实际执行的 argv
    val errorCode: String?,
    val errorMessage: String?,
    val createdAt: Long,
    val startedAt: Long?,
    val finishedAt: Long?,
    val logPath: String?,
)

data class EncodeSpec(
    val container: Container = Container.MP4,
    val video: VideoSpec? = VideoSpec(),       // null 表示 -vn
    val audio: AudioSpec = AudioSpec.Keep(),   // Keep / Aac(bitrate) / Mp3(bitrate) / None
    val trim: TrimRange? = null,               // startMs / endMs
    val scale: ScaleSpec? = null,              // limit 1080p / 720p / 480p / custom
    val fps: Int? = null,
    val gif: GifSpec? = null,
    val merge: MergeSpec? = null,              // 合并音视频
    val extraArgs: List<String> = emptyList(),
    val hardwareAccel: HardwareAccel = HardwareAccel.Auto,
)
```

- `presetSnapshot` 在任务创建时固化，避免用户后来改预设影响历史任务。
- `commandArgs` 保存**真实 argv**（不含 `ffmpeg` 可执行文件路径），命令预览从同一 `CommandBuilder` 生成并格式化，保证“看到的就是要执行的”。
- `TaskStatus` 与 01 文档状态机一一对应；`Paused` 在引擎不支持时不可达（UI 禁用）。

## 4. 引擎选型

### 方案 A：FFmpegKitNext / FFmpegKit 社区 fork

- 优点：接入快，`FFmpegKit.executeAsync(command, callback, logCallback, statisticsCallback)` 直接提供日志/进度；`FFmpegKit.cancel(sessionId)` 可取消；支持 `ffprobe`。
- 现状（2026-12 查证）：原 Arthenica FFmpegKit 已于 2025 年 1 月停止维护，官方仓库标注 retired；作者于 2026 年 7 月宣布官方续作 **FFmpegKitNext**（源码分发，不发布 Maven/CocoaPods 等预编译包，Android 提供 Kotlin API，基于 FFmpeg 6.1+，2026-10 已有 9.0.2 版本）；社区维护 fork 仍可在 Maven Central 获取。新项目需评估 FFmpegKitNext 自建构建或社区 fork，或自行维护，并审计 FFmpeg 版本、补丁与许可证。
- 限制：SAF `content://` 不能直接传给 ffmpeg，仍需复制到缓存或使用自定义 AVIO；暂停/恢复不支持（只能取消）；进度回调在主线程/后台线程需切流处理。
- 适合：MVP 验证、快速出可运行版本。

### 方案 B：自建 JNI libffmpeg（推荐长期）

- 编译 FFmpeg 静态库 + JNI 胶水，产物 `libffmpeg.so`（或拆 `libavcodec` 等）；通过 CMake/NDK 构建。
- 关键点：
  - 用 `avformat_open_input` / `avformat_find_stream_info` 探测；`avformat_alloc_output_context2` 建输出；`avcodec_parameters_copy` 处理 stream copy；转码用 `avcodec_send_packet` / `avcodec_receive_frame` / `avcodec_send_frame` / `avcodec_receive_packet`；`av_interleaved_write_frame` 写文件。
  - 进度：自定义 `AVIOContext` 读写回调统计字节数，或每处理一帧回调；日志：`av_log_set_callback` 转发到 Kotlin。
  - 取消：`AVIOInterruptCB` 返回 1（检查原子 `cancelRequested`），读写回调里也检查，保证 1 秒内退出。
  - 暂停：在回调里阻塞（条件变量）可实现，但需防 ANR/死锁；MVP 不做。
- 优点：可控、可裁剪体积、可做 SAF fd AVIO、长期可维护；缺点：工作量大，需熟悉 FFmpeg C API。

### SAF 输入/输出策略

FFmpeg 不能直接打开 `content://`。两种落地方式：

1. **fd 直通（推荐）**：`ContentResolver.openFileDescriptor(uri, "r")` 拿到 `ParcelFileDescriptor`，`Os.dup(pfd.fd)` 后把 fd 交给 JNI；native 用 `lseek/read/write` 实现自定义 `AVIOContext`（支持 seek 才能处理 mp4 等）。输出同理用 `"w"`/`"rw"` 模式打开，写回 SAF。需要处理 fd 生命周期与关闭，避免泄漏。
2. **缓存中转（MVP 兜底）**：`openInputStream` 复制到 `cacheDir/in/<uuid>.<ext>`，ffmpeg 用普通文件路径处理，完成后 `openOutputStream` 写回目标 URI。实现简单，但需要额外磁盘空间（约 1× 输入 + 1× 输出）并增加一次拷贝耗时；开始前检查可用空间，结束/失败清理。

- 输出文件名冲突：用 `DocumentFile` 在目标目录检查同名文件，自动追加 `(1)`，或在编辑器展示最终文件名；不要静默覆盖。
- 输出目录用 `OpenDocumentTree` + `takePersistableUriPermission`；权限失效时在开始前检测并提示重选。
- 临时文件只放 `cacheDir`（用户可清理），不要写公共存储；日志放 `filesDir/logs/`。

## 5. 命令构建（单一事实来源）

`CommandBuilder.build(spec, input, output): List<String>` 同时服务预览、执行、重试、预设编辑；禁止 UI 层手拼命令。

示例（压缩 1080p）：

```text
ffmpeg -y -i input.mp4 -vf scale=-2:1080 -c:v libx264 -preset medium -crf 26
       -c:a aac -b:a 128k -movflags +faststart -progress pipe:1 -nostats output.mp4
```

要点：

- `-y` 仅用于内部临时输出；写回 SAF 前由 `DocumentFile` 决定是否覆盖/改名。
- 裁剪：`-ss` 放在 `-i` 前是快速定位（可能从关键帧开始），放后面是精确裁剪但更慢；默认用“输入前 `-ss` + 输出前 `-t`”，并在 UI 标注“快速裁剪”，精确模式（P1）用 `-ss` 后置 + 重编码。`-t` 表示时长，`-to` 表示结束时间，构建器内部统一换算。
- 不放大：`scale=-2:'min(1080,ih)'` 或先用 `MediaInfo` 判断源高度；保持偶数宽高。
- 帧率：`-r 30`；保持源则不加。
- 音频：`-c:a aac -b:a 128k`；保留源则 `-c:a copy`（容器不兼容时自动转 AAC 并提示）；静音 `-an`。
- GIF：`-vf "fps=12,scale=480:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse"`，输出 `.gif`，无音频。
- 音频提取：`-vn -c:a libmp3lame -b:a 192k` 或 `-c:a copy`（按源编码选择）。
- 合并音视频：`-i video -i audio -map 0:v:0 -map 1:a:0 -c:v copy -c:a aac -shortest`；时长不一致用 `-shortest` 并提示。
- 字幕/元数据：默认 `-map 0:v:0 -map 0:a:0?`，避免带入不兼容字幕；高级参数可加 `-map 0:s?` 或 `-sn`。保留元数据 `-map_metadata 0` 按设置。
- 进度输出：`-progress pipe:1 -nostats`，stdout 为 key=value；stderr 为日志。若 JNI 直接控制，使用回调而非管道。
- 两遍编码（P1）：第一遍 `-pass 1 -an -f null /dev/null`，第二遍 `-pass 2`；Android 上 passlog 路径需放应用缓存并清理。

## 6. 进度、取消与日志

- **进度**：解析 `out_time_us`、`out_time_ms`、`frame`、`fps`、`speed`、`total_size`、`progress`；分母用 `MediaInfo.duration` 或 `-progress` 的 `out_time` 与已知时长；GIF/音频同样按时间估算。进度节流到 500ms 更新一次 UI，避免 Compose 频繁重组。
- **速度/剩余**：`speed=3.2x` 直接展示；ETA = 剩余时长 / speed（需处理 speed 缺失/0）。
- **取消**：FFmpegKit 用 `cancel(sessionId)`；JNI 用原子标志 + `AVIOInterruptCB`。取消后清理临时输出；状态 `CANCELED`；通知移除。
- **日志**：每任务写 `filesDir/logs/<taskId>.log`；内存中保留最近 N 行（如 500 行）供运行页/日志页；滚动写盘避免内存膨胀。日志回调线程 → `Flow` → UI 主线程。
- **错误映射**：优先用引擎错误码/退出码；再匹配 stderr 关键字（`No space left on device`、`Permission denied`、`Invalid data found`、`Unknown encoder`、`Error opening input` 等）映射到 02 文档错误码；原始 stderr 始终保留在日志。
- **进程被杀**：Room 里 `RUNNING` 的任务在下次启动扫描并标记 `INTERRUPTED`；服务 `onDestroy` 正常清理当前任务为 `FAILED`/`CANCELED` 视原因而定，避免僵尸状态。

## 7. 前台服务与通知

```kotlin
class ProcessingService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int { ... }
    // 启动：startForeground(NOTIF_ID, buildProgressNotification(...), FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
    // 动作：ACTION_START / ACTION_CANCEL / ACTION_PAUSE / ACTION_RESUME
    // 停止：任务结束且队列为空时 stopSelf()
}
```

- **Android 13+**：`POST_NOTIFICATIONS` 运行时权限；首次开始任务前解释并请求。拒绝时任务仍可运行，但通知不可见，需在页内提示。
- **Android 14+**：声明 `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROCESSING`，`android:foregroundServiceType="mediaProcessing"`；从用户可见的前台启动（不能在后台悄悄启动）。
- **Android 15+**：`mediaProcessing` 类型有运行时长上限（约 6 小时/24h，具体以目标 API 文档为准）；`Service.onTimeout()` 时保存进度、停止服务、把任务标记为 `INTERRUPTED` 并提示用户拆分/重试。`dataSync` 类型不再适合长任务。
- 通知渠道：`processing`（低重要性、持续、仅进度/取消）、`results`（默认重要性、完成/失败）；Android 13+ 用户可单独关闭。
- 通知更新节流（≥1s/次，或进度变化 ≥1%）；完成通知带“打开/分享”，失败通知带“重试”。
- 进程死亡：服务被系统杀时 `onTaskRemoved`/`onDestroy` 尽量落盘；下次启动恢复状态。

## 8. 数据持久化

### Room 表

- `TaskEntity`：字段对应 `Task`；`specJson`、`presetSnapshotJson` 用 kotlinx.serialization 存储；`commandArgsJson` 保存 argv；索引 `status`、`createdAt`、`groupId`。
- `PresetEntity`：`id`、`name`、`category`、`builtIn`、`specJson`、`createdAt`、`updatedAt`、`sortOrder`。
- `TaskGroupEntity`（可选）：批量父任务，存名称、创建时间、并行策略；子任务通过 `groupId` 关联。
- 状态更新用事务；启动时做一次状态修复（`RUNNING` → `INTERRUPTED`，`QUEUED` 保持）。
- 删除任务：删除日志文件与临时文件；输出文件默认保留（用户资产），删除任务不删输出，需在 UI 说明。

### DataStore

- `outputTreeUri`、`fileNameTemplate`、`themeMode`、`advancedVisible`、`hardwareAccel`、`maxParallel`、`backgroundEnabled`、`notifyOnComplete`、`logRetentionCount`、`keepMetadata`。
- 设置变更通过 `Flow` 注入 ViewModel；不把大对象放 DataStore。

## 9. 任务调度

- `TaskScheduler` 持有队列（Room 为事实来源 + 内存 `Mutex`/`Channel`）；默认并发 1，可配置 1–3。
- 每个任务执行前：校验 URI 可读、输出目录可用、空间（估算）足够、引擎可用；校验失败直接 `FAILED` + 错误码，不启动服务。
- 批量：父任务创建 N 个子任务 `QUEUED`；调度器按顺序取；批量取消取消未开始与运行中；失败子任务不阻塞后续（默认继续），批量页显示“部分失败”；全部完成/失败后发一条汇总通知。
- 重试：`FAILED`/`INTERRUPTED` → 重置进度、重新生成命令（使用原快照）→ `QUEUED`；不重复创建任务。
- 并行与热：并行 > 1 时限制仅对 CPU 编码；硬件编码建议串行（避免编码器实例冲突）；温度过高时系统会降频，不主动干预。
- 任务与 UI 解耦：`TaskRepository.observeTasks()` 提供 Flow；运行页只订阅对应 task；服务更新 Room + 通知。

## 10. SAF、权限与系统集成

- 选择媒体：`rememberLauncherForActivityResult(OpenDocument())`，MIME `arrayOf("video/*", "audio/*")`；多选用 `OpenMultipleDocuments`；`ACTION_SEND_MULTIPLE` 同样支持。
- 持久化权限：对每个选中的 URI 调 `takePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION)`；输出目录 `OpenDocumentTree` + 读写权限；启动时 `persistedUriPermissions` 校验，失效则提示重选。
- 不需要 `READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`；不要申请 `READ_MEDIA_VIDEO`（SAF 足够），降低商店审核与隐私风险。
- 分享接收：`MainActivity` 的 `intent` 处理 `ACTION_SEND` / `ACTION_SEND_MULTIPLE`，`EXTRA_STREAM` 可能是 `Uri` 或 `ArrayList<Uri>`；临时读权限只在本次进程有效，导入后尽快复制/持久化或提示用户重新选择。
- 快捷方式：`res/xml/shortcuts.xml` 静态 shortcuts，intent 指向 `MainActivity` 并带 action 参数；动态快捷方式（最近预设）P1。
- 媒体信息：`MediaMetadataRetriever` 获取时长/宽高/旋转/码率/MIME；HDR、像素格式、字幕流等细节用 ffprobe/JNI 探测（MVP 可先展示基础信息）。
- 预览：Media3 `ExoPlayer` + `PlayerView`（`useController = false`，自定义播放按钮）；编辑器用源文件预览；运行页用源缩略图 + 进度遮罩，避免解码输出占用资源。缩略图 `MediaMetadataRetriever.getFrameAtTime` + Coil 缓存。
- 电池优化：设置页展示 `PowerManager.isIgnoringBatteryOptimizations`，按钮跳转 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（说明用途）；不强制、不反复弹窗。

## 11. Compose 与 UI 实现要点

- 主题：`FFLiteTheme` 提供 Light/Dark `ColorScheme`（映射 02 文档 token）；`Typography` 自定义；`Shapes` 映射圆角；`MotionScheme` 或自定义 `tween` 时长。
- 导航：`NavHost` + 类型安全 route（`@Serializable data object Tasks` 等）；底部 `NavigationBar` 仅在顶层路由显示；详情页 `Scaffold(bottomBar = EditorBottomBar())`。
- 自适应：`calculateWindowSizeClass()`；compact 用 `NavigationBar`，medium/expanded 用 `NavigationRail` + `ListDetailPaneScaffold` 或自建双栏；`WindowInsets` 处理状态栏/手势条/IME（`imePadding()`）。
- 状态：ViewModel 暴露 `StateFlow<UiState>`；UI 事件用 sealed interface；一次性事件（Snackbar/导航）用 `Channel` 或 `SharedFlow`；`collectAsStateWithLifecycle`。
- 列表：`LazyColumn` 用稳定 key（taskId）；运行中进度只更新对应 item，避免整列表重组；日志用 `LazyColumn` + `SelectionContainer` + 自动滚动（用户上滑时暂停自动滚动）。
- 命令块：用 `AnnotatedString` 按 token 着色；横向滚动用 `Modifier.horizontalScroll`；长按选择可复制。
- 底部控制栏（运行页）：`Box` 叠加 + `pointerInput` 垂直拖拽 + `animateTo` 吸附到 2 个档位；注意与系统返回手势/底部安全区协调，默认不覆盖手势条；拖拽把手 32×4dp。
- 动效：`AnimatedVisibility` 折叠高级参数；`animateFloatAsState` 进度；遵循 `LocalMotionDurationScale`/系统动画开关。
- 触控：所有 `IconButton` 48dp；列表项整行 `clickable`；右侧按钮用 `IconButton` 独立；删除/取消加确认或 Snackbar 撤销。
- 可访问性：`contentDescription`、`semantics { stateDescription = ... }`、`liveRegion`；最小字号 12sp（正文 13sp）；200% 字号下用 `FlowRow`/自适应高度；颜色对比度按 02 文档。

## 12. 构建、体积与许可证

- **体积**：FFmpeg 带 x264/x265 会显著增大 APK（可能 20–60MB/ABI）；使用 App Bundle + ABI split，按需启用解码器/编码器（`--disable-everything` 后按白名单开启），去掉不需要的滤镜/协议；避免打包所有编码器。可选动态 feature 分发高级编解码器（复杂度较高，P1）。
- **ABI**：优先 `arm64-v8a`；需要兼容旧设备再加 `armeabi-v7a`（体积翻倍）。模拟器用 `x86_64` 仅 debug。
- **许可证**：
  - FFmpeg 默认 LGPL；启用 `--enable-gpl`（如 x264、x265）后整体受 GPL 约束，闭源分发需谨慎。
  - 可选路线：LGPL 构建 + 硬件编码器 / OpenH264（BSD，需评估质量与码率控制）/ 其他 LGPL 编码器；或应用本身开源以兼容 GPL。
  - 必须随应用提供许可证文本、源码获取方式（GPL 要求）与第三方 notices；上架前法务确认。
- **NDK/CMake**：`externalNativeBuild` 配置；FFmpeg 交叉编译脚本放 `engine/build/`；产物按 ABI 放 `jniLibs/`；确保 16KB page size 兼容（Android 15+ 新设备要求；链接时加 `-Wl,-z,max-page-size=16384`，NDK 较新版本默认支持，需验证）。
- **R8**：保留 JNI 回调类/方法（`-keep class com.fflite.app.engine.**`）；native 方法名用 `@JvmStatic`/`RegisterNatives` 时注意混淆；测试 release 构建。
- **签名/上架**：Play 需要隐私政策（本地处理、不收集媒体内容）；若声明“不联网”，注意引擎组件更新/崩溃上报要关闭；不要使用 `MANAGE_EXTERNAL_STORAGE`（会被拒审）。

## 13. 测试策略

| 层 | 内容 |
| --- | --- |
| 单元测试 | `CommandBuilder` 每种预设/裁剪/GIF/音频/自定义参数的 golden argv；`ProgressParser` 解析样例；`ErrorMapper` 关键字映射；状态机转换（非法转换拒绝）；预设 JSON 序列化/迁移 |
| 集成测试（真机） | 小样本视频：压缩/裁剪/音频/GIF/合并各跑一遍，校验输出可播放、时长/尺寸正确；取消在 1s 内生效；空间不足/源文件缺失的错误路径；前后台切换；杀进程恢复状态 |
| UI 测试 | Compose：首页→选择→预设→编辑器→运行（假引擎）；批量；失败重试；命令 Sheet；深色/200% 字号/横屏截图测试（Paparazzi 可选） |
| 性能 | 10 分钟 1080p 视频 CPU/内存/耗电；大文件（>2GB）SAF 读取；列表 100 条任务滚动；进度更新不卡顿 |
| 兼容 | Android 8/10/12/13/14/15/16 代表机型；折叠屏/平板；arm64/armv7；深色/浅色；不同厂商后台限制（小米/华为/OPPO 电池策略） |

## 14. 实施顺序（与 04 路线图对应）

1. 工程骨架 + 主题/导航 + 假引擎；首页/导入/预设/编辑器/运行页 UI 跑通。
2. 真引擎（先 FFmpegKitNext / fork 或 JNI）跑通“压缩单个视频”：SAF 读入 → 转码 → 写回；进度/取消/日志/通知。
3. 队列 + 批量 + Room 持久化 + 中断恢复。
4. 裁剪/音频/GIF/合并预设与命令构建器；媒体信息。
5. 自定义命令 + 预设管理/导入导出 + 命令预览编辑闭环。
6. 硬件加速、平板/折叠屏、可访问性、体积/许可证收尾与发布。

## 15. 主要风险与对策

| 风险 | 影响 | 对策 |
| --- | --- | --- |
| FFmpegKit 生态维护断层 | 安全/兼容问题、无修复 | 优先评估 FFmpegKitNext 或维护中的 fork；锁定版本审计；预留 JNI 路线 |
| GPL 许可证 | 闭源分发受限 | 早期决定许可证路线；法务确认；避免无意启用 GPL 库 |
| SAF 性能/兼容 | 大文件慢、部分 URI 无法 seek | fd 直通 AVIO 优先；缓存中转兜底；大文件提示与空间校验 |
| 前台服务限制 | Android 14/15 后台被杀/超时 | 正确声明 FGS 类型；`onTimeout` 保存状态；首次启动在前台；提示用户 |
| 硬件编码兼容性 | 输出花屏/失败 | 默认 CPU；硬件加速按设备能力探测并回退；真机矩阵测试 |
| APK 体积 | 下载转化率低 | 裁剪编解码器、ABI 拆分、按需分发；透明说明体积 |
| 大文件/低存储 | OOM/失败 | 流式处理、缓存中转前空间校验、避免一次性读入内存 |
| 自定义命令滥用 | 任意文件/网络访问 | 协议白名单（仅 file/pipe）、路径限制在应用可访问范围、静态校验、运行前确认；不开放 shell |
| 设备发热/耗电 | 长时间转码体验差 | 默认串行、可配置并行、进度/ETA 准确、建议充电时处理（提示不强制） |

## 16. 依赖清单（示例）

```toml
[versions]
kotlin = "2.x"
composeBom = "2025.x"          # 以实际稳定版为准
activityCompose = "1.10.x"
navigation = "2.9.x"
room = "2.7.x"
datastore = "1.1.x"
media3 = "1.6.x"
coil = "2.7.x"
serialization = "1.8.x"

[libraries]
androidx-core-ktx = ...
androidx-activity-compose = ...
androidx-compose-bom = ...
androidx-compose-material3 = ...
androidx-navigation-compose = ...
androidx-lifecycle-viewmodel-compose = ...
androidx-lifecycle-runtime-compose = ...
androidx-room-runtime = ...
androidx-room-ktx = ...
androidx-room-compiler = ...
androidx-datastore-preferences = ...
androidx-media3-exoplayer = ...
androidx-media3-ui = ...
coil-compose = ...
kotlinx-serialization-json = ...
```

- 不引入的：Hilt（MVP 手动 DI）、Retrofit/OkHttp（无网络）、Room 之外的 ORM、WebView、播放器全家桶。
- 若需要 ffprobe：FFmpegKit/FFmpegKitNext 提供 `FFprobeKit`；JNI 方案可复用 `avformat_find_stream_info` 导出 JSON。
