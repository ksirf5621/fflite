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

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * HCT (Hue, Chroma, Tone) color, ported verbatim from `hct.dart`
 * (material-color-utilities, Copyright 2021 Google LLC, Apache License 2.0).
 *
 * Instances are always created through [fromInt] or [from]; the underlying
 * ARGB value is the single source of truth and [tone] is derived from it.
 */
class Hct private constructor(
    private val argb: Int,
    val hue: Double,
    val chroma: Double
) {

    /** The perceptual lightness (L*) of this color. */
    val tone: Double = ColorUtils.lstarFromArgb(argb)

    /** The ARGB representation of this color. */
    fun toInt(): Int = argb

    companion object {

        /** Creates an [Hct] from an ARGB color. */
        @JvmStatic
        fun fromInt(argb: Int): Hct {
            val hueAndChroma = hueAndChroma(argb)
            return Hct(argb, hueAndChroma.first, hueAndChroma.second)
        }

        /** Creates an [Hct] from hue, chroma and tone. */
        @JvmStatic
        fun from(hue: Double, chroma: Double, tone: Double): Hct {
            return fromInt(HctSolver.solveToInt(hue, chroma, tone))
        }
    }
}

/** The hue and chroma of an ARGB color. */
private class HueAndChroma(val first: Double, val second: Double)

/**
 * Computes the hue and chroma of the given ARGB color.
 *
 * Ported from the top level `_hueAndChroma` function in `hct.dart`.
 */
private fun hueAndChroma(argb: Int): HueAndChroma {
    val viewingConditions = ViewingConditions.sRgb
    val xyz = ColorUtils.xyzFromArgb(argb)
    val x = xyz[0]
    val y = xyz[1]
    val z = xyz[2]

    val rC = 0.401288 * x + 0.650173 * y - 0.051461 * z
    val gC = -0.250268 * x + 1.204414 * y + 0.045854 * z
    val bC = -0.002079 * x + 0.048952 * y + 0.953127 * z

    val rD = viewingConditions.rgbD[0] * rC
    val gD = viewingConditions.rgbD[1] * gC
    val bD = viewingConditions.rgbD[2] * bC

    val rAF = (viewingConditions.fl * abs(rD) / 100.0).pow(0.42)
    val gAF = (viewingConditions.fl * abs(gD) / 100.0).pow(0.42)
    val bAF = (viewingConditions.fl * abs(bD) / 100.0).pow(0.42)
    val rA = MathUtils.signum(rD) * 400.0 * rAF / (rAF + 27.13)
    val gA = MathUtils.signum(gD) * 400.0 * gAF / (gAF + 27.13)
    val bA = MathUtils.signum(bD) * 400.0 * bAF / (bAF + 27.13)

    val a = (11.0 * rA + -12.0 * gA + bA) / 11.0
    val b = (rA + gA - 2.0 * bA) / 9.0
    val u = (20.0 * rA + 20.0 * gA + 21.0 * bA) / 20.0
    val p2 = (40.0 * rA + 20.0 * gA + bA) / 20.0

    val atanDegrees = atan2(b, a) * 180.0 / PI
    val hue = if (atanDegrees < 0) {
        atanDegrees + 360.0
    } else if (atanDegrees >= 360) {
        atanDegrees - 360
    } else {
        atanDegrees
    }

    val ac = p2 * viewingConditions.nbb
    val j = 100.0 * (ac / viewingConditions.aw).pow(viewingConditions.c * viewingConditions.z)

    val huePrime = if (hue < 20.14) hue + 360 else hue
    val eHue = (1.0 / 4.0) * (cos(huePrime * PI / 180.0 + 2.0) + 3.8)
    val p1 = 50000.0 / 13.0 * eHue * viewingConditions.nC * viewingConditions.ncb
    val t = p1 * sqrt(a * a + b * b) / (u + 0.305)
    val alpha = t.pow(0.9) *
        (1.64 - 0.29.pow(viewingConditions.backgroundYTowhitePointY)).pow(0.73)
    return HueAndChroma(hue, alpha * sqrt(j / 100.0))
}
