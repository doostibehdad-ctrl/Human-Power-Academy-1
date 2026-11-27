package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "content_packages")
data class ContentPackageEntity(
  @PrimaryKey @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "package_type") val packageType: String,
  @ColumnInfo(name = "package_role") val packageRole: String,
  @ColumnInfo(name = "schema_version") val schemaVersion: String,
  @ColumnInfo(name = "package_version") val packageVersion: String,
  @ColumnInfo(name = "language") val language: String,
  @ColumnInfo(name = "title") val title: String,
  @ColumnInfo(name = "description") val description: String,
  @ColumnInfo(name = "created_at") val createdAt: String,
  @ColumnInfo(name = "imported_at") val importedAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
  @ColumnInfo(name = "validation_status") val validationStatus: String,
  @ColumnInfo(name = "active_status") val activeStatus: Boolean,
  @ColumnInfo(name = "checksum") val checksum: String,
  @ColumnInfo(name = "storage_relative_path") val storageRelativePath: String,
  @ColumnInfo(name = "parts_count") val partsCount: Int,
  @ColumnInfo(name = "chapters_count") val chaptersCount: Int,
  @ColumnInfo(name = "lessons_count") val lessonsCount: Int,
  @ColumnInfo(name = "scenarios_count") val scenariosCount: Int,
  @ColumnInfo(name = "practices_count") val practicesCount: Int,
  @ColumnInfo(name = "exams_count") val examsCount: Int,
  @ColumnInfo(name = "sources_count") val sourcesCount: Int,
  @ColumnInfo(name = "is_update") val isUpdate: Boolean,
  @ColumnInfo(name = "replaces_package_id") val replacesPackageId: String?,
  @ColumnInfo(name = "content_ids_json") val contentIdsJson: String,
)
