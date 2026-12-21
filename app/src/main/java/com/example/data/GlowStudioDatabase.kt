package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [ColorPresetEntity::class, ShapePresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GlowStudioDatabase : RoomDatabase() {
    abstract fun colorPresetDao(): ColorPresetDao
    abstract fun shapePresetDao(): ShapePresetDao

    companion object {
        @Volatile
        private var instance: GlowStudioDatabase? = null

        fun getInstance(context: Context): GlowStudioDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): GlowStudioDatabase {
            return Room.databaseBuilder(
                context,
                GlowStudioDatabase::class.java,
                "glowstudio_local.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            val database = getInstance(context)
                            val now = System.currentTimeMillis()
                            database.colorPresetDao().insertAll(
                                listOf(
                                    ColorPresetEntity(
                                        name = "Electric Cyan",
                                        hue = 188,
                                        saturation = 900,
                                        brightness = 1000,
                                        createdAt = now + 4
                                    ),
                                    ColorPresetEntity(
                                        name = "Violet Haze",
                                        hue = 266,
                                        saturation = 860,
                                        brightness = 900,
                                        createdAt = now + 3
                                    ),
                                    ColorPresetEntity(
                                        name = "Sunset Coral",
                                        hue = 14,
                                        saturation = 920,
                                        brightness = 950,
                                        createdAt = now + 2
                                    ),
                                    ColorPresetEntity(
                                        name = "Warm Amber",
                                        hue = 38,
                                        saturation = 880,
                                        brightness = 820,
                                        createdAt = now + 1
                                    )
                                )
                            )
                            database.shapePresetDao().insertAll(
                                listOf(
                                    ShapePresetEntity(
                                        name = "Starlight",
                                        pointsJson = ShapeGeometryCodec.encodePoints(
                                            ShapeGeometryCodec.starPoints()
                                        ),
                                        ledCount = 60,
                                        createdAt = now + 2
                                    ),
                                    ShapePresetEntity(
                                        name = "Frame Square",
                                        pointsJson = ShapeGeometryCodec.encodePoints(
                                            ShapeGeometryCodec.squarePoints()
                                        ),
                                        ledCount = 60,
                                        createdAt = now + 1
                                    )
                                )
                            )
                        }
                    }
                })
                .build()
        }
    }
}
