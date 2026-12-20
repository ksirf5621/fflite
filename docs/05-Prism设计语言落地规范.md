# Prism 设计语言落地规范（FFLite / Compose）

本文件是 FFLite 在 Kotlin + Jetpack Compose 中重新实现 prism 设计语言的**统一规范**。
所有界面改造必须遵守这里列出的规则，避免出现风格不一致。

## 1. 可用的 API（全部已编译通过）

包路径：`com.fflite.app.ui.theme.prism`

| API | 说明 |
|---|---|
| `PrismShapes.continuous(radius: Dp, squareness: Float = 0.6f): CornerBasedShape` | 超椭圆连续圆角（squircle）。可直接替代 `RoundedCornerShape`。 |
| `PrismShapes.continuous(topStart, topEnd, bottomEnd, bottomStart, squareness)` | 四个角半径可分别指定。 |
| `PrismGlassSurface(modifier, shape, tint, alpha, border, content: @Composable BoxScope.() -> Unit)` | 液态玻璃面板（半透明 + 顶部高光 + 渐变描边 + 柔和投影）。 |
| `PrismCard(modifier, shape, contentPadding, content: @Composable ColumnScope.() -> Unit)` | 玻璃卡片，自带内边距与列布局，**卡片首选**。 |
| `PrismAurora(modifier, enabled)` | 极光背景。已在 `MainActivity` 根节点铺好，界面**不要**自己再铺。 |
| `PrismMotion.droplet / press / unfold / bouncy / fade / fadeSlow / quick` | 动效 token，见第 5 节。 |
| `LocalPrismScheme.current` | `PrismScheme`，含 `success/onSuccess/successContainer/onSuccessContainer`、`warning/...`、`destructive/...` 等状态色。 |
| `ColorStyle` | `VIVID` / `TINTED` / `SOFT` / `MONOCHROME` 四种配色风格。 |

`MaterialTheme.shapes` 已被替换为连续圆角（`Theme.kt` 的 `AppShapes`）：
extraSmall 8dp / small 12dp / medium 16dp / large 20dp / extraLarge 28dp。

## 2. 形状规则

- **禁止**在新代码里写 `RoundedCornerShape(...)`。
- 卡片类容器用 `PrismShapes.continuous(20.dp)` ~ `continuous(24.dp)`。
- 图标底板 / 小方块用 `PrismShapes.continuous(12.dp)` ~ `continuous(16.dp)`。
- 药丸（badge、进度条、圆形按钮）保持 `CircleShape`。
- 保留 `MaterialTheme.shapes.large` / `.extraLarge` 也可，它们已经是连续圆角。

## 3. 颜色规则

- **禁止**硬编码颜色字面量（`0xFFxxxxxx`、`Color.Red` 等），一律走 `MaterialTheme.colorScheme` 或 `LocalPrismScheme.current`。
- 成功 / 警告 / 危险状态用 `LocalPrismScheme.current`：
  - 成功：`success` / `onSuccess` / `successContainer` / `onSuccessContainer`
  - 警告：`warning` / `onWarning` / `warningContainer` / `onWarningContainer`
  - 危险：`destructive` / `onDestructive` / `destructiveContainer` / `onDestructiveContainer`
- 普通卡片底色用 `MaterialTheme.colorScheme.surfaceContainerLow`，描边用
  `MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)`。
- 强调主色块用 `MaterialTheme.colorScheme.primary` + `onPrimary`。

## 4. 容器改造规则

- **Scaffold 的 `containerColor` 与 `TopAppBar` 的 `containerColor` 必须设为 `Color.Transparent`**，
  让根节点的 `PrismAurora` 透出来。（MainActivity 已经铺好极光背景。）
- 承载分组内容的 `Surface` 卡片 → 换成 `PrismCard`。
- 单独的强调块（如首页「选择媒体」大按钮）保留 `Surface`，但把 `shape` 改成
  `PrismShapes.continuous(24.dp)`。
- 一次性的小 Surface（如状态徽章、进度条轨道）保持 `Surface`，只改 `shape` 为 `CircleShape` 或连续圆角。

## 5. 动效规则

- 按下反馈：`Modifier.animateFloatAsState` + `PrismMotion.press`（dampingRatio 0.754 / stiffness 400），
  或直接用 `PrismMotion.press` 作为 `animate*AsState` 的 `animationSpec`。
- 展开 / 出现：`PrismMotion.unfold`（dampingRatio 0.75 / stiffness 324）。
- 生长类：`PrismMotion.droplet`（dampingRatio 0.8 / stiffness 165）。
- 淡入淡出：`PrismMotion.fade` / `fadeSlow` / `quick`。
- 导航切换：NavHost 的 `enterTransition` / `exitTransition` 用 `fadeIn(PrismMotion.fade)` 等。

## 6. 改造范围

每个界面需要完成：

1. 所有 `Surface` 卡片按第 4 节规则改造（顶层分组卡片用 `PrismCard`）。
2. 所有 `RoundedCornerShape` 按第 2 节规则替换为 `PrismShapes.continuous`。
3. 状态色按第 3 节规则改用 `LocalPrismScheme.current`。
4. 给主要可点击元素加 `PrismMotion.press` 的按压缩放反馈（尤其是首页大按钮、任务卡片、底部导航项）。
5. 保持原有的文案、交互逻辑、参数传递**完全不变**——这是纯视觉改造，不改业务。

## 7. 编译与自检

```bash
cd /home/ksirf/Documents/deepseek-harness/default-workspace/fflite
export ANDROID_HOME="$HOME/tools/android-sdk"
export JAVA_HOME="$HOME/tools/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:compileDebugKotlin --offline -q
# 单元测试（HCT 保真度 + 超椭圆几何）
./gradlew :app:testDebugUnitTest --offline --no-configuration-cache
```

无输出即为编译通过。注意 Kotlin 2.0.21：
- 没有顶层 `kotlin.math.pow(x, y)`，用 `x.pow(y)`；
- 没有 `Double.abs()`，用 `kotlin.math.abs(x)`；
- material3 1.3.1 的 `ColorScheme.copy()` **没有** `primaryFixed` / `secondaryFixed` / `tertiaryFixed` 系列参数。

> 并行改代码时**必须**加 `--no-configuration-cache`，否则多个 Gradle 进程会争抢
> configuration cache 锁，报 `Timeout waiting to lock Configuration Cache`。

## 8. 超椭圆圆角的坐标约定（改 `PrismShapes` 前必读）

`SuperellipseShape` 把一个角画在「角盒」里：角盒是从矩形顶点沿两条边各延伸
一个半径的方形区域。约定如下——**改代码前务必理解，改错会渲染成凹角缺口**：

- `lu` = 沿第一条边、从顶点量起的距离（归一化 0..1）；
- `lv` = 沿第二条边、从顶点量起的距离（归一化 0..1）；
- 顶点本身是 `lu = lv = 0`，角盒的对角是 `lu = lv = 1`。

超椭圆的**圆心在角盒的对角**（即 `lu = lv = 1`），所以角上的曲线方程是

```
(1 - lu)^n + (1 - lv)^n = 1
```

参数化为 `lu(t) = 1 - sin^(2/n)(t)`、`lv(t) = 1 - cos^(2/n)(t)`（`t` 从 0 到 `PI/2`），
曲线从第一条边上的 `(1, 0)` 出发，落在第二条边上的 `(0, 1)`，并在两端与边相切。

每角用**两段三次贝塞尔**逼近，控制点距离由 `cornerControl(n)` 闭式解出：

| 量 | 公式 |
|---|---|
| 对角点 | `d = 1 - 2^(-1/n)` |
| 半段中点横/纵偏移 | `mx = 1 - sin(PI/8)^(2/n)`、`my = 1 - cos(PI/8)^(2/n)` |
| 中段切线距离 | `k2 = (4d - 8my) / 3` |
| 端点切线距离 | `k1 = (4 + 8d - 8(mx + my)) / 3` |

`n = 2` 时 `k1 = k2 = 0.26521648 = 4/3 · tan(PI/16)`，即经典 45° 圆弧的最优
三次贝塞尔 kappa，可用来验算实现是否正确。

**回归测试**：`app/src/test/java/com/fflite/app/ui/theme/prism/PrismShapesTest.kt`

- `theCornerIsTangentToBothEdges`——断言四个象限映射后 P0/P1 落在第一条边上、
  Q2/Q3 落在第二条边上（这一条能直接抓出坐标约定写反的 bug）；
- `circularCornerReproducesTheClassicArcKappa`——n=2 时 kappa 与对角点；
- `bezierFollowsTheSuperellipse` / `circularCornerIsAlmostExact`——曲线与理想超椭圆的偏差；
- `theMappedCurveStaysInsideItsCornerBox`——控制点不越界、不会自交。

HCT 引擎的保真度由 `app/src/test/java/com/fflite/app/ui/theme/hct/HctTest.kt` 保证
（与 Dart 原版逐位比对，量化到 sRGB 色域外允许的误差）。
