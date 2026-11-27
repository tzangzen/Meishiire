package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImageRotationTest {

    @Test
    fun testCalculateNextRotation_cycle() {
        assertEquals(90, CardImageRotation.calculateNextRotation(0))
        assertEquals(180, CardImageRotation.calculateNextRotation(90))
        assertEquals(270, CardImageRotation.calculateNextRotation(180))
        assertEquals(0, CardImageRotation.calculateNextRotation(270))
        assertEquals(90, CardImageRotation.calculateNextRotation(360))
    }

    @Test
    fun testCalculateNextRotation_fourClicksReturnToOrigin() {
        var angle = 0
        repeat(4) {
            angle = CardImageRotation.calculateNextRotation(angle)
        }
        assertEquals(0, angle)
    }

    @Test
    fun testCalculatePreviousRotation_cycle() {
        assertEquals(270, CardImageRotation.calculatePreviousRotation(0))
        assertEquals(180, CardImageRotation.calculatePreviousRotation(270))
        assertEquals(90, CardImageRotation.calculatePreviousRotation(180))
        assertEquals(0, CardImageRotation.calculatePreviousRotation(90))
        assertEquals(270, CardImageRotation.calculatePreviousRotation(360))
        assertEquals(180, CardImageRotation.calculatePreviousRotation(-90))
    }

    @Test
    fun testCalculatePreviousRotation_fourClicksReturnToOrigin() {
        var angle = 0
        repeat(4) {
            angle = CardImageRotation.calculatePreviousRotation(angle)
        }
        assertEquals(0, angle)
    }

    @Test
    fun testCalculateNextAndPrevious_invertible() {
        val initial = 90
        val next = CardImageRotation.calculateNextRotation(initial)
        assertEquals(initial, CardImageRotation.calculatePreviousRotation(next))
    }

    @Test
    fun testMapExifOrientationToDegrees() {
        assertEquals(0f, CardImageRotation.mapExifOrientationToDegrees(1), 0.01f)
        assertEquals(90f, CardImageRotation.mapExifOrientationToDegrees(6), 0.01f)
        assertEquals(180f, CardImageRotation.mapExifOrientationToDegrees(3), 0.01f)
        assertEquals(270f, CardImageRotation.mapExifOrientationToDegrees(8), 0.01f)
        assertEquals(0f, CardImageRotation.mapExifOrientationToDegrees(0), 0.01f)
    }

    @Test
    fun testComputeEffectiveRotation() {
        assertEquals(90f, CardImageRotation.computeEffectiveRotation(1, 90), 0.01f)
        assertEquals(180f, CardImageRotation.computeEffectiveRotation(6, 90), 0.01f)
        assertEquals(0f, CardImageRotation.computeEffectiveRotation(8, 90), 0.01f)
    }
}
