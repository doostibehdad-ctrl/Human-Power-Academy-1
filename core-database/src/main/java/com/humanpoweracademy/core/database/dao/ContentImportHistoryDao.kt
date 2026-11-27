package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ContentImportHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentImportHistoryDao {
  @Query("SELECT * FROM content_import_history ORDER BY occurred_at DESC, id DESC")
  fun observeAllHistory(): Flow<List<ContentImportHistoryEntity>>

  @Query("SELECT * FROM content_import_history ORDER BY occurred_at DESC, id DESC")
  suspend fun getAllHistoryOnce(): List<ContentImportHistoryEntity>

  @Insert
  suspend fun insertEntry(entry: ContentImportHistoryEntity): Long
}
