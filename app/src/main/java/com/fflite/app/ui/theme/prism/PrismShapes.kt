/*
 * Continuous corner ("squircle" / superellipse) shapes for FFLite.
 *
 * The corner math is inspired by material_new_shapes (MIT, (c) 2025 Agbama Gifted)
 * and by the Android 16 / Material 3 Expressive "continuous corner" design language.
 */
package com.fflite.app.ui.theme.prism

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** `1 / sqrt(2)`, the component of the diagonal tangent of a superellipse quadrant. */
private const val INV_SQRT_2 = 0.70710678f

/**
 * Factory for FFLite's **continuous corner** shapes.
 *
 * ### What is a continuous corner?
 *
 * A regular `RoundedCornerShape` swaps every corner of a rectangle for a quarter
 * circle. The straight edge and the arc meet at a tangent discontinuity, which on
 * large radii reads as a visible "kink" — the corner looks glued onto the edge.
 *
 * A *continuous* corner keeps the shape tangent-continuous: the curve that rounds
 * the corner starts out perpendicular to the edge, exactly like an arc does, but
 * flattens out towards the corner instead of ending on a circular arc. The result
 * is the shape everybody calls a **squircle**, popularised by iOS and adopted by
 * Material 3 Expressive on Android 16.
 *
 * ### The curve
 *
 * Each corner is one quadrant of a superellipse
 *
 * ```
 * |x/a|^n + |y/b|^n = 1
 * ```
 *
 * where `n == 2` is an ellipse (a circular corner) and larger `n` produces
 * progressively squarer corners. The quadrant is rendered with **two cubic Béziers**
 * per corner whose control points are computed analytically (see [SuperellipseShape]).
 *
 * ### Squareness
 *
 * The public API talks about *squareness*, a value in `0f..1f`:
 *
 * | squareness | exponent `n` | look                                  |
 * |------------|--------------|---------------------------------------|
 * | `0f`       | `2`          | circular corner (a classic round arc) |
 * | `0.6f`     | `5.6`        | the FFLite default: a soft squircle   |
 * | `1f`       | `8`          | strongly squared, almost rectangular  |
 *
 * The mapping is linear: `n = 2 + 6 * squareness` (see [exponentFor]).
 */
object PrismShapes {

    /** Default squareness of a continuous corner: a soft, recognisable squircle. */
    const val DefaultSquareness: Float = 0.6f

    /** Exponent of a pure ellipse / circular corner (`squareness == 0f`). */
    const val MinExponent: Double = 2.0

    /** Exponent of the most squared corner FFLite supports (`squareness == 1f`). */
    const val MaxExponent: Double = 8.0

    /**
     * A continuous corner shape with the same radius on all four corners.
     *
     * @param radius the corner radius.
     * @param squareness how square the corner should be, `0f` (circular) to `1f`
     *   (strongly squared). Values outside the range are clamped.
     */
    fun continuous(radius: Dp, squareness: Float = DefaultSquareness): CornerBasedShape =
        SuperellipseShape(radius = radius, squareness = squareness)

    /**
     * A continuous corner shape with an individual radius per corner.
     *
     * The radii are given in logical (start/end) order and are mirrored
     * automatically for right-to-left layouts, exactly like Compose's
     * `RoundedCornerShape`.
     *
     * @param topStart radius of the top-start corner.
     * @param topEnd radius of the top-end corner.
     * @param bottomEnd radius of the bottom-end corner.
     * @param bottomStart radius of the bottom-start corner.
     * @param squareness how square the corners should be, `0f` (circular) to `1f`
     *   (strongly squared). Values outside the range are clamped.
     */
    fun continuous(
        topStart: Dp,
        topEnd: Dp,
        bottomEnd: Dp,
        bottomStart: Dp,
        squareness: Float = DefaultSquareness,
    ): CornerBasedShape = SuperellipseShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
        squareness = squareness,
    )

    /**
     * Suggests a squareness value for a corner of the given [radius].
     *
     * Continuous corners only become perceptible once a corner is reasonably large:
     * below ~8dp a squircle and a circular arc are visually indistinguishable, so
     * such corners stay perfectly circular. From 8dp upwards the suggestion ramps
     * linearly up to [DefaultSquareness] at 24dp, where the full squircle character
     * is stable and pleasant to look at.
     *
     * This is a convenience heuristic, not a hard rule.
     */
    fun squarenessFor(radius: Dp): Float {
        val ramp = ((radius.value - 8f) / 16f).coerceIn(0f, 1f)
        return DefaultSquareness * ramp
    }

    /**
     * Maps a squareness value (`0f..1f`) to the superellipse exponent `n`.
     *
     * The mapping is linear: `n = 2 + 6 * squareness`, so `0f` yields `n == 2`
     * (a circular corner) and `1f` yields `n == 8` (a strongly squared corner).
     * Out-of-range values are clamped into `0f..1f` first.
     */
    fun exponentFor(squareness: Float): Double {
        val clamped = if (squareness.isNaN()) DefaultSquareness else squareness.coerceIn(0f, 1f)
        return MinExponent + (MaxExponent - MinExponent) * clamped
    }
}

/**
 * A shape that renders a rounded rectangle whose corners follow a **superellipse**
 * (a "squircle") instead of a circular arc.
 *
 * The shape is a [CornerBasedShape], i.e. it can be used everywhere a
 * `RoundedCornerShape` can be used — including the `Shapes` of `MaterialTheme` —
 * while rendering continuous corners.
 *
 * ### Geometry
 *
 * Every corner is a quadrant of the superellipse
 *
 * ```
 * |x/a|^n + |y/b|^n = 1
 * ```
 *
 * with `n` derived from [squareness] (see [PrismShapes.exponentFor]). For `n == 2`
 * the quadrant is a quarter circle, for larger `n` the corner gets progressively
 * squarer while still leaving the shape tangent-continuous with its edges.
 *
 * The superellipse of a corner is centred in the point that is one radius away
 * from the corner vertex along **both** edges, i.e. in the corner box of the
 * corner the curve obeys
 *
 * ```
 * (1 - lu)^n + (1 - lv)^n = 1
 * ```
 *
 * where `lu` measures the distance from the vertex along the incoming edge and
 * `lv` the distance along the outgoing edge. The curve therefore starts on the
 * incoming edge (`lu == 1, lv == 0`) and ends on the outgoing edge
 * (`lu == 0, lv == 1`), and it is tangent to both edges at those points.
 *
 * The quadrant is approximated with **two cubic Béziers per corner**, and the
 * control points are derived analytically (no sampling of the curve):
 *
 * * The quadrant is split at its diagonal point, i.e. the parameter `t = PI / 4`
 *   of the superellipse parametrisation
 *   `lu = 1 - sin^(2/n)(t)`, `lv = 1 - cos^(2/n)(t)`.
 * * For each half the cubic Bézier is pinned to the exact curve at the two
 *   endpoints **and** at the middle of the half (the superellipse point at
 *   `t = PI / 8`), while the endpoint tangents of the superellipse are matched
 *   exactly. That yields a closed-form solution for the two free control-point
 *   distances (see [cornerControl]).
 *
 * With `n == 2` this construction reproduces the classic optimal cubic
 * approximation of a 45° circular arc (`kappa = 4/3 * tan(PI/16) ~ 0.265216`),
 * which is a good sanity check of the math. For the whole supported exponent
 * range the rendered curve stays within 1% of the corner radius from the true
 * superellipse.
 *
 * Because every control point of both Béziers stays inside the corner box, the
 * rendered curve never leaves the corner box and can never self-intersect, no
 * matter how large the radius is.
 *
 * ### Radii
 *
 * The four radii behave like the ones of Compose's `RoundedCornerShape`:
 *
 * * a radius of `0.dp` draws a sharp corner,
 * * radii larger than half of the shortest side are scaled down proportionally so
 *   that opposite corners can never overlap,
 * * in right-to-left layouts the start/end radii are mirrored.
 *
 * @param topStart size of the top-start corner.
 * @param topEnd size of the top-end corner.
 * @param bottomEnd size of the bottom-end corner.
 * @param bottomStart size of the bottom-start corner.
 * @param squareness how square the corners are, `0f` (circular) to `1f` (strongly
 *   squared). Values outside the range are clamped.
 */
@Immutable
class SuperellipseShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    val squareness: Float = PrismShapes.DefaultSquareness,
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
) {

    /** Convenience constructor for a shape with the same radius on all corners. */
    constructor(radius: Dp, squareness: Float = PrismShapes.DefaultSquareness) : this(
        topStart = CornerSize(radius.coerceAtLeast(0.dp)),
        topEnd = CornerSize(radius.coerceAtLeast(0.dp)),
        bottomEnd = CornerSize(radius.coerceAtLeast(0.dp)),
        bottomStart = CornerSize(radius.coerceAtLeast(0.dp)),
        squareness = squareness,
    )

    /** Convenience constructor for a shape with an individual radius per corner. */
    constructor(
        topStart: Dp,
        topEnd: Dp,
        bottomEnd: Dp,
        bottomStart: Dp,
        squareness: Float = PrismShapes.DefaultSquareness,
    ) : this(
        topStart = CornerSize(topStart.coerceAtLeast(0.dp)),
        topEnd = CornerSize(topEnd.coerceAtLeast(0.dp)),
        bottomEnd = CornerSize(bottomEnd.coerceAtLeast(0.dp)),
        bottomStart = CornerSize(bottomStart.coerceAtLeast(0.dp)),
        squareness = squareness,
    )

    /** The superellipse exponent used by this shape, after clamping [squareness]. */
    val exponent: Double = PrismShapes.exponentFor(squareness)

    /** Pre-computed Bézier control data for [exponent]. */
    internal val control: CornerControl = cornerControl(exponent)

    /** The radius of the top-start corner. */
    val topStartRadius: Dp get() = topStart.toDp()

    /** The radius of the top-end corner. */
    val topEndRadius: Dp get() = topEnd.toDp()

    /** The radius of the bottom-end corner. */
    val bottomEndRadius: Dp get() = bottomEnd.toDp()

    /** The radius of the bottom-start corner. */
    val bottomStartRadius: Dp get() = bottomStart.toDp()

    /**
     * Builds the outline of the continuous corner shape.
     *
     * The corner sizes are handed over already resolved to pixels (and already
     * scaled by `CornerBasedShape`), so this override only has to mirror them for
     * right-to-left layouts, clamp them to the box and trace the path.
     */
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val path = Path()
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return Outline.Generic(path)

        val radii = resolveRadii(
            topStart = topStart,
            topEnd = topEnd,
            bottomEnd = bottomEnd,
            bottomStart = bottomStart,
            layoutDirection = layoutDirection,
        )
        val scaled = scaleRadii(radii, width, height)
        val topLeft = scaled.topLeft
        val topRight = scaled.topRight
        val bottomRight = scaled.bottomRight
        val bottomLeft = scaled.bottomLeft

        // Walk the rectangle clockwise: top edge, top-end corner, right edge,
        // bottom-end corner, bottom edge, bottom-start corner, left edge,
        // top-start corner.
        val curve = FloatArray(CORNER_CURVE_POINT_COUNT)
        path.moveTo(topLeft, 0f)
        path.lineTo(width - topRight, 0f)
        appendCorner(path, width, 0f, topRight, CornerQuadrant.TopEnd, curve)
        path.lineTo(width, height - bottomRight)
        appendCorner(path, width, height, bottomRight, CornerQuadrant.BottomEnd, curve)
        path.lineTo(bottomLeft, height)
        appendCorner(path, 0f, height, bottomLeft, CornerQuadrant.BottomStart, curve)
        path.lineTo(0f, topLeft)
        appendCorner(path, 0f, 0f, topLeft, CornerQuadrant.TopStart, curve)
        path.close()
        return Outline.Generic(path)
    }

    /** Creates a copy of this shape with new corner sizes, keeping the squareness. */
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = SuperellipseShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
        squareness = squareness,
    )

    /**
     * Appends one continuous corner to [path].
     *
     * The corner is described in a local frame: `u` points from the corner vertex
     * along the incoming edge and `v` points from the corner vertex along the
     * outgoing edge. The superellipse quadrant is mapped from the unit box
     * `[0,1] x [0,1]` (where `(0,0)` is the sharp corner) onto that frame.
     *
     * [curve] is a scratch buffer of [CORNER_CURVE_POINT_COUNT] floats that is
     * reused for every corner to keep the allocation count of an outline low.
     */
    private fun appendCorner(
        path: Path,
        cornerX: Float,
        cornerY: Float,
        radius: Float,
        quadrant: CornerQuadrant,
        curve: FloatArray,
    ) {
        if (radius <= 0f) {
            // Sharp corner.
            path.lineTo(cornerX, cornerY)
            return
        }

        mapCornerCurve(control, cornerX, cornerY, radius, quadrant, curve)

        // First half: local (1, 0) -> (diagonal, diagonal).
        path.cubicTo(
            curve[2], curve[3],
            curve[4], curve[5],
            curve[6], curve[7],
        )
        // Second half: local (diagonal, diagonal) -> (0, 1).
        path.cubicTo(
            curve[8], curve[9],
            curve[10], curve[11],
            curve[12], curve[13],
        )
    }

    override fun toString(): String =
        "SuperellipseShape(topStart = $topStart, topEnd = $topEnd, bottomEnd = $bottomEnd, " +
            "bottomStart = $bottomStart, squareness = $squareness)"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SuperellipseShape) return false
        if (topStart != other.topStart) return false
        if (topEnd != other.topEnd) return false
        if (bottomEnd != other.bottomEnd) return false
        if (bottomStart != other.bottomStart) return false
        if (squareness != other.squareness) return false
        return true
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + squareness.hashCode()
        return result
    }
}

/**
 * Resolves a [CornerSize] back to a [Dp] value.
 *
 * Only the corner sizes FFLite creates itself (`Dp` based) are supported; a
 * percentage based corner size resolves to `0.dp` because it has no density
 * independent dp value.
 */
private fun CornerSize.toDp(): Dp {
    val density = Density(1f)
    return Dp(toPx(Size.Zero, density))
}

/**
 * The four corner radii of a shape, resolved to geometric (left/right) corners.
 *
 * @param topLeft radius of the geometric top-left corner.
 * @param topRight radius of the geometric top-right corner.
 * @param bottomRight radius of the geometric bottom-right corner.
 * @param bottomLeft radius of the geometric bottom-left corner.
 */
internal data class CornerRadii(
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float,
)

/**
 * Maps the logical (start/end) radii of a shape onto the geometric corners for the
 * given [layoutDirection].
 *
 * In right-to-left layouts the start and end radii are mirrored, so that a shape
 * with a larger top-start radius keeps that larger radius on the visually
 * "leading" side of the screen.
 */
internal fun resolveRadii(
    topStart: Float,
    topEnd: Float,
    bottomEnd: Float,
    bottomStart: Float,
    layoutDirection: LayoutDirection,
): CornerRadii = if (layoutDirection == LayoutDirection.Ltr) {
    CornerRadii(
        topLeft = topStart,
        topRight = topEnd,
        bottomRight = bottomEnd,
        bottomLeft = bottomStart,
    )
} else {
    CornerRadii(
        topLeft = topEnd,
        topRight = topStart,
        bottomRight = bottomStart,
        bottomLeft = bottomEnd,
    )
}

/**
 * Clamps and scales [radii] so that they always fit into the given `width` x
 * `height` box.
 *
 * Every radius is first clamped to half of the shortest side, which already keeps
 * a single corner from swallowing the shape. Should adjacent corners still add up
 * to more than the length of the side they share, all radii are scaled down
 * proportionally, so that opposite corners can never overlap and the path stays
 * monotonic (no self-intersection).
 */
internal fun scaleRadii(radii: CornerRadii, width: Float, height: Float): CornerRadii {
    val maxRadius = min(width, height) / 2f
    var topLeft = min(radii.topLeft, maxRadius)
    var topRight = min(radii.topRight, maxRadius)
    var bottomRight = min(radii.bottomRight, maxRadius)
    var bottomLeft = min(radii.bottomLeft, maxRadius)

    val top = topLeft + topRight
    val bottom = bottomLeft + bottomRight
    val left = topLeft + bottomLeft
    val right = topRight + bottomRight

    var scale = 1f
    if (top > width) scale = min(scale, width / top)
    if (bottom > width) scale = min(scale, width / bottom)
    if (left > height) scale = min(scale, height / left)
    if (right > height) scale = min(scale, height / right)
    if (scale < 1f) {
        topLeft *= scale
        topRight *= scale
        bottomRight *= scale
        bottomLeft *= scale
    }
    return CornerRadii(
        topLeft = topLeft,
        topRight = topRight,
        bottomRight = bottomRight,
        bottomLeft = bottomLeft,
    )
}

/**
 * Bézier control data of one superellipse quadrant, expressed in the unit corner
 * box where `(0,0)` is the sharp corner vertex.
 *
 * The corner box is spanned by the two edges of the corner: `u` points from the
 * vertex along the incoming edge, `v` points from the vertex along the outgoing
 * edge. A point `(lu, lv)` therefore sits `lu * radius` along the incoming edge
 * and `lv * radius` along the outgoing edge.
 *
 * The superellipse of a corner is centred in the **opposite** corner of that box
 * (the one that is `radius` away from the vertex along both edges), so its
 * equation in the corner box reads
 *
 * ```
 * (1 - lu)^n + (1 - lv)^n = 1
 * ```
 *
 * and it runs from `(1, 0)` (on the incoming edge) to `(0, 1)` (on the outgoing
 * edge).
 *
 * @param diagonal the normalised position of the diagonal point of the quadrant,
 *   i.e. `1 - 2^(-1/n)`; the curve passes through `(diagonal, diagonal)`.
 * @param tangentStart distance of the first control point along the start tangent.
 * @param tangentMid distance of the control points around the diagonal tangent.
 */
internal data class CornerControl(
    val diagonal: Float,
    val tangentStart: Float,
    val tangentMid: Float,
)

/**
 * Computes the Bézier control data of a superellipse quadrant for the given
 * exponent `n` (`n == 2` is a circle, larger `n` is squarer).
 *
 * The quadrant is parametrised as
 *
 * ```
 * lu(t) = 1 - sin^(2/n)(t)        lv(t) = 1 - cos^(2/n)(t)
 * ```
 *
 * so that `t == 0` is the point on the incoming edge and `t == PI / 2` the point
 * on the outgoing edge. The quadrant is split at its diagonal point (`t = PI / 4`)
 * into two halves. For each half the cubic Bézier is required to pass through the
 * exact superellipse point at the two endpoints *and* at the middle of the half
 * (`t = PI / 8`), while matching the endpoint tangents of the superellipse
 * exactly:
 *
 * ```
 * P0 = (1, 0)                        P3 = (d, d)
 * P1 = (1 - k1, 0)                   P2 = (d + k2/sqrt(2), d - k2/sqrt(2))
 * ```
 *
 * Writing the "passes through the midpoint" condition of a cubic Bézier
 * (`B(0.5) = (P0 + 3*P1 + 3*P2 + P3) / 8`) gives a closed form for the two free
 * control point distances `k1` and `k2`:
 *
 * ```
 * k2 / sqrt(2) = (4 * d - 8 * my) / 3
 * k1           = (4 + 8 * d - 8 * (mx + my)) / 3
 * ```
 *
 * with `d = 1 - 2^(-1/n)`, `mx = 1 - sin(PI/8)^(2/n)` and `my = 1 - cos(PI/8)^(2/n)`.
 *
 * For `n == 2` this yields `k1 == k2 == 4/3 * tan(PI/16) ~ 0.265216`, the classic
 * optimal cubic approximation of a 45° circular arc.
 */
internal fun cornerControl(exponent: Double): CornerControl {
    val n = exponent.coerceAtLeast(PrismShapes.MinExponent)
    // The superellipse is centred in the corner of the corner box that is
    // opposite the vertex, so its diagonal point sits at `1 - 2^(-1/n)`.
    val diagonal = 1.0 - 2.0.pow(-1.0 / n)
    // The exact superellipse point at the middle of the first half (t = PI / 8).
    val midX = 1.0 - sin(PI / 8.0).pow(2.0 / n)
    val midY = 1.0 - cos(PI / 8.0).pow(2.0 / n)
    val midOffset = (4.0 * diagonal - 8.0 * midY) / 3.0
    val tangentStart = (4.0 + 8.0 * diagonal - 8.0 * (midX + midY)) / 3.0
    val tangentMid = midOffset * sqrt(2.0)
    return CornerControl(
        diagonal = diagonal.toFloat(),
        tangentStart = tangentStart.toFloat(),
        tangentMid = tangentMid.toFloat(),
    )
}

/**
 * Number of floats occupied by the control points of a single corner.
 *
 * The two cubic Béziers of a quadrant share the diagonal point, so seven points
 * (each stored as an `x` / `y` pair) are enough.
 */
internal const val CORNER_CURVE_POINT_COUNT = 14

/**
 * Writes the control points of the two cubic Béziers that render one superellipse
 * quadrant into [out], expressed in the unit corner box where `(0,0)` is the sharp
 * corner vertex.
 *
 * The points are stored as consecutive `(x, y)` pairs:
 *
 * ```
 * P0 = (1, 0)                                  P3 = (d, d)
 * P1 = (1 - k1, 0)                             Q1 = (d - m, d + m)
 * P2 = (d + m, d - m)                          Q2 = (0, 1 - k1)
 *                                              Q3 = (0, 1)
 * ```
 *
 * with `d` the diagonal point, `k1` the start tangent distance and `m` the offset
 * of the control points around the diagonal tangent (see [cornerControl]).
 *
 * This function is the single source of truth for the corner geometry: the path
 * builder and the unit tests both use it.
 */
internal fun cornerCurvePoints(control: CornerControl, out: FloatArray) {
    require(out.size >= CORNER_CURVE_POINT_COUNT) {
        "The buffer needs at least $CORNER_CURVE_POINT_COUNT floats, was ${out.size}"
    }
    val diagonal = control.diagonal
    val tangentStart = control.tangentStart
    val midOffset = control.tangentMid * INV_SQRT_2
    out[0] = 1f
    out[1] = 0f
    out[2] = 1f - tangentStart
    out[3] = 0f
    out[4] = diagonal + midOffset
    out[5] = diagonal - midOffset
    out[6] = diagonal
    out[7] = diagonal
    out[8] = diagonal - midOffset
    out[9] = diagonal + midOffset
    out[10] = 0f
    out[11] = 1f - tangentStart
    out[12] = 0f
    out[13] = 1f
}

/**
 * Convenience overload of [cornerCurvePoints] that allocates a fresh buffer.
 *
 * Only used by tests and by callers that do not want to manage a scratch buffer.
 */
internal fun cornerCurvePoints(control: CornerControl): FloatArray =
    FloatArray(CORNER_CURVE_POINT_COUNT).also { cornerCurvePoints(control, it) }

/**
 * Maps the control points of one superellipse quadrant onto a corner of a
 * rectangle and writes the result into [out].
 *
 * The corner is described by its vertex ([cornerX], [cornerY]), its [radius] and
 * the [quadrant] it belongs to. The unit box of the quadrant is mapped with
 *
 * ```
 * global = vertex + u * lu * radius + v * lv * radius
 * ```
 *
 * where `u` points from the vertex along the incoming edge and `v` along the
 * outgoing edge (see [CornerQuadrant]).
 *
 * The seven points are written as consecutive `(x, y)` pairs in the same order as
 * [cornerCurvePoints]:
 *
 * ```
 * start -> control1 -> control2 -> diagonal -> control3 -> control4 -> end
 * ```
 */
internal fun mapCornerCurve(
    control: CornerControl,
    cornerX: Float,
    cornerY: Float,
    radius: Float,
    quadrant: CornerQuadrant,
    out: FloatArray,
) {
    require(out.size >= CORNER_CURVE_POINT_COUNT) {
        "The buffer needs at least $CORNER_CURVE_POINT_COUNT floats, was ${out.size}"
    }
    cornerCurvePoints(control, out)

    val gx = quadrant.uX * radius
    val gy = quadrant.uY * radius
    val hx = quadrant.vX * radius
    val hy = quadrant.vY * radius
    var index = 0
    while (index < CORNER_CURVE_POINT_COUNT) {
        val lu = out[index]
        val lv = out[index + 1]
        out[index] = cornerX + gx * lu + hx * lv
        out[index + 1] = cornerY + gy * lu + hy * lv
        index += 2
    }
}

/**
 * The four corner quadrants of a rectangle.
 *
 * `u` points from the corner vertex along the incoming edge, `v` points from the
 * corner vertex along the outgoing edge, so that the superellipse quadrant always
 * runs from `vertex + u * radius` to `vertex + v * radius` while walking the
 * rectangle clockwise.
 */
internal enum class CornerQuadrant(
    val uX: Float,
    val uY: Float,
    val vX: Float,
    val vY: Float,
) {
    /** Top-start corner: from the left edge up to the top edge. */
    TopStart(uX = 0f, uY = 1f, vX = 1f, vY = 0f),

    /** Top-end corner: from the top edge down to the right edge. */
    TopEnd(uX = -1f, uY = 0f, vX = 0f, vY = 1f),

    /** Bottom-end corner: from the right edge down to the bottom edge. */
    BottomEnd(uX = 0f, uY = -1f, vX = -1f, vY = 0f),

    /** Bottom-start corner: from the bottom edge towards the left edge. */
    BottomStart(uX = 1f, uY = 0f, vX = 0f, vY = -1f),
}
