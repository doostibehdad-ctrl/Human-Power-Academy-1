package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "reference_document_versions",
  foreignKeys = [
    ForeignKey(
      entity = ReferenceDocumentEntity::class,
      parentColumns = ["document_id"],
      childColumns = ["document_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["document_id"]),
    Index(value = ["document_id", "version"], unique = true),
  ],
)
data class ReferenceDocumentVersionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "document_id") val documentId: String,
  @ColumnInfo(name = "version") val version: String,
  @ColumnInfo(name = "checksum") val checksum: String,
  @ColumnInfo(name = "imported_at") val importedAt: Long,
  @ColumnInfo(name = "validation_status") val validationStatus: String,
  @ColumnInfo(name = "storage_relative_path") val storageRelativePath: String,
  @ColumnInfo(name = "byte_size") val byteSize: Long,
  @ColumnInfo(name = "original_json_content") val originalJsonContent: String,
)
