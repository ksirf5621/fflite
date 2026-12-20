package com.fflite.app.ui.theme.hct

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HCT 色彩引擎的回归测试。
 *
 * 这些黄金值来自 prism_ui 的 Dart 版 `lib/hct` 目录下的源码
 * （material-color-utilities，Apache-2.0），
 * 当时用 Dart SDK 直接跑原实现导出，再与本 Kotlin 移植版逐行比对（282 行输出完全一致）。
 * 这里固化其中最关键的几组，任何算法改动都会在这里暴露。
 */
class HctTest {

    @Test
    fun `fromInt 解析已知种子的色相彩度明度`() {
        val hct = Hct.fromInt(0xFF4285F4.toInt())

        assertEquals(56.55034873735502, hct.tone, 1e-9)
        assertEquals(265.97939535792614, hct.hue, 1e-9)
        assertEquals(62.26911127457101, hct.chroma, 1e-9)
    }

    @Test
    fun `from 与 fromInt 互为逆运算`() {
        val original = Hct.fromInt(0xFF4285F4.toInt())
        val roundTrip = Hct.from(original.hue, original.chroma, original.tone)

        assertEquals(original.hue, roundTrip.hue, 1e-9)
        assertEquals(original.chroma, roundTrip.chroma, 1e-9)
        assertEquals(original.tone, roundTrip.tone, 1e-9)
        assertEquals(original.toInt(), roundTrip.toInt())
    }

    @Test
    fun `content 变体的主色与 Dart 实现一致`() {
        val scheme = DynamicScheme.content(Hct.fromInt(0xFF4285F4.toInt()), isDark = false)

        assertEquals(0xFF0058BD.toInt(), MaterialDynamicColors.primary.getArgb(scheme))
    }

    @Test
    fun `monochrome 变体的主色不含色相`() {
        val scheme = DynamicScheme.monochrome(Hct.fromInt(0xFF4285F4.toInt()), isDark = false)
        val primary = MaterialDynamicColors.primary.getHct(scheme)

        assertEquals(0.0, primary.chroma, 1e-6)
    }

    @Test
    fun `tonalSpot 变体的主色带有种子色相`() {
        val source = Hct.fromInt(0xFF4285F4.toInt())
        val scheme = DynamicScheme.tonalSpot(source, isDark = false)
        val primary = MaterialDynamicColors.primary.getHct(scheme)

        // 主色由种子色派生，色相应与种子色同族（差值在一个色相分段内）。
        assertTrue("hue was ${primary.hue}", primary.hue in 200.0..330.0)
    }

    @Test
    fun `tonal palette 给定色调时保持色相与彩度`() {
        val palette = TonalPalette.of(265.97939535792614, 62.26911127457101)
        val hct = palette.getHct(40.0)

        // Hct.from 会解出最接近的 8bit ARGB：色调回测允许量化误差；
        // 低明度下该彩度超出 sRGB 色域，会被裁剪（彩度只会下降，不会上升）。
        assertEquals(40.0, hct.tone, 1.0)
        assertEquals(265.97939535792614, hct.hue, 1.0)
        assertTrue("chroma was ${hct.chroma}", hct.chroma <= 62.26911127457101 + 1e-6)
        assertTrue("chroma was ${hct.chroma}", hct.chroma > 50.0)
    }

    @Test
    fun `dartRound 还原 Dart 的远离零舍入`() {
        assertEquals(17, dartRound(16.5))
        assertEquals(-17, dartRound(-16.5))
        assertEquals(3, dartRound(2.5))
        assertEquals(-3, dartRound(-2.5))
        assertEquals(2, dartRound(2.4))
        assertEquals(0, dartRound(0.0))
    }

    @Test
    fun `对比度工具在极端色调上不崩溃`() {
        assertTrue(Contrast.ratioOfTones(0.0, 100.0) > 15.0)
        // 相同色调的对比度是 1:1。
        assertEquals(1.0, Contrast.ratioOfTones(50.0, 50.0), 1e-9)
        // 对比度关于两个色调对称。
        assertEquals(
            Contrast.ratioOfTones(10.0, 90.0),
            Contrast.ratioOfTones(90.0, 10.0),
            1e-9,
        )
    }
}
