# 05 · Prism 设计语言（FFLite 实现说明）

> 本文记录 FFLite 在 **Kotlin + Jetpack Compose** 中重新实现 prism 设计语言的方案与结果。
> 参考的原始设计来自 Flutter 库 [prism_ui](https://github.com/chen08209/prism_ui)（GPL-3.0），
> 其代码受许可证约束**未被直接复制**；本项目以 Compose 原生方式重写了它的设计语言，
> 并在 Android 平台上做了合理取舍（详见第 5 节）。

---

## 1. 设计目标

prism 的视觉语言由四根支柱组成，本项目逐一复现：

| 支柱 | prism 原作 | FFLite 的实现 | 位置 |
|---|---|---|---|
| **动态取色** | HCT 色域 + 四种配色风格 | 自研 HCT 求解器（Kotlin 移植，Apache-2.0） | `ui/theme/hct/` |
| **连续圆角** | Flutter `ContinuousRectangleBorder`（超椭圆） | `SuperellipseShape`（双三次 Bézier 解析构造） | `ui/theme/prism/PrismShapes.kt` |
| **液态玻璃** | `BackdropFilter` 背景模糊 | 半透明 + 镜面渐变 + 渐变描边 + 投影的组合材质 | `ui/theme/prism/PrismGlass.kt` |
| **弹簧动效** | `SpringDescription` 系列 | `PrismMotion` 动效 token | `ui/theme/prism/PrismMotion.kt` |

同时保留 FFLite 作为 **Android 原生工具** 的取向：Material You 动态取色可用、
系统手势与返回栈行为不变、无需 Flutter 运行时。

---

## 2. 动态取色：HCT 与四种配色风格

### 2.1 为什么自己写 HCT

`prism_ui` 的取色逻辑依赖 Flutter 生态里的 HCT 实现，而 Android 侧官方只有
Material Components 的 `material-color-utilities`（Java）版本，且它的 API 与 prism 的用法
（自定义 palette、`DynamicColor` 角色、tonal offset）并不一致。

因此本项目把 prism 依赖的 **material-color-utilities（HCT 核心）** 按 Dart 源码逐行移植为
Kotlin（`ui/theme/hct/`，共 8 个文件）：

```
ColorUtils.kt       object ColorUtils + object MathUtils（XYZ/Lab/ARGB 转换）
ViewingConditions.kt sRGB 标准观察者条件
Hct.kt              class Hct（hue / chroma / tone ↔ ARGB）
HctSolver.kt        object HctSolver.solveToInt（CAM16 + 色调保持求解）
TonalPalette.kt     class TonalPalette（给定 hue/chroma 的一组色调）
DynamicColor.kt     class DynamicColor（角色定义：palette/tone/背景判定/对比度）
DynamicScheme.kt    class DynamicScheme + enum Variant（CONTENT/TONAL_SPOT/MONOCHROME）
MaterialDynamicColors.kt  45 个 Material 语义角色的定义
```

**移植保真度**：用 Dart SDK 3.14.4 直接跑原始 `prism_ui/lib/hct/*.dart`，与 Kotlin 侧
逐角色、逐变体、逐明暗模式导出对比，**282 行输出逐字节一致**；`HctSolver.solveToInt`
另做了 60 组随机色相的 sweep，同样完全一致。

> 移植中刻意保留了一个 Dart 语义差异：Dart 的 `double.round()` 是「四舍五入远离零」，
> 而 Kotlin 的 `kotlin.math.round` 是「银行家舍入」。在 `16.5 / 64.5 / 90.5` 这类
> 半整数上两者结果不同，会影响 `fixIfDisliked` 等判断，因此在 `DynamicColor.kt`
> 中以 `internal fun dartRound(...)` 精确还原 Dart 语义。

### 2.2 四种配色风格

`ColorStyle` 定义四种风格（`ui/theme/PrismColors.kt`）：

| 风格 | 观感 | 主色来源 | 中性色 |
|---|---|---|---|
| `VIVID` 鲜明 | 强调色跳脱、对比强 | 种子色**直接使用**（保留原始色相与饱和度），暗色下自动提亮以保证对比 | 中性（低色度） |
| `TINTED` 染色 | 主色明显、中性带同色倾向 | 同 VIVID | 中性色**染色**（色度按种子色推导） |
| `SOFT` 柔和 | 低饱和"粉笔感"，长时间使用不累 | 调色板派生（`TONAL_SPOT` 变体） | 中性 |
| `MONOCHROME` 单色 | 完全去色，只用明度区分层级 | 去色调色板（`MONOCHROME` 变体） | 中性 |

其中 `SOFT` / `MONOCHROME` 直接对应 material-color-utilities 的 `DynamicScheme`
变体（`TONAL_SPOT` / `MONOCHROME`）；`VIVID` / `TINTED` 是在其之上叠加
**「保留原始种子色」** 的处理——这是 prism 观感的关键，因为纯 tonal palette 会把
用户选的种子色洗淡。

### 2.3 状态色

除了 Material 的 45 个语义角色，`PrismScheme` 额外提供三个状态色组：

```
success / onSuccess / successContainer / onSuccessContainer
warning / onWarning / warningContainer / onWarningContainer
destructive / onDestructive / destructiveContainer / onDestructiveContainer
```

它们同样由 HCT 派生（成功 = 绿、警告 = 琥珀、危险 = 红），因此会跟随明暗模式与
配色风格变化，而不是写死。组件通过 `LocalPrismScheme.current` 取用，
**在 Material You 动态取色模式下也照常可用**，组件代码无需关心当前是哪套配色。

### 2.4 Material You 兼容

`FFLiteTheme` 里 `dynamicColor = true`（且 Android 12+）时，**只有颜色**换用系统的
`dynamicLightColorScheme` / `dynamicDarkColorScheme`，形状、材质、动效保持 Prism 一致。
用户可以随时在「设置 → 配色」里关闭，回到种子色驱动的 Prism 配色。

---

## 3. 连续圆角（Superellipse）

### 3.1 几何

prism 的连续圆角用超方程描述：

```
|x/a|^n + |y/b|^n = 1
```

`n = 2` 是圆角，`n` 越大越"方"。FFLite 用 `squareness`（0~1）线性映射到 `n = 2 + 6·s`：

| squareness | 指数 n | 观感 |
|---|---|---|
| 0 | 2 | 圆形圆角 |
| 0.6（默认） | 5.6 | 柔和 squircle |
| 1 | 8 | 接近直角 |

### 3.2 渲染

`SuperellipseShape` 把每个象限拆成两段**三次 Bézier**，控制点由解析式解出
（要求曲线在端点、对角点、以及半程中点都精确落在超椭圆上，并精确匹配端点切线），
不靠采样拟合。`n = 2` 时该构造退化为经典的 45° 圆弧最优近似
（`kappa = 4/3·tan(π/16) ≈ 0.265216`），可作为数学正确性的自检。

半径处理与 Compose 的 `RoundedCornerShape` 一致：超过半边长会被等比缩小，
RTL 布局下 start/end 自动镜像。

> **坐标约定（真机踩过的坑）**：角盒里的 `lu` / `lv` 分别沿两条边**从顶点**量起，
> 超椭圆的圆心在角盒的**对角**（`lu = lv = 1`），所以角上曲线满足
> `(1 - lu)^n + (1 - lv)^n = 1`，参数化 `lu(t) = 1 - sin^(2/n)(t)`、
> `lv(t) = 1 - cos^(2/n)(t)`。若误写成 `|lu|^n + |lv|^n = 1`（圆心在顶点），
> 曲线会朝顶点外凸，真机上渲染成**带台阶的凹角缺口**而不是圆角。
> 回归测试 `theCornerIsTangentToBothEdges` 专门守这条约定。
> 完整公式与验算见 [`05-Prism设计语言落地规范.md`](05-Prism设计语言落地规范.md) 第 8 节。

### 3.3 用法

```kotlin
Box(Modifier.clip(PrismShapes.continuous(20.dp))) { … }        // 单角
MaterialTheme.shapes.large                                    // 主题五档已是连续圆角
```

`MaterialTheme.shapes` 已被整体替换为连续圆角：
extraSmall 8dp / small 12dp / medium 16dp / large 20dp / extraLarge 28dp。

---

## 4. 液态玻璃材质

### 4.1 平台差异（重要）

Flutter 有 `BackdropFilter`，可以真正采样背后的像素做模糊；**Android / Compose 没有
公开的背景模糊 API**（`Modifier.blur` 只能模糊自身内容，不是背景）。

因此 FFLite 用**四层组合**还原液态玻璃的观感，而不是逐像素模糊：

1. **半透明着色层** — `surface` 色按 `alpha`（默认 0.72）叠加，透出下方的极光背景；
2. **镜面渐变** — 左上角一团柔和亮区（模拟光源反射）+ 底部轻微压暗（营造厚度）；
3. **渐变描边** — 沿边缘 1dp，受光侧亮、背光侧暗，让面板边界在浅色背景上依然可辨；
4. **柔和投影** — 10dp elevation，黑色半透明，使面板从背景中"浮起"。

面板背后必须有内容才好看，所以应用根节点铺了一层 **`PrismAurora` 极光背景**：
三团随主题色缓慢漂移的径向渐变（18s 往返循环），为玻璃提供可透视的"景色"。

### 4.2 用法

```kotlin
PrismGlassSurface(shape = PrismShapes.continuous(26.dp), alpha = 0.82f) { … }
PrismCard { /* 自带内边距与列布局的玻璃卡片 */ }
```

---

## 5. 与 prism 原作的差异（取舍说明）

| 维度 | prism 原作 | FFLite | 原因 |
|---|---|---|---|
| 渲染栈 | Flutter（自绘） | Compose（Android 原生控件） | 目标平台是 Android |
| 背景模糊 | `BackdropFilter` 真模糊 | 半透明 + 渐变 + 描边 | Compose 无公开背景模糊 API |
| 圆角 | Flutter `ContinuousRectangleBorder` | 自研 `SuperellipseShape` | 跨语言重写 |
| 取色 | Dart HCT | Kotlin 移植 HCT | 保持数值一致（已逐位验证） |
| 配色风格 | 4 种 | 4 种（VIVID/TINTED/SOFT/MONOCHROME） | 一致 |
| 许可证 | GPL-3.0 | 未复制任何 Dart 代码 | 规避 GPL 传染 |

**结论**：FFLite 拿到的是 prism 的**设计语言**（观感、配色逻辑、形状性格、动效节奏），
而不是它的**代码**。所有实现均为 Kotlin/Compose 原创。

---

## 6. 动效

`PrismMotion` 把 prism 的弹簧描述翻译成 Compose 的「阻尼比 + 刚度」表达：

| Token | 参数 | 用途 |
|---|---|---|
| `droplet` | 刚度 165 / 阻尼比 0.8 | 从自身中心生长出来的元素 |
| `press` | 刚度 400 / 阻尼比 0.754 | 按下反馈 |
| `unfold` | 刚度 324 / 阻尼比 0.75 | 面板 / 菜单展开 |
| `bouncy` | 刚度 320 / 低阻尼 | 庆祝性过渡 |
| `fade` / `fadeSlow` / `quick` | 220 / 260 / 120 ms | 淡入淡出 |

导航切换使用 `fadeIn(PrismMotion.fadeSlow)` / `fadeOut(PrismMotion.fade)`；
可点击元素使用 `animateFloatAsState` + `PrismMotion.press` 做按压缩放。

---

## 7. 设置项

「设置 → 配色」提供：

- **配色风格** — 四选一（鲜明 / 染色 / 柔和 / 单色），下方有该风格的一句话说明；
- **种子色** — 8 个预设色板（品牌绿 / 晴空蓝 / 暮光紫 / 赤霞红 / 琥珀橙 / 松石青 /
  桃夭粉 / 石墨灰），或手动输入 `#RRGGBB`；
- **Material You 动态取色** — 开关，Android 12+ 生效。

---

## 8. 代码索引

```
app/src/main/java/com/fflite/app/ui/theme/
├── Theme.kt                     FFLiteTheme：装配 Prism 方案 + Material You + 连续圆角 shapes
├── hct/                         HCT 色彩引擎（8 个文件，Dart 逐行移植）
│   ├── ColorUtils.kt            XYZ / Lab / ARGB 转换 + MathUtils
│   ├── ViewingConditions.kt     sRGB 观察者条件
│   ├── Hct.kt                   HCT ↔ ARGB
│   ├── HctSolver.kt             CAM16 求解器
│   ├── TonalPalette.kt          色调调色板
│   ├── DynamicColor.kt          语义角色定义
│   ├── DynamicScheme.kt         三种变体
│   └── MaterialDynamicColors.kt 45 个 Material 角色
└── prism/
    ├── PrismColors.kt           四风格配色方案 + 状态色
    ├── PrismShapes.kt           SuperellipseShape 连续圆角
    ├── PrismGlass.kt            液态玻璃材质 + 极光背景
    └── PrismMotion.kt           动效 token
```

配套文档：`docs/05-Prism设计语言落地规范.md`（面向改代码的人，列出可用 API 与改造规则）。

测试：

```
app/src/test/java/com/fflite/app/
├── ui/theme/hct/HctTest.kt       HCT 与 Dart 原版逐位比对
└── ui/theme/prism/PrismShapesTest.kt  超椭圆几何与切线约束
```

---

## 9. 真机效果

以下截图来自真机（realme RMX5200 / Android 17，深色模式 + Material You 动态取色），
原始文件在 [`docs/screenshots/`](screenshots/)。

| 任务中心 | 队列与历史 |
|---|---|
| ![任务中心](screenshots/01-home.png) | ![队列](screenshots/02-queue.png) |

| 预设管理 | 预设选择 |
|---|---|
| ![预设管理](screenshots/03-presets.png) | ![预设选择](screenshots/04-preset-picker.png) |

| 任务详情（已完成） | 设置（含配色） |
|---|---|
| ![任务详情](screenshots/05-task-detail.png) | ![设置](screenshots/06-settings.png) |
