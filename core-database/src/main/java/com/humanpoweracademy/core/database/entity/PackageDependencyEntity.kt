package com.humanpoweracademy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "package_dependencies",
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
data class PackageDependencyEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
  @ColumnInfo(name = "package_id") val packageId: String,
  @ColumnInfo(name = "target_id") val targetId: String,
  @ColumnInfo(name = "required_version") val requiredVersion: String?,
  @ColumnInfo(name = "dependency_type") val dependencyType: String,
)
