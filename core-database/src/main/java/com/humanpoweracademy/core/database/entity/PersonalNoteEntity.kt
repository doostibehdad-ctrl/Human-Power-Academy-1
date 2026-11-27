package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "personal_notes",
  indices = [
    Index(value = ["lesson_id"]),
    Index(value = ["updated_at"]),
  ],
)
data class PersonalNoteEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
  @ColumnInfo(name = "lesson_id") val lessonId: String,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "note_text") val noteText: String,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
