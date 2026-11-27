package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Phase 04 lesson-level progress persistence.
 * No cascading FK to content_packages or content_items so package updates/removals never erase progress.
 */
@Entity(
  tableName = "lesson_progress",
  indices = [
    Index(value = ["package_id"]),
    Index(value = ["status"]),
    Index(value = ["last_opened_at"]),
  ],
)
data class LessonProgressEntity(
  @PrimaryKey @ColumnInfo(name = "lesson_id") val lessonId: String,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "status") val status: String,
  @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long?,
  @ColumnInfo(name = "completed_at") val completedAt: Long?,
  @ColumnInfo(name = "reading_position") val readingPosition: Float,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
  @ColumnInfo(name = "is_orphaned") val isOrphaned: Boolean = false,
)
