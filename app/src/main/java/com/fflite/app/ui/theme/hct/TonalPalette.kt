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

/**
 * A convenience class for retrieving tones that are constant in hue and chroma.
 *
 * Ported from `tonal_palette.dart` (material-color-utilities, Apache-2.0).
 */
class TonalPalette(val hue: Double, val chroma: Double) {

    private val cache = HashMap<Int, Int>()

    /**
     * Returns the ARGB representation of the given [tone] within this palette.
     */
    fun get(tone: Int): Int {
        cache[tone]?.let { return it }
        val argb = Hct.from(hue, chroma, tone.toDouble()).toInt()
        cache[tone] = argb
        return argb
    }

    /**
     * Returns the [Hct] of the given [tone] within this palette.
     */
    fun getHct(tone: Double): Hct = Hct.from(hue, chroma, tone)

    companion object {
        @JvmStatic
        fun of(hue: Double, chroma: Double): TonalPalette = TonalPalette(hue, chroma)

        @JvmStatic
        fun fromHct(hct: Hct): TonalPalette = TonalPalette(hct.hue, hct.chroma)
    }
}
