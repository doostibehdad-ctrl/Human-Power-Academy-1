package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.humanpoweracademy.core.learning.ReadingContentWidth
import com.humanpoweracademy.core.learning.ReadingLineSpacing
import com.humanpoweracademy.core.learning.ReadingTextSize
import com.humanpoweracademy.core.learning.ReadingThemePreference

@Entity(tableName = "reading_preferences")
data class ReadingPreferenceEntity(
  @PrimaryKey @ColumnInfo(name = "id") val id: Int = SINGLETON_ID,
  @ColumnInfo(name = "text_size") val textSize: String = ReadingTextSize.MEDIUM.storageKey,
  @ColumnInfo(name = "line_spacing") val lineSpacing: String = ReadingLineSpacing.COMFORTABLE.storageKey,
  @ColumnInfo(name = "reading_theme") val readingTheme: String = ReadingThemePreference.FOLLOW_APP.storageKey,
  @ColumnInfo(name = "content_width") val contentWidth: String = ReadingContentWidth.BALANCED.storageKey,
  @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}
