package com.sosmoto.app.offline

import android.content.Context
import androidx.room.Room
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

object OfflineDatabaseProvider {
    @Volatile private var instance: SosMotoDatabase? = null

    fun get(context: Context): SosMotoDatabase {
        return instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }
    }

    private fun build(appContext: Context): SosMotoDatabase {
        SQLiteDatabase.loadLibs(appContext)
        val passphrase = OfflineCacheKeyStore.getOrCreatePassphrase(appContext)
        val factory = SupportFactory(passphrase)
        return Room.databaseBuilder(appContext, SosMotoDatabase::class.java, "sosmoto_offline.db")
            .openHelperFactory(factory)
            .build()
    }
}
