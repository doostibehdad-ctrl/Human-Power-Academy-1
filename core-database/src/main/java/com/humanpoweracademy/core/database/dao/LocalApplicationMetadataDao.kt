package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.LocalApplicationMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalApplicationMetadataDao {
  @Query("SELECT * FROM local_application_metadata WHERE id = :id LIMIT 1")
  fun observeMetadata(id: Int = LocalApplicationMetadataEntity.SINGLETON_ID): Flow<LocalApplicationMetadataEntity?>

  @Query("SELECT * FROM local_application_metadata WHERE id = :id LIMIT 1")
  suspend fun getMetadataOnce(id: Int = LocalApplicationMetadataEntity.SINGLETON_ID): LocalApplicationMetadataEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMetadata(entity: LocalApplicationMetadataEntity)

  @Query("UPDATE local_application_metadata SET last_opened_at_epoch_millis = :timestamp WHERE id = :id")
  suspend fun updateLastOpened(
    timestamp: Long,
    id: Int = LocalApplicationMetadataEntity.SINGLETON_ID,
  )
}
