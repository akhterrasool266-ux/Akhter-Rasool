package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WardrobeItem::class, UserModel::class, TryOnRecord::class],
    version = 1,
    exportSchema = false
)
abstract class MirrorDatabase : RoomDatabase() {
    abstract fun mirrorDao(): MirrorDao

    companion object {
        @Volatile
        private var INSTANCE: MirrorDatabase? = null

        fun getDatabase(context: Context): MirrorDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MirrorDatabase::class.java,
                    "mymirror_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
