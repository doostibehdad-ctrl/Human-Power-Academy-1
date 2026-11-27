package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.UserContentProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserContentProgressDao {
  @Query("SELECT * FROM user_content_progress ORDER BY updated_at DESC")
  fun observeAllProgress(): Flow<List<UserContentProgressEntity>>

  @Query("SELECT * FROM user_content_progress WHERE is_orphaned = 1 ORDER BY updated_at DESC")
  fun observeOrphanedProgress(): Flow<List<UserContentProgressEntity>>

  @Query("SELECT * FROM user_content_progress ORDER BY updated_at DESC")
  suspend fun getAllProgressOnce(): List<UserContentProgressEntity>

  @Query("SELECT * FROM user_content_progress WHERE content_id IN (:contentIds)")
  suspend fun getProgressForContentIds(contentIds: List<String>): List<UserContentProgressEntity>

  @Upsert
  suspend fun upsertProgress(entity: UserContentProgressEntity)

  @Query("UPDATE user_content_progress SET is_orphaned = :orphaned, updated_at = :updatedAt WHERE content_id IN (:contentIds)")
  suspend fun setOrphanedForContentIds(contentIds: List<String>, orphaned: Boolean, updatedAt: Long)
}
