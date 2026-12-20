package com.fflite.app.ui.theme.prism

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.fflite.app.domain.ColorStyle
import com.fflite.app.ui.theme.hct.DynamicColor
import com.fflite.app.ui.theme.hct.DynamicScheme
import com.fflite.app.ui.theme.hct.Hct
import com.fflite.app.ui.theme.hct.MaterialDynamicColors
import com.fflite.app.ui.theme.hct.TonalPalette
import kotlin.math.min

/*
 * Prism 配色层。
 *
 * 色板计算基于 material-color-utilities 的 HCT 算法（Apache-2.0，见 ui/theme/hct/），
 * 「风格」层的取舍（种子色强调、纸面中性色、同色系染色、状态色）是本项目自己的设计实现。
 */

/** 主色容器允许的最大彩度，避免大面积容器颜色过于艳俗。 */
private const val PRIMARY_CONTAINER_CHROMA_CAP = 48.0

/** 纸面中性色的彩度上限：浅色 1.5 / 深色 3.0，接近纯灰但保留一点色温。 */
private const val PAPER_CHROMA_LIGHT = 1.5
private const val PAPER_CHROMA_DARK = 3.0

/** 「染色」风格把种子色彩度按 1/6 折算后注入中性色。 */
private const val TINT_DIVISOR = 6.0
private const val TINT_CHROMA_CAP = 10.0

/** 深色主题下正文使用更亮的 97 色调，保证暗背景上的可读性。 */
private const val DARK_ON_SURFACE_TONE = 97.0

/** 强调色（种子色）在浅色背景下的明度夹取范围。 */
private const val ACCENT_LIGHT_MIN = 35.0
private const val ACCENT_LIGHT_MAX = 60.0

/** 强调色在深色背景下的明度夹取范围，以及整体提亮幅度。 */
private const val ACCENT_DARK_MIN = 50.0
private const val ACCENT_DARK_MAX = 75.0
private const val ACCENT_DARK_LIFT = 3.0

/** 状态色容器的彩度上限。 */
private const val STATUS_CONTAINER_CHROMA_CAP = 16.0

private val SuccessSeed = Hct.fromInt(0xFF34C759.toInt())
private val WarningSeed = Hct.fromInt(0xFFFF8D28.toInt())
private val SoftSuccessSeed = Hct.fromInt(0xFF4CAF50.toInt())
private val SoftWarningSeed = Hct.fromInt(0xFFFF9800.toInt())

/**
 * Prism 配色结果：标准 Material 3 [ColorScheme] 加上 Prism 特有的状态色。
 */
data class PrismScheme(
    val colorScheme: ColorScheme,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val destructive: Color,
    val onDestructive: Color,
    val destructiveContainer: Color,
    val onDestructiveContainer: Color,
) {
    val isDark: Boolean get() = colorScheme.surface.luminance() < 0.5f

    companion object {
        val Fallback: PrismScheme = prismScheme(0xFF0E9F6E.toInt(), false, ColorStyle.VIVID)
    }
}

/**
 * 按 Prism 的四种风格生成完整配色。
 *
 * @param seedColor 种子色（ARGB）
 * @param dark 是否深色模式
 * @param style 配色风格
 */
fun prismScheme(seedColor: Int, dark: Boolean, style: ColorStyle): PrismScheme {
    val source = Hct.fromInt(seedColor)
    val scheme = when (style) {
        ColorStyle.VIVID, ColorStyle.TINTED -> DynamicScheme.content(source, dark)
        ColorStyle.SOFT -> DynamicScheme.tonalSpot(source, dark)
        ColorStyle.MONOCHROME -> DynamicScheme.monochrome(source, dark)
    }

    val usesAccent = style == ColorStyle.VIVID || style == ColorStyle.TINTED
    val tintChroma = if (style == ColorStyle.TINTED) {
        min(source.chroma / TINT_DIVISOR, TINT_CHROMA_CAP)
    } else {
        null
    }
    val paperChroma = if (dark) PAPER_CHROMA_DARK else PAPER_CHROMA_LIGHT
    val neutralHue = scheme.neutralPalette.hue

    fun neutral(role: DynamicColor, toneOverride: Double? = null): Int {
        val hct = role.getHct(scheme)
        val chroma = tintChroma ?: min(hct.chroma, paperChroma)
        val tone = toneOverride ?: hct.tone
        return Hct.from(hct.hue, chroma, tone).toInt()
    }

    val accent = if (usesAccent) accentColor(source, dark) else null

    val primaryArgb = accent?.toInt() ?: MaterialDynamicColors.primary.getArgb(scheme)
    val onPrimaryArgb = accent?.let { onAccentColor(it) }
        ?: MaterialDynamicColors.onPrimary.getArgb(scheme)

    val containerPalette = TonalPalette.of(
        scheme.primaryPalette.hue,
        min(scheme.primaryPalette.chroma, PRIMARY_CONTAINER_CHROMA_CAP),
    )
    val primaryContainerArgb = containerPalette.get(if (dark) 30 else 90)
    val onPrimaryContainerArgb = containerPalette.get(if (dark) 90 else 30)

    val surfaceArgb = neutral(MaterialDynamicColors.surface)
    val onSurfaceArgb = neutral(
        MaterialDynamicColors.onSurface,
        toneOverride = if (dark) DARK_ON_SURFACE_TONE else null,
    )
    // Material 3 的 surfaceVariant 来自 neutralVariant 色板：浅色 tone 90 / 深色 tone 30。
    val surfaceVariantArgb = TonalPalette.of(
        scheme.neutralVariantPalette.hue,
        scheme.neutralVariantPalette.chroma,
    ).get(if (dark) 30 else 90)
    val onSurfaceVariantArgb = neutral(MaterialDynamicColors.onSurfaceVariant)
    val outlineArgb = neutral(MaterialDynamicColors.outline)
    val outlineVariantArgb = neutral(MaterialDynamicColors.outlineVariant)

    // 深色模式下的容器层级整体抬亮，模拟 Prism 的「卡片 / 区块 / 凹陷」三层。
    val lowTone = if (dark) 12.0 else null
    val containerTone = if (dark) 15.0 else null
    val highTone = if (dark) 21.0 else null
    val highestTone = if (dark) 27.0 else null

    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colorScheme = base.copy(
        primary = Color(primaryArgb),
        onPrimary = Color(onPrimaryArgb),
        primaryContainer = Color(primaryContainerArgb),
        onPrimaryContainer = Color(onPrimaryContainerArgb),
        inversePrimary = Color(MaterialDynamicColors.inversePrimary.getArgb(scheme)),
        secondary = Color(MaterialDynamicColors.secondary.getArgb(scheme)),
        onSecondary = Color(MaterialDynamicColors.onSecondary.getArgb(scheme)),
        secondaryContainer = Color(MaterialDynamicColors.secondaryContainer.getArgb(scheme)),
        onSecondaryContainer = Color(MaterialDynamicColors.onSecondaryContainer.getArgb(scheme)),
        tertiary = Color(MaterialDynamicColors.tertiary.getArgb(scheme)),
        onTertiary = Color(MaterialDynamicColors.onTertiary.getArgb(scheme)),
        tertiaryContainer = Color(MaterialDynamicColors.tertiaryContainer.getArgb(scheme)),
        onTertiaryContainer = Color(MaterialDynamicColors.onTertiaryContainer.getArgb(scheme)),
        background = Color(surfaceArgb),
        onBackground = Color(onSurfaceArgb),
        surface = Color(surfaceArgb),
        onSurface = Color(onSurfaceArgb),
        surfaceVariant = Color(surfaceVariantArgb),
        onSurfaceVariant = Color(onSurfaceVariantArgb),
        surfaceTint = Color(primaryArgb),
        inverseSurface = Color(MaterialDynamicColors.inverseSurface.getArgb(scheme)),
        inverseOnSurface = Color(MaterialDynamicColors.inverseOnSurface.getArgb(scheme)),
        error = Color(MaterialDynamicColors.error.getArgb(scheme)),
        onError = Color(MaterialDynamicColors.onError.getArgb(scheme)),
        errorContainer = Color(MaterialDynamicColors.errorContainer.getArgb(scheme)),
        onErrorContainer = Color(MaterialDynamicColors.onErrorContainer.getArgb(scheme)),
        outline = Color(outlineArgb),
        outlineVariant = Color(outlineVariantArgb),
        scrim = Color(MaterialDynamicColors.scrim.getArgb(scheme)),
        surfaceBright = Color(neutral(MaterialDynamicColors.surfaceBright)),
        surfaceDim = Color(neutral(MaterialDynamicColors.surfaceDim)),
        surfaceContainer = Color(neutral(MaterialDynamicColors.surfaceContainer, containerTone)),
        surfaceContainerHigh = Color(neutral(MaterialDynamicColors.surfaceContainerHigh, highTone)),
        surfaceContainerHighest = Color(
            neutral(MaterialDynamicColors.surfaceContainerHighest, highestTone),
        ),
        surfaceContainerLow = Color(neutral(MaterialDynamicColors.surfaceContainerLow, lowTone)),
        surfaceContainerLowest = Color(neutral(MaterialDynamicColors.surfaceContainerLowest)),
    )

    val success = statusAccent(SuccessSeed, accent != null, dark)
    val warning = statusAccent(WarningSeed, accent != null, dark)
    val softSuccess = statusAccent(SoftSuccessSeed, false, dark)
    val softWarning = statusAccent(SoftWarningSeed, false, dark)

    val successArgb = if (usesAccent) success else softSuccess
    val warningArgb = if (usesAccent) warning else softWarning
    val successHct = Hct.fromInt(successArgb)
    val warningHct = Hct.fromInt(warningArgb)

    val successPalette = TonalPalette.of(
        successHct.hue,
        min(successHct.chroma, STATUS_CONTAINER_CHROMA_CAP),
    )
    val warningPalette = TonalPalette.of(
        warningHct.hue,
        min(warningHct.chroma, STATUS_CONTAINER_CHROMA_CAP),
    )

    val destructiveArgb = if (dark) 0xFFFF4245.toInt() else 0xFFFF383C.toInt()

    return PrismScheme(
        colorScheme = colorScheme,
        success = Color(successArgb),
        onSuccess = Color(onStatusAccent(successHct)),
        successContainer = Color(successPalette.get(if (dark) 30 else 90)),
        onSuccessContainer = Color(successPalette.get(if (dark) 90 else 30)),
        warning = Color(warningArgb),
        onWarning = Color(onStatusAccent(warningHct)),
        warningContainer = Color(warningPalette.get(if (dark) 30 else 90)),
        onWarningContainer = Color(warningPalette.get(if (dark) 90 else 30)),
        destructive = Color(destructiveArgb),
        onDestructive = Color(0xFFFFFFFF),
        destructiveContainer = Color(0xFFFFDAD6),
        onDestructiveContainer = Color(0xFF410002),
    )
}

/**
 * 强调色：把种子色的明度夹取到适合作为「主按钮」的区间，深色下整体提亮 3 档。
 */
private fun accentColor(source: Hct, dark: Boolean): Hct {
    val tone = if (dark) {
        (source.tone + ACCENT_DARK_LIFT).coerceIn(ACCENT_DARK_MIN, ACCENT_DARK_MAX)
    } else {
        source.tone.coerceIn(ACCENT_LIGHT_MIN, ACCENT_LIGHT_MAX)
    }
    return Hct.from(source.hue, source.chroma, tone)
}

/** 强调色上的前景色：背景够暗用纯白，够亮用近黑。 */
private fun onAccentColor(accent: Hct): Int =
    if (accent.tone <= 60.0) 0xFFFFFFFF.toInt() else Hct.from(accent.hue, accent.chroma, 10.0).toInt()

/**
 * 状态色：有强调色时沿用「鲜艳」状态色，否则退回低彩度的稳态状态色。
 */
private fun statusAccent(
    seed: Hct,
    vivid: Boolean,
    dark: Boolean,
): Int {
    if (vivid) {
        val toned = accentColor(seed, dark)
        return toned.toInt()
    }
    val palette = TonalPalette.of(seed.hue, seed.chroma)
    return palette.get(if (dark) 80 else 40)
}

private fun onStatusAccent(color: Hct): Int =
    if (color.tone <= 60.0) 0xFFFFFFFF.toInt() else Hct.from(color.hue, color.chroma, 20.0).toInt()
