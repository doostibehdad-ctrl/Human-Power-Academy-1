package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.LessonProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonProgressDao {
  @Query("SELECT * FROM lesson_progress ORDER BY COALESCE(last_opened_at, updated_at) DESC")
  fun observeAllLessonProgress(): Flow<List<LessonProgressEntity>>

  @Query("SELECT * FROM lesson_progress WHERE lesson_id = :lessonId LIMIT 1")
  fun observeLessonProgress(lessonId: String): Flow<LessonProgressEntity?>

  @Query("SELECT * FROM lesson_progress WHERE lesson_id = :lessonId LIMIT 1")
  suspend fun getLessonProgressOnce(lessonId: String): LessonProgressEntity?

  @Query("SELECT * FROM lesson_progress ORDER BY COALESCE(last_opened_at, updated_at) DESC")
  suspend fun getAllLessonProgressOnce(): List<LessonProgressEntity>

  @Upsert
  suspend fun upsertLessonProgress(entity: LessonProgressEntity)

  @Query("UPDATE lesson_progress SET is_orphaned = :orphaned, updated_at = :updatedAt WHERE lesson_id IN (:lessonIds)")
  suspend fun setOrphanedForLessonIds(lessonIds: List<String>, orphaned: Boolean, updatedAt: Long)
}
