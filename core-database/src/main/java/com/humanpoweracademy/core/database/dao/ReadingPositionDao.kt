package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.ReadingPositionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingPositionDao {
  @Query("SELECT * FROM reading_positions ORDER BY updated_at DESC")
  fun observeAllPositions(): Flow<List<ReadingPositionEntity>>

  @Query("SELECT * FROM reading_positions WHERE lesson_id = :lessonId LIMIT 1")
  fun observePosition(lessonId: String): Flow<ReadingPositionEntity?>

  @Query("SELECT * FROM reading_positions WHERE lesson_id = :lessonId LIMIT 1")
  suspend fun getPositionOnce(lessonId: String): ReadingPositionEntity?

  @Upsert
  suspend fun upsertPosition(entity: ReadingPositionEntity)
}
