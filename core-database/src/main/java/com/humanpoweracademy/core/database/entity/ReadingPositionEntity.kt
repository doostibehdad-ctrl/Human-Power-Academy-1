package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "reading_positions",
  indices = [Index(value = ["updated_at"])],
)
data class ReadingPositionEntity(
  @PrimaryKey @ColumnInfo(name = "lesson_id") val lessonId: String,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "scroll_index") val scrollIndex: Int,
  @ColumnInfo(name = "scroll_offset") val scrollOffset: Int,
  @ColumnInfo(name = "progress_fraction") val progressFraction: Float,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
