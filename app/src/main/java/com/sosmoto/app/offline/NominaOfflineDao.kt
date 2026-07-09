package com.sosmoto.app.offline

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NominaOfflineDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<NominaOfflineEntity>)

    @Query("SELECT * FROM nomina_offline WHERE rutaId = :rutaId ORDER BY nombreCompleto")
    fun observeByRuta(rutaId: String): Flow<List<NominaOfflineEntity>>

    @Query("DELETE FROM nomina_offline WHERE rutaId = :rutaId")
    suspend fun deleteByRuta(rutaId: String)

    @Query("DELETE FROM nomina_offline WHERE expiraAtMillis < :nowMillis")
    suspend fun purgeExpired(nowMillis: Long)
}
