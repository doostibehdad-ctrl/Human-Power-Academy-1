package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "content_validations",
  foreignKeys = [
    ForeignKey(
      entity = ContentPackageEntity::class,
      parentColumns = ["package_id"],
      childColumns = ["package_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["package_id"])],
)
data class ContentValidationEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "package_version") val packageVersion: String,
  @ColumnInfo(name = "rule_id") val ruleId: String,
  @ColumnInfo(name = "classification") val classification: String,
  @ColumnInfo(name = "severity") val severity: String,
  @ColumnInfo(name = "source_document_id") val sourceDocumentId: String?,
  @ColumnInfo(name = "field_path") val fieldPath: String?,
  @ColumnInfo(name = "message_fa") val messageFa: String,
  @ColumnInfo(name = "message_en") val messageEn: String,
  @ColumnInfo(name = "validated_at") val validatedAt: Long,
)
