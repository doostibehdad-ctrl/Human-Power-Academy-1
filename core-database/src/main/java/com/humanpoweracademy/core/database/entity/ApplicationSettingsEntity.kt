package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "application_settings")
data class ApplicationSettingsEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  @ColumnInfo(name = "language_code") val languageCode: String,
  @ColumnInfo(name = "theme_mode_key") val themeModeKey: String,
  @ColumnInfo(name = "updated_at_epoch_millis") val updatedAtEpochMillis: Long,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}
