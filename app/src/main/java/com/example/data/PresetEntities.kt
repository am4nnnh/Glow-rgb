package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class NormalizedPoint(val x: Float, val y: Float)

@Entity(tableName = "color_presets")
data class ColorPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val hue: Int,
    val saturation: Int,
    val brightness: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shape_presets")
data class ShapePresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val pointsJson: String,
    val ledCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

object ShapeGeometryCodec {
    fun encodePoints(points: List<NormalizedPoint>): String {
        val arr = JSONArray()
        points.forEach { pt ->
            val obj = JSONObject()
            obj.put("x", pt.x.toDouble())
            obj.put("y", pt.y.toDouble())
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodePoints(json: String): List<NormalizedPoint> {
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { index ->
                val obj = arr.getJSONObject(index)
                NormalizedPoint(
                    x = obj.getDouble("x").toFloat().coerceIn(0f, 1f),
                    y = obj.getDouble("y").toFloat().coerceIn(0f, 1f)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun starPoints(): List<NormalizedPoint> = List(10) { k ->
        val angle = -PI / 2 + k * PI / 5
        val radius = if (k % 2 == 0) 1.0 else 0.4
        NormalizedPoint(
            x = (0.5 + 0.42 * radius * cos(angle)).toFloat(),
            y = (0.5 + 0.42 * radius * sin(angle)).toFloat()
        )
    }

    fun squarePoints(): List<NormalizedPoint> = listOf(
        NormalizedPoint(0.16f, 0.16f),
        NormalizedPoint(0.84f, 0.16f),
        NormalizedPoint(0.84f, 0.84f),
        NormalizedPoint(0.16f, 0.84f)
    )
}
