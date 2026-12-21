package com.example.data

import kotlinx.coroutines.flow.Flow

class GlowStudioRepository(
    private val colorPresetDao: ColorPresetDao,
    private val shapePresetDao: ShapePresetDao,
    private val preferences: DevicePreferences
) {
    val colorPresets: Flow<List<ColorPresetEntity>> = colorPresetDao.getAllColorPresets()
    val shapePresets: Flow<List<ShapePresetEntity>> = shapePresetDao.getAllShapePresets()
    val deviceSettings: Flow<DeviceSettings> = preferences.settingsFlow

    suspend fun saveColorPreset(name: String, hue: Int, saturation: Int, brightness: Int) {
        colorPresetDao.insertColorPreset(
            ColorPresetEntity(
                name = name.trim(),
                hue = hue.coerceIn(0, 360),
                saturation = saturation.coerceIn(0, 1000),
                brightness = brightness.coerceIn(3, 1000)
            )
        )
    }

    suspend fun deleteColorPreset(id: Int) {
        colorPresetDao.deleteColorPresetById(id)
    }

    suspend fun saveShapePreset(name: String, points: List<NormalizedPoint>, ledCount: Int) {
        shapePresetDao.insertShapePreset(
            ShapePresetEntity(
                name = name.trim(),
                pointsJson = ShapeGeometryCodec.encodePoints(points),
                ledCount = ledCount.coerceIn(8, 300)
            )
        )
    }

    suspend fun deleteShapePreset(id: Int) {
        shapePresetDao.deleteShapePresetById(id)
    }

    suspend fun saveLastDevice(address: String, name: String) {
        preferences.saveLastDevice(address, name)
    }

    suspend fun clearLastDevice() {
        preferences.clearLastDevice()
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        preferences.setAutoReconnect(enabled)
    }

    suspend fun saveLedCount(count: Int) {
        preferences.saveLedCount(count)
    }

    suspend fun saveStrandLines(lines: Int) {
        preferences.saveStrandLines(lines)
    }
}
