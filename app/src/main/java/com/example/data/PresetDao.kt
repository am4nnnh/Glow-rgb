package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ColorPresetDao {
    @Query("SELECT * FROM color_presets ORDER BY createdAt DESC")
    fun getAllColorPresets(): Flow<List<ColorPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertColorPreset(preset: ColorPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<ColorPresetEntity>)

    @Query("DELETE FROM color_presets WHERE id = :id")
    suspend fun deleteColorPresetById(id: Int)
}

@Dao
interface ShapePresetDao {
    @Query("SELECT * FROM shape_presets ORDER BY createdAt DESC")
    fun getAllShapePresets(): Flow<List<ShapePresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShapePreset(preset: ShapePresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<ShapePresetEntity>)

    @Query("DELETE FROM shape_presets WHERE id = :id")
    suspend fun deleteShapePresetById(id: Int)
}
