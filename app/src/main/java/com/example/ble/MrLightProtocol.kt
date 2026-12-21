package com.example.ble

import java.util.UUID
import kotlin.math.max
import kotlin.math.sin

/**
 * Protocol decoded from MR Light:
 * frame = [0xBC, cmd, len, payload..., 0x55], written to service FFF0 / characteristic FFF3.
 */
object MrLightProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("0000FFF0-0000-1000-8000-00805f9b34fb")
    val CHARACTERISTIC_UUID: UUID = UUID.fromString("0000FFF3-0000-1000-8000-00805f9b34fb")

    const val MIN_POINTS = 8
    const val MAX_POINTS = 300
    const val MIN_LINES = 1
    const val MAX_LINES = 16
    const val MIN_BRIGHTNESS = 3
    const val MAX_BRIGHTNESS = 1000
    const val MIN_MODE = 0
    const val MAX_MODE = 100
    const val MIN_SPEED = 1
    const val MAX_SPEED = 100

    fun frame(cmd: Int, vararg params: Int): ByteArray {
        val bytes = ByteArray(params.size + 4)
        bytes[0] = 0xBC.toByte()
        bytes[1] = cmd.toByte()
        bytes[2] = params.size.toByte()
        for (i in params.indices) {
            bytes[3 + i] = params[i].toByte()
        }
        bytes[bytes.size - 1] = 0x55
        return bytes
    }

    fun power(on: Boolean): ByteArray = frame(1, if (on) 1 else 0)

    fun lines(count: Int): ByteArray = frame(2, count.coerceIn(MIN_LINES, MAX_LINES))

    fun points(count: Int): ByteArray {
        val clamped = count.coerceIn(MIN_POINTS, MAX_POINTS)
        return frame(3, clamped shr 8, clamped and 255)
    }

    fun color(hue: Int, saturation: Int): ByteArray {
        val h = hue.coerceIn(0, 360)
        val s = saturation.coerceIn(0, 1000)
        return frame(4, h shr 8, h and 255, s shr 8, s and 255, 0, 0)
    }

    fun brightness(value: Int): ByteArray {
        val v = value.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        return frame(5, v shr 8, v and 255, 0, 0, 0, 0)
    }

    fun mode(index: Int): ByteArray {
        val i = index.coerceIn(MIN_MODE, MAX_MODE)
        return frame(6, i / 255, i % 255)
    }

    fun direction(reversed: Boolean): ByteArray = frame(7, if (reversed) 1 else 0)

    fun speed(value: Int): ByteArray = frame(8, value.coerceIn(MIN_SPEED, MAX_SPEED))

    /**
     * Checks whether the raw BLE advertisement record matches the MR Light signature (0x22, 0x20).
     */
    fun matchesSignature(scanRecordBytes: ByteArray?): Boolean {
        if (scanRecordBytes == null || scanRecordBytes.isEmpty()) return false
        val len = scanRecordBytes[0].toInt() and 0xFF
        return len + 4 < scanRecordBytes.size &&
            (scanRecordBytes[len + 3].toInt() and 0xFF) == 0x22 &&
            (scanRecordBytes[len + 4].toInt() and 0xFF) == 0x20
    }
}

enum class LedAnimation(val id: Int, val label: String, val subtitle: String) {
    OFF(0, "Off", "Static color or hardware mode"),
    RAINBOW_WAVE(1, "Rainbow Wave", "Smooth flowing spectrum"),
    BREATHE(2, "Breathe", "Gentle ambient pulse"),
    COMET_CHASE(3, "Comet Chase", "Bright sweeping head & tail"),
    TWINKLE(4, "Twinkle", "Sparkling random highlights")
}

/**
 * Returns [hue 0..360, sat 0..1, value 0..1] for LED [index] out of [count] at elapsed [time].
 */
fun computeLedEffect(
    animation: LedAnimation,
    index: Int,
    count: Int,
    time: Float,
    baseHue: Float
): FloatArray {
    if (count <= 0) return floatArrayOf(baseHue, 1f, 1f)
    val u = index / count.toFloat()
    return when (animation) {
        LedAnimation.OFF -> floatArrayOf(baseHue, 1f, 1f)
        LedAnimation.RAINBOW_WAVE -> floatArrayOf((time * 60f + u * 360f) % 360f, 1f, 1f)
        LedAnimation.BREATHE -> floatArrayOf(baseHue, 1f, 0.5f + 0.5f * sin(time * 2f))
        LedAnimation.COMET_CHASE -> {
            val phase = (((time * 0.5f - u) % 1f) + 1f) % 1f
            floatArrayOf(baseHue, 1f, max(0.05f, 1f - phase * 5f))
        }
        LedAnimation.TWINKLE -> {
            val r = ((index * 7919 + (time * 3f).toInt() * 104729) % 100) / 100f
            floatArrayOf(baseHue, 1f, if (r < 0.2f) 1f else 0.08f)
        }
    }
}
