package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Independent user learning progress record.
 * Intentionally has NO cascading foreign key to content_packages or content_items so
 * updates, rollbacks, and package removals never erase user progress.
 */
@Entity(
  tableName = "user_content_progress",
  indices = [Index(value = ["is_orphaned"])],
)
data class UserContentProgressEntity(
  @PrimaryKey @ColumnInfo(name = "content_id") val contentId: String,
  @ColumnInfo(name = "item_type") val itemType: String,
  @ColumnInfo(name = "progress_state") val progressState: String,
  @ColumnInfo(name = "note_text") val noteText: String?,
  @ColumnInfo(name = "score_percent") val scorePercent: Int?,
  @ColumnInfo(name = "is_orphaned") val isOrphaned: Boolean = false,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
