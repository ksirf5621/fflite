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

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Viewing conditions, ported verbatim from `viewing_conditions.dart`
 * (material-color-utilities, Copyright 2021 Google LLC, Apache License 2.0).
 *
 * Only the sRGB viewing conditions exist in the Dart source, so only
 * [sRgb] is exposed here.
 */
class ViewingConditions private constructor(
    val backgroundYTowhitePointY: Double,
    val aw: Double,
    val nbb: Double,
    val ncb: Double,
    val c: Double,
    val nC: Double,
    val rgbD: DoubleArray,
    val fl: Double,
    val fLRoot: Double,
    val z: Double
) {

    companion object {

        /** The standard sRGB viewing conditions. */
        val sRgb: ViewingConditions = make()

        private fun make(): ViewingConditions {
            val whitePoint = ColorUtils.whitePointD65()
            val adaptingLuminance = 200.0 / Math.PI * ColorUtils.yFromLstar(50.0) / 100.0
            val backgroundLstar = 50.0
            val surround = 2.0
            val xyz = whitePoint
            val rW = xyz[0] * 0.401288 + xyz[1] * 0.650173 + xyz[2] * -0.051461
            val gW = xyz[0] * -0.250268 + xyz[1] * 1.204414 + xyz[2] * 0.045854
            val bW = xyz[0] * -0.002079 + xyz[1] * 0.048952 + xyz[2] * 0.953127

            val f = 0.8 + (surround / 10.0)
            val c = if (f >= 0.9) {
                MathUtils.lerp(0.59, 0.69, (f - 0.9) * 10.0)
            } else {
                MathUtils.lerp(0.525, 0.59, (f - 0.8) * 10.0)
            }
            var d = f * (1.0 - ((1.0 / 3.6) * exp((-adaptingLuminance - 42.0) / 92.0)))
            d = if (d > 1.0) {
                1.0
            } else if (d < 0.0) {
                0.0
            } else {
                d
            }
            val nc = f

            val rgbD = doubleArrayOf(
                d * (100.0 / rW) + 1.0 - d,
                d * (100.0 / gW) + 1.0 - d,
                d * (100.0 / bW) + 1.0 - d
            )

            val k = 1.0 / (5.0 * adaptingLuminance + 1.0)
            val k4 = k * k * k * k
            val k4F = 1.0 - k4

            val fl = (k4 * adaptingLuminance) +
                (0.1 * k4F * k4F * (5.0 * adaptingLuminance).pow(1.0 / 3.0))
            val n = ColorUtils.yFromLstar(backgroundLstar) / whitePoint[1]

            val z = 1.48 + sqrt(n)

            val nbb = 0.725 / n.pow(0.2)
            val ncb = nbb

            val rgbAFactors = doubleArrayOf(
                (fl * rgbD[0] * rW / 100.0).pow(0.42),
                (fl * rgbD[1] * gW / 100.0).pow(0.42),
                (fl * rgbD[2] * bW / 100.0).pow(0.42)
            )

            val rgbA = doubleArrayOf(
                (400.0 * rgbAFactors[0]) / (rgbAFactors[0] + 27.13),
                (400.0 * rgbAFactors[1]) / (rgbAFactors[1] + 27.13),
                (400.0 * rgbAFactors[2]) / (rgbAFactors[2] + 27.13)
            )

            val aw = (40.0 * rgbA[0] + 20.0 * rgbA[1] + rgbA[2]) / 20.0 * nbb

            return ViewingConditions(
                backgroundYTowhitePointY = n,
                aw = aw,
                nbb = nbb,
                ncb = ncb,
                c = c,
                nC = nc,
                rgbD = rgbD,
                fl = fl,
                fLRoot = fl.pow(0.25),
                z = z
            )
        }
    }
}
