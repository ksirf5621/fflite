package com.fflite.app.ui.theme.prism

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Prism 液态玻璃材质。
 *
 * Android 没有 Flutter 的 BackdropFilter，Compose 也不提供公开的「背景模糊」API，
 * 因此这里用可落地的组合还原液态玻璃的观感：
 *   1. 半透明着色层（把下方的极光背景透出来）；
 *   2. 顶部高光 + 底部收暗的镜面渐变；
 *   3. 沿边缘的渐变描边（受光侧更亮）；
 *   4. 柔和的投影，让面板从背景里「浮起来」。
 * 背景本身由 [PrismAurora] 绘制柔和的色块，玻璃透过去就有了内容可看。
 */

/** 玻璃面板的默认描边宽度。 */
private val GlassStrokeWidth = 1.dp

/** 玻璃面板的投影高度。 */
private val GlassElevation = 10.dp

/**
 * Prism 玻璃卡片：内容区通用的「浮起面板」。
 *
 * 与 [PrismGlassSurface] 的区别是它自带内边距与列布局，
 * 绝大多数卡片场景直接用它即可。
 *
 * @param modifier 布局修饰
 * @param shape 外形，默认连续圆角
 * @param contentPadding 卡片内边距
 * @param content 内容
 */
@Composable
fun PrismCard(
    modifier: Modifier = Modifier,
    shape: Shape = PrismShapes.continuous(22.dp),
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    PrismGlassSurface(
        modifier = modifier,
        shape = shape,
        alpha = 0.72f,
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/**
 * 液态玻璃表面。
 *
 * @param modifier 布局修饰
 * @param shape 外形，默认使用连续圆角的中等尺寸
 * @param tint 玻璃的着色色，默认取当前主题的 surface
 * @param alpha 玻璃的不透明度，0~1
 * @param border 是否绘制渐变描边
 * @param content 内容
 */
@Composable
fun PrismGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = PrismShapes.continuous(24.dp),
    tint: Color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    alpha: Float = 0.72f,
    border: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val topLight = scheme.onSurface.copy(alpha = if (scheme.surface.luminance() > 0.5f) 0.55f else 0.32f)
    val bottomShade = scheme.onSurface.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .shadow(
                elevation = GlassElevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    0f to tint.copy(alpha = alpha),
                    0.55f to tint.copy(alpha = alpha * 0.94f),
                    1f to tint.copy(alpha = alpha * 0.99f),
                ),
                shape = shape,
            )
            .drawBehind {
                // 镜面高光：左上角一小片柔和的亮区，模拟光源反射。
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(topLight.copy(alpha = topLight.alpha * 0.35f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.02f),
                        radius = size.maxDimension * 0.9f,
                    ),
                )
                // 底部轻微压暗，让面板有厚度。
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.75f to Color.Transparent,
                        1f to bottomShade,
                    ),
                )
            }
            .then(
                if (border) {
                    Modifier.border(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                topLight.copy(alpha = 0.55f),
                                topLight.copy(alpha = 0.12f),
                                bottomShade,
                            ),
                        ),
                        width = GlassStrokeWidth,
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

/**
 * 极光背景：在主题色的基础上铺一层缓慢流动的柔和色块，作为玻璃面板的背景内容。
 *
 * @param modifier 布局修饰
 * @param enabled 是否绘制（关闭时只留纯色背景）
 */
@Composable
fun PrismAurora(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val base = scheme.background
    if (!enabled) {
        Box(modifier.fillMaxSize().background(base))
        return
    }

    val transition = rememberInfiniteTransition(label = "prism-aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "prism-aurora-drift",
    )

    val primary = scheme.primary
    val tertiary = scheme.tertiary
    val secondary = scheme.secondary
    val dark = scheme.surface.luminance() < 0.5f
    val strength = if (dark) 0.30f else 0.22f

    Box(
        modifier
            .fillMaxSize()
            .background(base)
            .drawBehind {
                drawAuroraBlob(
                    color = primary,
                    strength = strength,
                    center = Offset(
                        size.width * (0.18f + 0.12f * drift),
                        size.height * (0.10f + 0.06f * drift),
                    ),
                    radius = size.maxDimension * 0.75f,
                )
                drawAuroraBlob(
                    color = tertiary,
                    strength = strength * 0.85f,
                    center = Offset(
                        size.width * (0.86f - 0.10f * drift),
                        size.height * (0.28f - 0.05f * drift),
                    ),
                    radius = size.maxDimension * 0.68f,
                )
                drawAuroraBlob(
                    color = secondary,
                    strength = strength * 0.7f,
                    center = Offset(
                        size.width * (0.50f + 0.08f * drift),
                        size.height * (0.92f - 0.04f * drift),
                    ),
                    radius = size.maxDimension * 0.80f,
                )
            },
    )
}

private fun DrawScope.drawAuroraBlob(
    color: Color,
    strength: Float,
    center: Offset,
    radius: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = strength), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
