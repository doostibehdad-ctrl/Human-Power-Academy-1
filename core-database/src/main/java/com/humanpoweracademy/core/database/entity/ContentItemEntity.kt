package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "content_items",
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
    Index(value = ["item_type", "stage_id"]),
    Index(value = ["parent_id"]),
  ],
)
data class ContentItemEntity(
  @PrimaryKey @ColumnInfo(name = "content_id") val contentId: String,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "item_type") val itemType: String,
  @ColumnInfo(name = "parent_id") val parentId: String?,
  @ColumnInfo(name = "stage_id") val stageId: String?,
  @ColumnInfo(name = "order_number") val orderNumber: Int,
  @ColumnInfo(name = "title") val title: String,
  @ColumnInfo(name = "description") val description: String,
  @ColumnInfo(name = "checksum") val checksum: String,
  @ColumnInfo(name = "raw_json_object") val rawJsonObject: String,
)
