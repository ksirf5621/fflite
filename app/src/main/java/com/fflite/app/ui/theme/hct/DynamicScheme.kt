/*
 * Copyright 2021 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.fflite.app.ui.theme.hct

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The supported scheme variants.
 *
 * Ported from `dynamic_scheme.dart` (material-color-utilities, Apache-2.0).
 */
enum class Variant {
    MONOCHROME,
    TONAL_SPOT,
    CONTENT,
}

/**
 * Holds the tonal palettes for a given source color and variant.
 *
 * Ported from `dynamic_scheme.dart` (material-color-utilities, Apache-2.0).
 */
class DynamicScheme(
    val sourceColorHct: Hct,
    val variant: Variant,
    val isDark: Boolean,
    val primaryPalette: TonalPalette,
    val secondaryPalette: TonalPalette,
    val tertiaryPalette: TonalPalette,
    val neutralPalette: TonalPalette,
    val neutralVariantPalette: TonalPalette,
) {

    val sourceColorArgb: Int = sourceColorHct.toInt()

    val errorPalette: TonalPalette = TonalPalette.of(25.0, 84.0)

    companion object {
        /**
         * The content scheme: the source color drives primary and tertiary palettes.
         */
        @JvmStatic
        fun content(sourceColorHct: Hct, isDark: Boolean): DynamicScheme = DynamicScheme(
            sourceColorHct = sourceColorHct,
            variant = Variant.CONTENT,
            isDark = isDark,
            primaryPalette = TonalPalette.of(
                sourceColorHct.hue,
                sourceColorHct.chroma,
            ),
            secondaryPalette = TonalPalette.of(
                sourceColorHct.hue,
                max(sourceColorHct.chroma - 32.0, sourceColorHct.chroma * 0.5),
            ),
            tertiaryPalette = TonalPalette.fromHct(
                fixIfDisliked(analogue(sourceColorHct)),
            ),
            neutralPalette = TonalPalette.of(
                sourceColorHct.hue,
                sourceColorHct.chroma / 8.0,
            ),
            neutralVariantPalette = TonalPalette.of(
                sourceColorHct.hue,
                (sourceColorHct.chroma / 8.0) + 4.0,
            ),
        )

        /**
         * The tonal spot scheme.
         */
        @JvmStatic
        fun tonalSpot(sourceColorHct: Hct, isDark: Boolean): DynamicScheme = DynamicScheme(
            sourceColorHct = sourceColorHct,
            variant = Variant.TONAL_SPOT,
            isDark = isDark,
            primaryPalette = TonalPalette.of(sourceColorHct.hue, 36.0),
            secondaryPalette = TonalPalette.of(sourceColorHct.hue, 16.0),
            tertiaryPalette = TonalPalette.of(
                MathUtils.sanitizeDegreesDouble(sourceColorHct.hue + 60.0),
                24.0,
            ),
            neutralPalette = TonalPalette.of(sourceColorHct.hue, 6.0),
            neutralVariantPalette = TonalPalette.of(sourceColorHct.hue, 8.0),
        )

        /**
         * The monochrome scheme: every palette is achromatic.
         */
        @JvmStatic
        fun monochrome(sourceColorHct: Hct, isDark: Boolean): DynamicScheme = DynamicScheme(
            sourceColorHct = sourceColorHct,
            variant = Variant.MONOCHROME,
            isDark = isDark,
            primaryPalette = TonalPalette.of(sourceColorHct.hue, 0.0),
            secondaryPalette = TonalPalette.of(sourceColorHct.hue, 0.0),
            tertiaryPalette = TonalPalette.of(sourceColorHct.hue, 0.0),
            neutralPalette = TonalPalette.of(sourceColorHct.hue, 0.0),
            neutralVariantPalette = TonalPalette.of(sourceColorHct.hue, 0.0),
        )
    }
}

/**
 * A dark yellow-green that is not neutral reads as spoiled, so it is lightened.
 */
internal fun fixIfDisliked(hct: Hct): Hct {
    val disliked =
        dartRound(hct.hue) >= 90 &&
            dartRound(hct.hue) <= 111 &&
            dartRound(hct.chroma) > 16 &&
            dartRound(hct.tone) < 65
    return if (disliked) Hct.from(hct.hue, hct.chroma, 70.0) else hct
}

private const val analogueDivisions = 6

/**
 * The first hue a sixth of the way round the wheel from [input], counting by
 * warmth rather than by degrees.
 */
private fun analogue(input: Hct): Hct {
    val hcts = ArrayList<Hct>(361)
    var hue = 0.0
    while (hue <= 360.0) {
        hcts.add(Hct.from(hue, input.chroma, input.tone))
        hue += 1.0
    }
    val temperatures = hcts.map { rawTemperature(it) }
    val inputTemperature = rawTemperature(input)
    val coldest = min(temperatures.reduce { a, b -> min(a, b) }, inputTemperature)
    val warmest = max(temperatures.reduce { a, b -> max(a, b) }, inputTemperature)
    val range = warmest - coldest

    fun relative(hue: Int): Double {
        if (range == 0.0) {
            return 0.5
        }
        return (temperatures[hue] - coldest) / range
    }

    val startHue = dartRound(input.hue)
    var lastTemperature = relative(startHue)
    var total = 0.0
    for (i in 0 until 360) {
        val temperature = relative(MathUtils.sanitizeDegreesInt(startHue + i))
        total += kotlin.math.abs(temperature - lastTemperature)
        lastTemperature = temperature
    }
    val step = total / analogueDivisions

    lastTemperature = relative(startHue)
    var travelled = 0.0
    for (addend in 1..360) {
        val hue = MathUtils.sanitizeDegreesInt(startHue + addend)
        val temperature = relative(hue)
        travelled += kotlin.math.abs(temperature - lastTemperature)
        if (travelled >= step) {
            return hcts[hue]
        }
        lastTemperature = temperature
    }
    return hcts[MathUtils.sanitizeDegreesInt(startHue)]
}

private fun rawTemperature(color: Hct): Double {
    val lab = ColorUtils.labFromArgb(color.toInt())
    val hue = MathUtils.sanitizeDegreesDouble(
        atan2(lab[2], lab[1]) * 180.0 / kotlin.math.PI,
    )
    val chroma = sqrt((lab[1] * lab[1]) + (lab[2] * lab[2]))
    return -0.5 +
        0.02 *
            chroma.pow(1.07) *
            cos(
                MathUtils.sanitizeDegreesDouble(hue - 50.0) * kotlin.math.PI / 180.0,
            )
}
