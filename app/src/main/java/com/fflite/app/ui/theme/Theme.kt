package com.fflite.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fflite.app.domain.ColorStyle
import com.fflite.app.domain.ThemeMode
import com.fflite.app.ui.theme.prism.PrismScheme
import com.fflite.app.ui.theme.prism.PrismShapes
import com.fflite.app.ui.theme.prism.prismScheme

/**
 * Prism 配色方案，组件可以通过它取到成功 / 警告等状态色。
 *
 * Material You 模式下同样提供一份方案，保证组件代码不必关心当前用的是哪套配色。
 */
val LocalPrismScheme = staticCompositionLocalOf { PrismScheme.Fallback }

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

/**
 * 连续圆角（squircle）形状集：把 Material 的五档圆角换成超椭圆连续圆角。
 */
private val AppShapes = Shapes(
    extraSmall = PrismShapes.continuous(8.dp),
    small = PrismShapes.continuous(12.dp),
    medium = PrismShapes.continuous(16.dp),
    large = PrismShapes.continuous(20.dp),
    extraLarge = PrismShapes.continuous(28.dp)
)

@Composable
fun FFLiteTheme(
    themeMode: ThemeMode,
    colorStyle: ColorStyle = ColorStyle.VIVID,
    seedColor: Int = 0xFF0E9F6E.toInt(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val prism = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Material You：跟随系统壁纸取色，保留 Prism 的形状与材质。
        val dynamic: ColorScheme =
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        prismScheme(seedColor, dark, colorStyle).copy(colorScheme = dynamic)
    } else {
        prismScheme(seedColor, dark, colorStyle)
    }

    CompositionLocalProvider(LocalPrismScheme provides prism) {
        MaterialTheme(
            colorScheme = prism.colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
