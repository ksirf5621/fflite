package com.fflite.app.ui.theme.prism

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure-math tests for the continuous corner implementation.
 *
 * The tests deliberately avoid `androidx.compose.ui.graphics.Path` (and therefore
 * `android.graphics.*`), because the Bézier control points are computed by pure
 * functions that can be inspected directly.
 */
class PrismShapesTest {

    // ---------------------------------------------------------------- squareness

    @Test
    fun squarenessMapsLinearlyOntoTheExponent() {
        assertEquals(2.0, PrismShapes.exponentFor(0f), 1e-9)
        assertEquals(8.0, PrismShapes.exponentFor(1f), 1e-9)
        // 0.6f is not exactly 0.6, so the tolerance has to account for that.
        assertEquals(5.6, PrismShapes.exponentFor(0.6f), 1e-6)
        assertEquals(5.0, PrismShapes.exponentFor(0.5f), 1e-6)
    }

    @Test
    fun squarenessIsClampedIntoTheSupportedRange() {
        assertEquals(2.0, PrismShapes.exponentFor(-5f), 1e-9)
        assertEquals(8.0, PrismShapes.exponentFor(5f), 1e-9)
        // A NaN squareness must never leak into the geometry.
        assertEquals(PrismShapes.exponentFor(PrismShapes.DefaultSquareness), PrismShapes.exponentFor(Float.NaN), 1e-9)
    }

    @Test
    fun exponentIsMonotonicInSquareness() {
        var previous = 0.0
        for (step in 0..20) {
            val exponent = PrismShapes.exponentFor(step / 20f)
            assertTrue("exponent must increase", exponent > previous)
            previous = exponent
        }
    }

    @Test
    fun suggestedSquarenessGrowsWithTheRadius() {
        assertEquals(0f, PrismShapes.squarenessFor(0.dp), 1e-6f)
        assertEquals(0f, PrismShapes.squarenessFor(8.dp), 1e-6f)
        assertEquals(PrismShapes.DefaultSquareness, PrismShapes.squarenessFor(24.dp), 1e-6f)
        assertEquals(PrismShapes.DefaultSquareness, PrismShapes.squarenessFor(120.dp), 1e-6f)

        var previous = -1f
        for (step in 0..24) {
            val radius = (step * 4).dp
            val squareness = PrismShapes.squarenessFor(radius)
            assertTrue("squareness must not decrease", squareness >= previous - 1e-6f)
            previous = squareness
        }
    }

    // ------------------------------------------------------------ corner control

    @Test
    fun circularCornerReproducesTheClassicArcKappa() {
        val control = cornerControl(2.0)
        // The optimal cubic approximation of a 45 degree circular arc uses
        // kappa = 4/3 * tan(PI / 16).
        val expected = 4.0 / 3.0 * tan(Math.PI / 16.0)
        assertEquals(expected, control.tangentStart.toDouble(), 1e-6)
        assertEquals(expected, control.tangentMid.toDouble(), 1e-6)
        // The diagonal point of a circle quadrant sits at 1 - cos(PI / 4),
        // measured from the corner vertex.
        assertEquals(1.0 - cos(Math.PI / 4.0), control.diagonal.toDouble(), 1e-6)
    }

    @Test
    fun controlPointsStayInsideTheCornerBox() {
        for (step in 0..32) {
            val exponent = PrismShapes.exponentFor(step / 32f)
            val points = cornerCurvePoints(cornerControl(exponent))
            var index = 0
            while (index < points.size) {
                val x = points[index]
                val y = points[index + 1]
                assertTrue("x out of the corner box: $x (n=$exponent)", x >= -1e-4f && x <= 1f + 1e-4f)
                assertTrue("y out of the corner box: $y (n=$exponent)", y >= -1e-4f && y <= 1f + 1e-4f)
                index += 2
            }
        }
    }

    @Test
    fun bezierFollowsTheSuperellipse() {
        val samples = 600
        for (step in 0..8) {
            val exponent = PrismShapes.exponentFor(step / 8f)
            val control = cornerControl(exponent)
            val segments = bezierSegments(control)

            // Dense sampling of the rendered corner.
            val rendered = ArrayList<DoubleArray>(samples * 2 + 2)
            for (segment in segments) {
                for (j in 0..samples) {
                    rendered.add(cubicAt(segment, j.toDouble() / samples))
                }
            }

            // Dense sampling of the ideal superellipse quadrant. The corner
            // superellipse is centred in the corner of the corner box that is
            // opposite the vertex, so the quadrant runs from (1, 0) to (0, 1).
            var maxDistance = 0.0
            for (i in 0..samples) {
                val t = (Math.PI / 2.0) * i / samples
                val ux = 1.0 - sin(t).pow(2.0 / exponent)
                val uy = 1.0 - cos(t).pow(2.0 / exponent)
                var closest = Double.MAX_VALUE
                for (point in rendered) {
                    val dx = point[0] - ux
                    val dy = point[1] - uy
                    val distance = sqrt(dx * dx + dy * dy)
                    if (distance < closest) closest = distance
                }
                if (closest > maxDistance) maxDistance = closest
            }
            // The deviation must stay well below a percent of the corner radius.
            assertTrue(
                "deviation of $maxDistance for n=$exponent",
                maxDistance < 0.01,
            )
        }
    }

    @Test
    fun circularCornerIsAlmostExact() {
        val control = cornerControl(2.0)
        val segments = bezierSegments(control)
        val samples = 600
        val rendered = ArrayList<DoubleArray>(samples * 2 + 2)
        for (segment in segments) {
            for (j in 0..samples) {
                rendered.add(cubicAt(segment, j.toDouble() / samples))
            }
        }
        var maxDistance = 0.0
        for (i in 0..samples) {
            val t = (Math.PI / 2.0) * i / samples
            val ux = 1.0 - sin(t)
            val uy = 1.0 - cos(t)
            var closest = Double.MAX_VALUE
            for (point in rendered) {
                val dx = point[0] - ux
                val dy = point[1] - uy
                val distance = sqrt(dx * dx + dy * dy)
                if (distance < closest) closest = distance
            }
            if (closest > maxDistance) maxDistance = closest
        }
        // A circular corner has to stay within a few tenths of a percent.
        assertTrue("deviation of $maxDistance", maxDistance < 0.002)
    }

    @Test
    fun cornerCurveIsMonotonicAndStaysInTheBox() {
        for (step in 0..8) {
            val exponent = PrismShapes.exponentFor(step / 8f)
            val control = cornerControl(exponent)
            val segments = bezierSegments(control)

            var previousX = 1.0
            var previousY = 0.0
            for (segment in segments) {
                for (j in 0..400) {
                    val point = cubicAt(segment, j / 400.0)
                    assertTrue(
                        "x must not increase (n=$exponent): ${point[0]} > $previousX",
                        point[0] <= previousX + 1e-5,
                    )
                    assertTrue(
                        "y must not decrease (n=$exponent): ${point[1]} < $previousY",
                        point[1] >= previousY - 1e-5,
                    )
                    assertTrue("x out of box: ${point[0]}", point[0] >= -1e-4 && point[0] <= 1.0001)
                    assertTrue("y out of box: ${point[1]}", point[1] >= -1e-4 && point[1] <= 1.0001)
                    previousX = point[0]
                    previousY = point[1]
                }
            }
        }
    }

    // ------------------------------------------------------------------- radii

    // ---------------------------------------------------------- corner mapping

    @Test
    fun cornerCurvesAreAnchoredOnTheEdgesOfTheRectangle() {
        val control = cornerControl(PrismShapes.exponentFor(0.6f))
        val radius = 20f
        val width = 200f
        val height = 100f
        val curve = FloatArray(CORNER_CURVE_POINT_COUNT)

        // Top-start: the curve starts on the left edge and ends on the top edge.
        mapCornerCurve(control, 0f, 0f, radius, CornerQuadrant.TopStart, curve)
        assertEquals(0f, curve[0], 1e-4f)
        assertEquals(radius, curve[1], 1e-4f)
        assertEquals(radius, curve[12], 1e-4f)
        assertEquals(0f, curve[13], 1e-4f)

        // Top-end: starts on the top edge, ends on the right edge.
        mapCornerCurve(control, width, 0f, radius, CornerQuadrant.TopEnd, curve)
        assertEquals(width - radius, curve[0], 1e-4f)
        assertEquals(0f, curve[1], 1e-4f)
        assertEquals(width, curve[12], 1e-4f)
        assertEquals(radius, curve[13], 1e-4f)

        // Bottom-end: starts on the right edge, ends on the bottom edge.
        mapCornerCurve(control, width, height, radius, CornerQuadrant.BottomEnd, curve)
        assertEquals(width, curve[0], 1e-4f)
        assertEquals(height - radius, curve[1], 1e-4f)
        assertEquals(width - radius, curve[12], 1e-4f)
        assertEquals(height, curve[13], 1e-4f)

        // Bottom-start: starts on the bottom edge, ends on the left edge.
        mapCornerCurve(control, 0f, height, radius, CornerQuadrant.BottomStart, curve)
        assertEquals(radius, curve[0], 1e-4f)
        assertEquals(height, curve[1], 1e-4f)
        assertEquals(0f, curve[12], 1e-4f)
        assertEquals(height - radius, curve[13], 1e-4f)
    }

    @Test
    fun theMappedCurveStaysInsideItsCornerBox() {
        val radius = 20f
        val width = 200f
        val height = 100f
        val curve = FloatArray(CORNER_CURVE_POINT_COUNT)
        val corners = listOf(
            CornerQuadrant.TopStart to (0f to 0f),
            CornerQuadrant.TopEnd to (width to 0f),
            CornerQuadrant.BottomEnd to (width to height),
            CornerQuadrant.BottomStart to (0f to height),
        )
        for (step in 0..8) {
            val control = cornerControl(PrismShapes.exponentFor(step / 8f))
            for ((quadrant, vertex) in corners) {
                mapCornerCurve(control, vertex.first, vertex.second, radius, quadrant, curve)
                var index = 0
                while (index < CORNER_CURVE_POINT_COUNT) {
                    val dx = curve[index] - vertex.first
                    val dy = curve[index + 1] - vertex.second
                    // The corner box is spanned by the two edge directions.
                    val alongU = dx * quadrant.uX + dy * quadrant.uY
                    val alongV = dx * quadrant.vX + dy * quadrant.vY
                    assertTrue("u out of the corner box: $alongU", alongU >= -1e-3f && alongU <= radius + 1e-3f)
                    assertTrue("v out of the corner box: $alongV", alongV >= -1e-3f && alongV <= radius + 1e-3f)
                    index += 2
                }
            }
        }
    }

    @Test
    fun theCornerIsTangentToBothEdges() {
        // Regression guard: the corner curve has to leave the first edge
        // *along* that edge and enter the second edge *along* that edge.
        // A mirrored superellipse would leave the corner box and render a
        // notch instead of a rounded corner.
        val control = cornerControl(PrismShapes.exponentFor(0.6f))
        val radius = 20f
        val width = 200f
        val height = 100f
        val curve = FloatArray(CORNER_CURVE_POINT_COUNT)

        // Top-end: the curve starts on the top edge and ends on the right edge.
        mapCornerCurve(control, width, 0f, radius, CornerQuadrant.TopEnd, curve)
        assertEquals(0f, curve[1], 1e-4f)
        assertEquals(0f, curve[3], 1e-4f)
        assertEquals(width, curve[10], 1e-4f)
        assertEquals(width, curve[12], 1e-4f)

        // Top-start: the curve starts on the left edge and ends on the top edge.
        mapCornerCurve(control, 0f, 0f, radius, CornerQuadrant.TopStart, curve)
        assertEquals(0f, curve[0], 1e-4f)
        assertEquals(0f, curve[2], 1e-4f)
        assertEquals(0f, curve[11], 1e-4f)
        assertEquals(0f, curve[13], 1e-4f)

        // Bottom-end: the curve starts on the right edge, ends on the bottom edge.
        mapCornerCurve(control, width, height, radius, CornerQuadrant.BottomEnd, curve)
        assertEquals(width, curve[0], 1e-4f)
        assertEquals(width, curve[2], 1e-4f)
        assertEquals(height, curve[11], 1e-4f)
        assertEquals(height, curve[13], 1e-4f)

        // Bottom-start: the curve starts on the bottom edge, ends on the left edge.
        mapCornerCurve(control, 0f, height, radius, CornerQuadrant.BottomStart, curve)
        assertEquals(height, curve[1], 1e-4f)
        assertEquals(height, curve[3], 1e-4f)
        assertEquals(0f, curve[10], 1e-4f)
        assertEquals(0f, curve[12], 1e-4f)
    }

    @Test
    fun theCornersFormAClosedWalkAroundTheRectangle() {
        val control = cornerControl(PrismShapes.exponentFor(0.6f))
        val radius = 20f
        val width = 200f
        val height = 100f
        val curve = FloatArray(CORNER_CURVE_POINT_COUNT)

        // The corners in the order the shape walks them.
        val walk = listOf(
            CornerQuadrant.TopEnd to (width to 0f),
            CornerQuadrant.BottomEnd to (width to height),
            CornerQuadrant.BottomStart to (0f to height),
            CornerQuadrant.TopStart to (0f to 0f),
        )

        val starts = ArrayList<Pair<Float, Float>>(walk.size)
        val ends = ArrayList<Pair<Float, Float>>(walk.size)
        for ((quadrant, vertex) in walk) {
            mapCornerCurve(control, vertex.first, vertex.second, radius, quadrant, curve)
            starts += curve[0] to curve[1]
            ends += curve[12] to curve[13]
        }

        for (index in walk.indices) {
            val next = (index + 1) % walk.size
            val from = ends[index]
            val to = starts[next]
            // The straight edge between two corners has to be axis aligned and
            // has to have the length of the side minus the two corner radii.
            val horizontal = abs(from.first - to.first) > 1e-3f
            val vertical = abs(from.second - to.second) > 1e-3f
            assertTrue("the edge must be straight", horizontal != vertical)
            if (horizontal) {
                assertEquals(width - 2 * radius, abs(from.first - to.first), 1e-3f)
                assertEquals(from.second, to.second, 1e-3f)
            } else {
                assertEquals(height - 2 * radius, abs(from.second - to.second), 1e-3f)
                assertEquals(from.first, to.first, 1e-3f)
            }
        }
    }

    @Test
    fun rtlMirrorsTheStartAndEndRadii() {
        val ltr = resolveRadii(1f, 2f, 3f, 4f, LayoutDirection.Ltr)
        assertEquals(1f, ltr.topLeft, 1e-6f)
        assertEquals(2f, ltr.topRight, 1e-6f)
        assertEquals(3f, ltr.bottomRight, 1e-6f)
        assertEquals(4f, ltr.bottomLeft, 1e-6f)

        val rtl = resolveRadii(1f, 2f, 3f, 4f, LayoutDirection.Rtl)
        assertEquals(2f, rtl.topLeft, 1e-6f)
        assertEquals(1f, rtl.topRight, 1e-6f)
        assertEquals(4f, rtl.bottomRight, 1e-6f)
        assertEquals(3f, rtl.bottomLeft, 1e-6f)
    }

    @Test
    fun oversizedRadiiAreScaledDownSoCornersCannotOverlap() {
        val radii = CornerRadii(topLeft = 100f, topRight = 100f, bottomRight = 100f, bottomLeft = 100f)
        val scaled = scaleRadii(radii, width = 100f, height = 100f)

        assertTrue(scaled.topLeft + scaled.topRight <= 100f + 1e-4f)
        assertTrue(scaled.bottomLeft + scaled.bottomRight <= 100f + 1e-4f)
        assertTrue(scaled.topLeft + scaled.bottomLeft <= 100f + 1e-4f)
        assertTrue(scaled.topRight + scaled.bottomRight <= 100f + 1e-4f)
        assertTrue(scaled.topLeft > 0f)
    }

    @Test
    fun radiiAreClampedToHalfOfTheShortestSide() {
        val radii = CornerRadii(topLeft = 500f, topRight = 10f, bottomRight = 10f, bottomLeft = 10f)
        val scaled = scaleRadii(radii, width = 40f, height = 400f)

        assertEquals(20f, scaled.topLeft, 1e-4f)
        assertEquals(10f, scaled.topRight, 1e-4f)
        assertTrue(scaled.topLeft + scaled.topRight <= 40f + 1e-4f)
        assertTrue(scaled.topLeft + scaled.bottomLeft <= 400f + 1e-4f)
    }

    @Test
    fun smallRadiiAreKeptAsTheyAre() {
        val radii = CornerRadii(topLeft = 4f, topRight = 8f, bottomRight = 0f, bottomLeft = 12f)
        val scaled = scaleRadii(radii, width = 200f, height = 200f)

        assertEquals(4f, scaled.topLeft, 1e-4f)
        assertEquals(8f, scaled.topRight, 1e-4f)
        assertEquals(0f, scaled.bottomRight, 1e-4f)
        assertEquals(12f, scaled.bottomLeft, 1e-4f)
    }

    @Test
    fun shapeKeepsTheRequestedRadiiAndSquareness() {
        val shape = SuperellipseShape(radius = 12.dp, squareness = 0.4f)
        assertEquals(12.dp, shape.topStartRadius)
        assertEquals(12.dp, shape.topEndRadius)
        assertEquals(12.dp, shape.bottomEndRadius)
        assertEquals(12.dp, shape.bottomStartRadius)
        assertEquals(PrismShapes.exponentFor(0.4f), shape.exponent, 1e-9)

        val mixed = SuperellipseShape(1.dp, 2.dp, 3.dp, 4.dp)
        assertEquals(1.dp, mixed.topStartRadius)
        assertEquals(2.dp, mixed.topEndRadius)
        assertEquals(3.dp, mixed.bottomEndRadius)
        assertEquals(4.dp, mixed.bottomStartRadius)
    }

    @Test
    fun shapeIsUsableAsAMaterialThemeCornerShape() {
        // MaterialTheme's `Shapes` only accepts `CornerBasedShape`s.
        val single: Shape = PrismShapes.continuous(8.dp)
        val perCorner: Shape = PrismShapes.continuous(1.dp, 2.dp, 3.dp, 4.dp)
        val direct: Shape = SuperellipseShape(8.dp)
        assertTrue(single is CornerBasedShape)
        assertTrue(perCorner is CornerBasedShape)
        assertTrue(direct is CornerBasedShape)
    }

    @Test
    fun copyingKeepsTheSquarenessAndTheCornerSizes() {
        val shape = SuperellipseShape(radius = 12.dp, squareness = 0.4f)
        val copy = shape.copy(topStart = CornerSize(4.dp))
        assertTrue(copy is SuperellipseShape)
        val copied = copy as SuperellipseShape
        assertEquals(4.dp, copied.topStartRadius)
        assertEquals(12.dp, copied.topEndRadius)
        assertEquals(0.4f, copied.squareness, 1e-6f)
    }

    // ------------------------------------------------------------------ helpers

    /** The two cubic Béziers of a superellipse quadrant, in the unit corner box. */
    private fun bezierSegments(control: CornerControl): List<Array<DoubleArray>> {
        // The very same points the path builder uses.
        val points = cornerCurvePoints(control)
        return listOf(
            arrayOf(
                doubleArrayOf(points[0].toDouble(), points[1].toDouble()),
                doubleArrayOf(points[2].toDouble(), points[3].toDouble()),
                doubleArrayOf(points[4].toDouble(), points[5].toDouble()),
                doubleArrayOf(points[6].toDouble(), points[7].toDouble()),
            ),
            arrayOf(
                doubleArrayOf(points[6].toDouble(), points[7].toDouble()),
                doubleArrayOf(points[8].toDouble(), points[9].toDouble()),
                doubleArrayOf(points[10].toDouble(), points[11].toDouble()),
                doubleArrayOf(points[12].toDouble(), points[13].toDouble()),
            ),
        )
    }

    /** Evaluates a cubic Bézier at [s] in `0..1`. */
    private fun cubicAt(segment: Array<DoubleArray>, s: Double): DoubleArray {
        val p0 = segment[0]
        val p1 = segment[1]
        val p2 = segment[2]
        val p3 = segment[3]
        val u = 1.0 - s
        val b0 = u * u * u
        val b1 = 3.0 * u * u * s
        val b2 = 3.0 * u * s * s
        val b3 = s * s * s
        return doubleArrayOf(
            b0 * p0[0] + b1 * p1[0] + b2 * p2[0] + b3 * p3[0],
            b0 * p0[1] + b1 * p1[1] + b2 * p2[1] + b3 * p3[1],
        )
    }

}
