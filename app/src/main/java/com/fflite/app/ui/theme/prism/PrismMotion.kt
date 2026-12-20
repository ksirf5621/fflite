package com.fflite.app.ui.theme.prism

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

/**
 * Motion tokens for the FFLite visual language.
 *
 * The values mirror the springs the reference design uses: a soft "droplet"
 * spring for surfaces that grow, a snappier spring for press feedback and a
 * plain emphasized easing for fades. Compose expresses a spring through a
 * damping ratio plus stiffness, so each token is written the same way.
 */
object PrismMotion {

    /**
     * The droplet spring: mass 1, stiffness 165, damping ratio 0.8.
     *
     * Used by anything that grows out of its own center, such as popups and
     * expanding cards.
     */
    val droplet: AnimationSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 165f)

    /** [droplet] for offset based animations. */
    val dropletOffset: AnimationSpec<IntOffset> = spring(dampingRatio = 0.8f, stiffness = 165f)

    /**
     * The press spring: mass 1, stiffness 400, damping ratio 0.754.
     *
     * Fast enough to feel like a tap and soft enough to settle without
     * bouncing.
     */
    val press: AnimationSpec<Float> = spring(dampingRatio = 0.754f, stiffness = 400f)

    /**
     * The unfold spring: mass 1, stiffness 324, damping ratio 0.75.
     *
     * Used by sheets and menus that reveal themselves.
     */
    val unfold: AnimationSpec<Float> = spring(dampingRatio = 0.75f, stiffness = 324f)

    /** A slightly bouncier variant of [unfold] for celebratory transitions. */
    val bouncy: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = 320f,
    )

    /** A fade that lasts 220ms, matching the reference design's tab switch. */
    val fade: FiniteAnimationSpec<Float> = tween(durationMillis = 220)

    /** A slightly longer fade for full page changes. */
    val fadeSlow: FiniteAnimationSpec<Float> = tween(durationMillis = 260)

    /** A quick fade for color and alpha changes that should not be noticed. */
    val quick: FiniteAnimationSpec<Float> = tween(durationMillis = 120)
}
