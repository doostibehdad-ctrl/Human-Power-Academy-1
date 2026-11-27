package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "reference_dependencies",
  foreignKeys = [
    ForeignKey(
      entity = ReferenceDocumentEntity::class,
      parentColumns = ["document_id"],
      childColumns = ["document_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["document_id"])],
)
data class ReferenceDependencyEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "document_id") val documentId: String,
  @ColumnInfo(name = "target_document_id") val targetDocumentId: String,
  @ColumnInfo(name = "required_version") val requiredVersion: String?,
  @ColumnInfo(name = "dependency_type") val dependencyType: String,
)
