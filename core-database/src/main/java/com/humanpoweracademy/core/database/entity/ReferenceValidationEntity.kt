package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "reference_validations",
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
data class ReferenceValidationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "document_id") val documentId: String,
  @ColumnInfo(name = "document_version") val documentVersion: String,
  @ColumnInfo(name = "rule_id") val ruleId: String,
  @ColumnInfo(name = "classification") val classification: String,
  @ColumnInfo(name = "severity") val severity: String,
  @ColumnInfo(name = "source_document_id") val sourceDocumentId: String?,
  @ColumnInfo(name = "field_path") val fieldPath: String?,
  @ColumnInfo(name = "message_fa") val messageFa: String,
  @ColumnInfo(name = "message_en") val messageEn: String,
  @ColumnInfo(name = "validated_at") val validatedAt: Long,
)
