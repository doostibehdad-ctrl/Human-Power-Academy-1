package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "content_package_versions",
  foreignKeys = [
    ForeignKey(
      entity = ContentPackageEntity::class,
      parentColumns = ["package_id"],
      childColumns = ["package_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["package_id"]),
    Index(value = ["package_id", "package_version"], unique = true),
  ],
)
data class ContentPackageVersionEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "package_version") val packageVersion: String,
  @ColumnInfo(name = "checksum") val checksum: String,
  @ColumnInfo(name = "imported_at") val importedAt: Long,
  @ColumnInfo(name = "validation_status") val validationStatus: String,
  @ColumnInfo(name = "storage_relative_path") val storageRelativePath: String,
  @ColumnInfo(name = "byte_size") val byteSize: Long,
  @ColumnInfo(name = "original_json_content") val originalJsonContent: String,
)
