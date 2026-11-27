package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ApplicationSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ApplicationSettingsDao {
  @Query("SELECT * FROM application_settings WHERE id = :id LIMIT 1")
  fun observeSettings(id: Int = ApplicationSettingsEntity.SINGLETON_ID): Flow<ApplicationSettingsEntity?>

  @Query("SELECT * FROM application_settings WHERE id = :id LIMIT 1")
  suspend fun getSettingsOnce(id: Int = ApplicationSettingsEntity.SINGLETON_ID): ApplicationSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSettings(entity: ApplicationSettingsEntity)
}
