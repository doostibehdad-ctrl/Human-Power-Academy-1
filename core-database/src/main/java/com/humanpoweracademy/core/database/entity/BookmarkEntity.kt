package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "bookmarks",
  indices = [Index(value = ["created_at"])],
)
data class BookmarkEntity(
  @PrimaryKey @ColumnInfo(name = "lesson_id") val lessonId: String,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "title_snapshot") val titleSnapshot: String,
  @ColumnInfo(name = "stage_id") val stageId: String?,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)
