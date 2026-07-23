package com.my.mkey.keyboard

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

class GestureInterpreter(
    private val hysteresisDegrees: Float = 8f,
) {
    fun classify(
        deltaX: Float,
        deltaY: Float,
        deadZonePx: Float,
        previous: Direction? = null,
    ): Direction? {
        if (hypot(deltaX, deltaY) < deadZonePx) return null

        val angle = normalize(Math.toDegrees(atan2(deltaY, deltaX).toDouble()).toFloat())
        if (previous != null) {
            val previousCenter = centerAngle(previous)
            if (angularDistance(angle, previousCenter) <= 22.5f + hysteresisDegrees) {
                return previous
            }
        }

        val sector = (((angle + 22.5f) / 45f).toInt()) % 8
        return when (sector) {
            0 -> Direction.EAST
            1 -> Direction.SOUTH_EAST
            2 -> Direction.SOUTH
            3 -> Direction.SOUTH_WEST
            4 -> Direction.WEST
            5 -> Direction.NORTH_WEST
            6 -> Direction.NORTH
            else -> Direction.NORTH_EAST
        }
    }

    private fun centerAngle(direction: Direction): Float = when (direction) {
        Direction.EAST -> 0f
        Direction.SOUTH_EAST -> 45f
        Direction.SOUTH -> 90f
        Direction.SOUTH_WEST -> 135f
        Direction.WEST -> 180f
        Direction.NORTH_WEST -> 225f
        Direction.NORTH -> 270f
        Direction.NORTH_EAST -> 315f
    }

    private fun angularDistance(first: Float, second: Float): Float {
        val raw = abs(first - second) % 360f
        return minOf(raw, 360f - raw)
    }

    private fun normalize(angle: Float): Float {
        val normalized = angle % 360f
        return if (normalized < 0f) normalized + 360f else normalized
    }
}
