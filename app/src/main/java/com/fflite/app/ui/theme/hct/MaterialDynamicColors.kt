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

import kotlin.math.max

private fun isContent(scheme: DynamicScheme): Boolean = scheme.variant == Variant.CONTENT

private fun isMonochrome(scheme: DynamicScheme): Boolean = scheme.variant == Variant.MONOCHROME

/**
 * The Material 3 dynamic color roles.
 *
 * Ported from `material_dynamic_colors.dart` (material-color-utilities, Apache-2.0).
 */
object MaterialDynamicColors {

    /**
     * The surface on which the most prominent roles are drawn.
     */
    @JvmStatic
    fun highestSurface(s: DynamicScheme): DynamicColor =
        if (s.isDark) surfaceBright else surfaceDim

    @JvmStatic
    val surface: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 6.0 else 98.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceDim: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 6.0 else 87.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceBright: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 24.0 else 98.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceContainerLowest: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 4.0 else 100.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceContainerLow: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 10.0 else 96.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 12.0 else 94.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceContainerHigh: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 17.0 else 92.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val surfaceContainerHighest: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 22.0 else 90.0 },
            isBackground = true,
        )
    }

    @JvmStatic
    val onSurface: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 90.0 else 10.0 },
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val onSurfaceVariant: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralVariantPalette },
            tone = { s -> if (s.isDark) 80.0 else 30.0 },
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val inverseSurface: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 90.0 else 20.0 },
        )
    }

    @JvmStatic
    val inverseOnSurface: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { s -> if (s.isDark) 20.0 else 95.0 },
            background = { s -> MaterialDynamicColors.inverseSurface },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val outline: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralVariantPalette },
            tone = { s -> if (s.isDark) 60.0 else 50.0 },
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 3.0,
        )
    }

    @JvmStatic
    val outlineVariant: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralVariantPalette },
            tone = { s -> if (s.isDark) 30.0 else 80.0 },
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
        )
    }

    @JvmStatic
    val shadow: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { 0.0 },
        )
    }

    @JvmStatic
    val scrim: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.neutralPalette },
            tone = { 0.0 },
        )
    }

    @JvmStatic
    val primary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 100.0 else 0.0
                } else {
                    if (s.isDark) 80.0 else 40.0
                }
            },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 4.5,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.primaryContainer,
                    MaterialDynamicColors.primary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onPrimary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 10.0 else 90.0
                } else {
                    if (s.isDark) 20.0 else 100.0
                }
            },
            background = { s -> MaterialDynamicColors.primary },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val primaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s ->
                if (isContent(s)) {
                    s.sourceColorHct.tone
                } else if (isMonochrome(s)) {
                    if (s.isDark) 85.0 else 25.0
                } else {
                    if (s.isDark) 30.0 else 90.0
                }
            },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.primaryContainer,
                    MaterialDynamicColors.primary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onPrimaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s ->
                if (isContent(s)) {
                    DynamicColor.foregroundTone(
                        MaterialDynamicColors.primaryContainer.tone(s),
                        4.5,
                    )
                } else if (isMonochrome(s)) {
                    if (s.isDark) 0.0 else 100.0
                } else {
                    if (s.isDark) 90.0 else 30.0
                }
            },
            background = { s -> MaterialDynamicColors.primaryContainer },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val inversePrimary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s -> if (s.isDark) 40.0 else 80.0 },
            background = { s -> MaterialDynamicColors.inverseSurface },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val secondary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s -> if (s.isDark) 80.0 else 40.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 4.5,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.secondaryContainer,
                    MaterialDynamicColors.secondary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onSecondary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 10.0 else 100.0
                } else {
                    if (s.isDark) 20.0 else 100.0
                }
            },
            background = { s -> MaterialDynamicColors.secondary },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val secondaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s ->
                val initialTone = if (s.isDark) 30.0 else 90.0
                if (isMonochrome(s)) {
                    if (s.isDark) 30.0 else 85.0
                } else if (!isContent(s)) {
                    initialTone
                } else {
                    findDesiredChromaByTone(
                        s.secondaryPalette.hue,
                        s.secondaryPalette.chroma,
                        initialTone,
                        !s.isDark,
                    )
                }
            },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.secondaryContainer,
                    MaterialDynamicColors.secondary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onSecondaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 90.0 else 10.0
                } else if (!isContent(s)) {
                    if (s.isDark) 90.0 else 30.0
                } else {
                    DynamicColor.foregroundTone(
                        MaterialDynamicColors.secondaryContainer.tone(s),
                        4.5,
                    )
                }
            },
            background = { s -> MaterialDynamicColors.secondaryContainer },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val tertiary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 90.0 else 25.0
                } else {
                    if (s.isDark) 80.0 else 40.0
                }
            },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 4.5,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.tertiaryContainer,
                    MaterialDynamicColors.tertiary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onTertiary: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 10.0 else 90.0
                } else {
                    if (s.isDark) 20.0 else 100.0
                }
            },
            background = { s -> MaterialDynamicColors.tertiary },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val tertiaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 60.0 else 49.0
                } else if (!isContent(s)) {
                    if (s.isDark) 30.0 else 90.0
                } else {
                    val proposedHct = s.tertiaryPalette.getHct(s.sourceColorHct.tone)
                    fixIfDisliked(proposedHct).tone
                }
            },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.tertiaryContainer,
                    MaterialDynamicColors.tertiary,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onTertiaryContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 0.0 else 100.0
                } else if (!isContent(s)) {
                    if (s.isDark) 90.0 else 30.0
                } else {
                    DynamicColor.foregroundTone(
                        MaterialDynamicColors.tertiaryContainer.tone(s),
                        4.5,
                    )
                }
            },
            background = { s -> MaterialDynamicColors.tertiaryContainer },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val error: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.errorPalette },
            tone = { s -> if (s.isDark) 80.0 else 40.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 4.5,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.errorContainer,
                    MaterialDynamicColors.error,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onError: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.errorPalette },
            tone = { s -> if (s.isDark) 20.0 else 100.0 },
            background = { s -> MaterialDynamicColors.error },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val errorContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.errorPalette },
            tone = { s -> if (s.isDark) 30.0 else 90.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.errorContainer,
                    MaterialDynamicColors.error,
                    10.0,
                    TonePolarity.NEARER,
                    false,
                )
            },
        )
    }

    @JvmStatic
    val onErrorContainer: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.errorPalette },
            tone = { s ->
                if (isMonochrome(s)) {
                    if (s.isDark) 90.0 else 10.0
                } else {
                    if (s.isDark) 90.0 else 30.0
                }
            },
            background = { s -> MaterialDynamicColors.errorContainer },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val primaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s -> if (isMonochrome(s)) 40.0 else 90.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.primaryFixed,
                    MaterialDynamicColors.primaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val primaryFixedDim: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s -> if (isMonochrome(s)) 30.0 else 80.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.primaryFixed,
                    MaterialDynamicColors.primaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val onPrimaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s -> if (isMonochrome(s)) 100.0 else 10.0 },
            background = { s -> MaterialDynamicColors.primaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.primaryFixed },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val onPrimaryFixedVariant: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.primaryPalette },
            tone = { s -> if (isMonochrome(s)) 90.0 else 30.0 },
            background = { s -> MaterialDynamicColors.primaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.primaryFixed },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val secondaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s -> if (isMonochrome(s)) 80.0 else 90.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.secondaryFixed,
                    MaterialDynamicColors.secondaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val secondaryFixedDim: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s -> if (isMonochrome(s)) 70.0 else 80.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.secondaryFixed,
                    MaterialDynamicColors.secondaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val onSecondaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { 10.0 },
            background = { s -> MaterialDynamicColors.secondaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.secondaryFixed },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val onSecondaryFixedVariant: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.secondaryPalette },
            tone = { s -> if (isMonochrome(s)) 25.0 else 30.0 },
            background = { s -> MaterialDynamicColors.secondaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.secondaryFixed },
            contrast = 4.5,
        )
    }

    @JvmStatic
    val tertiaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s -> if (isMonochrome(s)) 40.0 else 90.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.tertiaryFixed,
                    MaterialDynamicColors.tertiaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val tertiaryFixedDim: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s -> if (isMonochrome(s)) 30.0 else 80.0 },
            isBackground = true,
            background = { s -> MaterialDynamicColors.highestSurface(s) },
            contrast = 1.0,
            toneDeltaPair = { s ->
                ToneDeltaPair(
                    MaterialDynamicColors.tertiaryFixed,
                    MaterialDynamicColors.tertiaryFixedDim,
                    10.0,
                    TonePolarity.LIGHTER,
                    true,
                )
            },
        )
    }

    @JvmStatic
    val onTertiaryFixed: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s -> if (isMonochrome(s)) 100.0 else 10.0 },
            background = { s -> MaterialDynamicColors.tertiaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.tertiaryFixed },
            contrast = 7.0,
        )
    }

    @JvmStatic
    val onTertiaryFixedVariant: DynamicColor by lazy {
        DynamicColor(
            palette = { s -> s.tertiaryPalette },
            tone = { s -> if (isMonochrome(s)) 90.0 else 30.0 },
            background = { s -> MaterialDynamicColors.tertiaryFixedDim },
            secondBackground = { s -> MaterialDynamicColors.tertiaryFixed },
            contrast = 4.5,
        )
    }

    private fun findDesiredChromaByTone(
        hue: Double,
        chroma: Double,
        tone: Double,
        byDecreasingTone: Boolean,
    ): Double {
        var answer = tone

        var closestToChroma = Hct.from(hue, chroma, tone)
        if (closestToChroma.chroma < chroma) {
            var chromaPeak = closestToChroma.chroma
            while (closestToChroma.chroma < chroma) {
                answer += if (byDecreasingTone) -1.0 else 1.0
                val potentialSolution = Hct.from(hue, chroma, answer)
                if (chromaPeak > potentialSolution.chroma) {
                    break
                }
                if (kotlin.math.abs(potentialSolution.chroma - chroma) < 0.4) {
                    break
                }

                val potentialDelta = kotlin.math.abs(potentialSolution.chroma - chroma)
                val currentDelta = kotlin.math.abs(closestToChroma.chroma - chroma)
                if (potentialDelta < currentDelta) {
                    closestToChroma = potentialSolution
                }
                chromaPeak = max(chromaPeak, potentialSolution.chroma)
            }
        }

        return answer
    }
}
