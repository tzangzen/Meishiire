package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CropQuadTest {

    @Test
    fun initialCorners_isValid() {
        val corners = CropQuad.initialCorners(800f, 500f)
        assertTrue(CropQuad.isValid(corners))
    }

    @Test
    fun swappedRightCorners_crossed_isInvalid() {
        val crossed = listOf(
            CropPoint(0f, 0f),
            CropPoint(800f, 500f),
            CropPoint(800f, 0f),
            CropPoint(0f, 500f)
        )
        assertFalse(CropQuad.isValid(crossed))
    }

    @Test
    fun topRightPulledInside_concave_isInvalid() {
        val concave = listOf(
            CropPoint(0f, 0f),
            CropPoint(200f, 300f),
            CropPoint(800f, 500f),
            CropPoint(0f, 500f)
        )
        assertFalse(CropQuad.isValid(concave))
    }

    @Test
    fun reversedOrder_mirrored_isInvalid() {
        val reversed = listOf(
            CropPoint(0f, 0f),
            CropPoint(0f, 500f),
            CropPoint(800f, 500f),
            CropPoint(800f, 0f)
        )
        assertFalse(CropQuad.isValid(reversed))
    }

    @Test
    fun threePointsCollinear_isInvalid() {
        val collinear = listOf(
            CropPoint(0f, 0f),
            CropPoint(400f, 0f),
            CropPoint(800f, 0f),
            CropPoint(0f, 500f)
        )
        assertFalse(CropQuad.isValid(collinear))
    }

    @Test
    fun tooSmall50x50_isInvalid() {
        val small = CropQuad.initialCorners(50f, 50f)
        assertFalse(CropQuad.isValid(small))
    }

    @Test
    fun clamp_outOfBounds_clampedToImageRect() {
        assertEquals(CropPoint(0f, 0f), CropQuad.clamp(-25f, -10f, 800f, 500f))
        assertEquals(CropPoint(800f, 500f), CropQuad.clamp(950f, 620f, 800f, 500f))
        assertEquals(CropPoint(120f, 340f), CropQuad.clamp(120f, 340f, 800f, 500f))
    }

    @Test
    fun outputSize_trapezoid_usesLongerOppositeSides() {
        val trapezoid = listOf(
            CropPoint(100f, 0f),
            CropPoint(400f, 0f),
            CropPoint(700f, 400f),
            CropPoint(0f, 400f)
        )
        assertTrue(CropQuad.isValid(trapezoid))
        assertEquals(Pair(700, 500), CropQuad.outputSize(trapezoid))
    }

    @Test
    fun rotateCw_initialCorners_matchesSwappedDimensions() {
        val rotated = CropQuad.rotateCw(CropQuad.initialCorners(800f, 500f), 500f)
        assertEquals(CropQuad.initialCorners(500f, 800f), rotated)
        assertTrue(CropQuad.isValid(rotated))
    }

    @Test
    fun rotateCw_fourTimes_returnsOriginalAndRemainsValid() {
        val quad = listOf(
            CropPoint(60f, 40f),
            CropPoint(720f, 90f),
            CropPoint(760f, 460f),
            CropPoint(30f, 410f)
        )
        assertTrue(CropQuad.isValid(quad))

        val r1 = CropQuad.rotateCw(quad, 500f)
        assertTrue(CropQuad.isValid(r1))
        val r2 = CropQuad.rotateCw(r1, 800f)
        assertTrue(CropQuad.isValid(r2))
        val r3 = CropQuad.rotateCw(r2, 500f)
        assertTrue(CropQuad.isValid(r3))
        val r4 = CropQuad.rotateCw(r3, 800f)
        assertTrue(CropQuad.isValid(r4))

        assertEquals(quad, r4)
    }

    @Test
    fun rotateCw_mapsSpecificPointAndReordersCorners() {
        val quad = listOf(
            CropPoint(100f, 50f),
            CropPoint(700f, 80f),
            CropPoint(750f, 420f),
            CropPoint(120f, 400f)
        )
        val rotated = CropQuad.rotateCw(quad, 500f)

        assertEquals(CropPoint(100f, 120f), rotated[0])
        assertEquals(CropPoint(450f, 100f), rotated[1])
        assertEquals(CropPoint(420f, 700f), rotated[2])
        assertEquals(CropPoint(80f, 750f), rotated[3])
        assertTrue(CropQuad.isValid(rotated))
    }
}
