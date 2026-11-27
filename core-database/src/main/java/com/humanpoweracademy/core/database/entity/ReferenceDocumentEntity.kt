package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reference_documents")
data class ReferenceDocumentEntity(
  @PrimaryKey @ColumnInfo(name = "document_id") val documentId: String,
  @ColumnInfo(name = "document_type") val documentType: String,
  @ColumnInfo(name = "category") val category: String,
  @ColumnInfo(name = "title") val title: String,
  @ColumnInfo(name = "version") val version: String,
  @ColumnInfo(name = "language") val language: String,
  @ColumnInfo(name = "imported_at") val importedAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
  @ColumnInfo(name = "validation_status") val validationStatus: String,
  @ColumnInfo(name = "active_status") val activeStatus: Boolean,
  @ColumnInfo(name = "checksum") val checksum: String,
  @ColumnInfo(name = "format_name") val formatName: String?,
  @ColumnInfo(name = "schema_version") val schemaVersion: String?,
  @ColumnInfo(name = "template_type") val templateType: String?,
  @ColumnInfo(name = "storage_relative_path") val storageRelativePath: String,
)
