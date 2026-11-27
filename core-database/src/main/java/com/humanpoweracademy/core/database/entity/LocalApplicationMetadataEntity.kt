package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_application_metadata")
data class LocalApplicationMetadataEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  @ColumnInfo(name = "schema_version") val schemaVersion: Int,
  @ColumnInfo(name = "architecture_phase") val architecturePhase: String,
  @ColumnInfo(name = "app_version_name") val appVersionName: String,
  @ColumnInfo(name = "created_at_epoch_millis") val createdAtEpochMillis: Long,
  @ColumnInfo(name = "last_opened_at_epoch_millis") val lastOpenedAtEpochMillis: Long,
  @ColumnInfo(name = "content_packages_imported_count") val contentPackagesImportedCount: Int = 0,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}
