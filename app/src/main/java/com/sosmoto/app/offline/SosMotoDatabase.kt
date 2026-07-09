package com.sosmoto.app.offline

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [NominaOfflineEntity::class], version = 1, exportSchema = false)
abstract class SosMotoDatabase : RoomDatabase() {
    abstract fun nominaOfflineDao(): NominaOfflineDao
}
