package com.pogoquicky.app.gesture

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ThrowPreset(val shortLabel: String, val displayName: String) {
    CLOSE("C", "Close"),
    MID("M", "Mid"),
    FAR("F", "Far")
}

data class TouchSample(
    val xRatio: Float,
    val yRatio: Float,
    val timeMs: Long
)

data class ThrowPath(
    val samples: List<TouchSample>
) {
    val durationMs: Long
        get() = if (samples.size >= 2) {
            (samples.last().timeMs - samples.first().timeMs).coerceAtLeast(60L)
        } else {
            120L
        }

    fun toJson(): String {
        val arr = JSONArray()
        for (s in samples) {
            val obj = JSONObject()
            obj.put("x", s.xRatio.toDouble())
            obj.put("y", s.yRatio.toDouble())
            obj.put("t", s.timeMs)
            arr.put(obj)
        }
        return arr.toString()
    }

    companion object {
        fun fromJson(raw: String): ThrowPath? {
            return try {
                val arr = JSONArray(raw)
                if (arr.length() < 2) return null
                val list = ArrayList<TouchSample>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        TouchSample(
                            xRatio = o.getDouble("x").toFloat(),
                            yRatio = o.getDouble("y").toFloat(),
                            timeMs = o.getLong("t")
                        )
                    )
                }
                ThrowPath(list)
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Downsample a recorded gesture so Android Path stays smooth & lightweight.
         */
        fun normalizeRecorded(rawSamples: List<TouchSample>): ThrowPath? {
            if (rawSamples.size < 2) return null
            val t0 = rawSamples.first().timeMs
            val shifted = rawSamples.map {
                TouchSample(
                    xRatio = it.xRatio.coerceIn(0.01f, 0.99f),
                    yRatio = it.yRatio.coerceIn(0.01f, 0.99f),
                    timeMs = (it.timeMs - t0).coerceAtLeast(0L)
                )
            }
            if (shifted.size <= 48) return ThrowPath(shifted)

            // Keep first, last, and evenly spaced interior points
            val step = (shifted.size - 1).toFloat() / 47f
            val result = ArrayList<TouchSample>(48)
            for (i in 0 until 47) {
                val idx = (i * step).toInt().coerceIn(0, shifted.lastIndex)
                result.add(shifted[idx])
            }
            result.add(shifted.last())
            return ThrowPath(result)
        }

        /**
         * Generates a realistic curveball spin + diagonal release for Close / Mid / Far presets.
         * Counter-clockwise spin curves right -> release diagonally up-left.
         * Clockwise spin curves left -> release diagonally up-right.
         */
        fun generateCurveballPreset(
            preset: ThrowPreset,
            startX: Float,
            startY: Float,
            clockwise: Boolean
        ): ThrowPath {
            val samples = ArrayList<TouchSample>()
            val spinDurationMs = 340L
            val spinSteps = 22
            val radiusX = 0.085f
            val radiusY = 0.045f
            val totalAngle = 1.65 * 2.0 * PI // ~1.65 rotations to guarantee curveball charge
            val dir = if (clockwise) 1.0 else -1.0

            val centerX = startX
            val centerY = (startY - radiusY * 0.6f).coerceIn(0.55f, 0.90f)

            // Start right on the Poké Ball
            samples.add(TouchSample(startX, startY, 0L))

            for (i in 1..spinSteps) {
                val frac = i.toFloat() / spinSteps
                val angle = (PI / 2.0) + dir * totalAngle * frac
                val x = (centerX + radiusX * cos(angle).toFloat()).coerceIn(0.08f, 0.92f)
                val y = (centerY + radiusY * sin(angle).toFloat()).coerceIn(0.45f, 0.94f)
                val t = (spinDurationMs * frac).toLong()
                samples.add(TouchSample(x, y, t))
            }

            // Release flick parameters by distance (fast upward sweep for Unity throw physics)
            val (targetX, targetY, flickMs) = when (preset) {
                ThrowPreset.CLOSE -> Triple(
                    if (clockwise) 0.70f else 0.30f,
                    0.50f,
                    125L
                )
                ThrowPreset.MID -> Triple(
                    if (clockwise) 0.74f else 0.26f,
                    0.34f,
                    115L
                )
                ThrowPreset.FAR -> Triple(
                    if (clockwise) 0.78f else 0.22f,
                    0.18f,
                    105L
                )
            }

            val lastSpin = samples.last()
            val flickSteps = 8
            for (i in 1..flickSteps) {
                val frac = i.toFloat() / flickSteps
                // Slight ease-out curve for natural flick
                val x = lastSpin.xRatio + (targetX - lastSpin.xRatio) * frac
                val y = lastSpin.yRatio + (targetY - lastSpin.yRatio) * frac
                val t = spinDurationMs + (flickMs * frac).toLong()
                samples.add(TouchSample(x.coerceIn(0.05f, 0.95f), y.coerceIn(0.08f, 0.95f), t))
            }

            return ThrowPath(samples)
        }
    }
}
