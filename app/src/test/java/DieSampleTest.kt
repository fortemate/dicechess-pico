package com.fortemate.picochess.ui

import org.junit.Assert.*
import org.junit.Test

class DieSampleTest {
    @Test
    fun tiltedDieInRecordedBotRollCannotCountEvenIfStationary() {
        val tilted = DieSample(0, -.15079246f, -.5844341f + .508f, .25547856f)
        assertFalse(tilted.restingAfter(tilted))
        assertEquals(listOf("tilted", "height"), tilted.diagnosis(tilted))
        val flat = DieSample(3, .1721058f, -.605447f + .508f, -.18451625f)
        assertTrue(flat.restingAfter(flat))
        assertTrue(flat.diagnosis(flat).isEmpty())
    }

    @Test
    fun requiresTwoMatchingSamplesOnFelt() {
        val die = DieSample(4, 0f, -.0975f, 0f)
        assertFalse(die.restingAfter(null))
        assertFalse(die.restingAfter(die.copy(face = 5)))
        assertFalse(die.restingAfter(die.copy(x = .0006f)))
        assertFalse(die.copy(z = .27f).restingAfter(die.copy(z = .27f)))
        assertFalse(die.copy(y = -.09f).restingAfter(die))
        assertTrue(die.restingAfter(die.copy(z = .0005f)))
    }
}
