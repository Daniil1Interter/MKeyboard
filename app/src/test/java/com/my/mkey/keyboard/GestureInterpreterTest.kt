package com.my.mkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GestureInterpreterTest {
    private val interpreter = GestureInterpreter()
    private val deadZone = 10f

    @Test
    fun movementInsideDeadZoneIsTap() {
        assertNull(interpreter.classify(3f, 4f, deadZone))
    }

    @Test
    fun cardinalAndDiagonalVectorsMapToEightDirections() {
        assertEquals(Direction.EAST, interpreter.classify(20f, 0f, deadZone))
        assertEquals(Direction.SOUTH_EAST, interpreter.classify(20f, 20f, deadZone))
        assertEquals(Direction.SOUTH, interpreter.classify(0f, 20f, deadZone))
        assertEquals(Direction.SOUTH_WEST, interpreter.classify(-20f, 20f, deadZone))
        assertEquals(Direction.WEST, interpreter.classify(-20f, 0f, deadZone))
        assertEquals(Direction.NORTH_WEST, interpreter.classify(-20f, -20f, deadZone))
        assertEquals(Direction.NORTH, interpreter.classify(0f, -20f, deadZone))
        assertEquals(Direction.NORTH_EAST, interpreter.classify(20f, -20f, deadZone))
    }

    @Test
    fun previousDirectionIsKeptInsideHysteresisBand() {
        val direction = interpreter.classify(
            deltaX = 20f,
            deltaY = 10f,
            deadZonePx = deadZone,
            previous = Direction.EAST,
        )
        assertEquals(Direction.EAST, direction)
    }
}
