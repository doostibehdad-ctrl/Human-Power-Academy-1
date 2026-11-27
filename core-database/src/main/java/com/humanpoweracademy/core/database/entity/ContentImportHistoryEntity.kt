package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "content_import_history",
  indices = [Index(value = ["package_id"]), Index(value = ["occurred_at"])],
)
data class ContentImportHistoryEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "package_version") val packageVersion: String,
  @ColumnInfo(name = "operation_type") val operationType: String,
  @ColumnInfo(name = "result") val result: String,
  @ColumnInfo(name = "error_count") val errorCount: Int,
  @ColumnInfo(name = "warning_count") val warningCount: Int,
  @ColumnInfo(name = "summary_fa") val summaryFa: String,
  @ColumnInfo(name = "summary_en") val summaryEn: String,
  @ColumnInfo(name = "details_json") val detailsJson: String,
  @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)
