package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ContentPackageVersionEntity
import kotlinx.coroutines.flow.Flow

data class ContentPackageVersionProjection(
  val id: Long,
  val package_id: String,
  val package_version: String,
  val checksum: String,
  val imported_at: Long,
  val validation_status: String,
  val storage_relative_path: String,
  val byte_size: Long,
)

@Dao
interface ContentPackageVersionDao {
  @Query(
    """
    SELECT id, package_id, package_version, checksum, imported_at, validation_status, storage_relative_path, byte_size
    FROM content_package_versions
    WHERE package_id = :packageId
    ORDER BY imported_at DESC, id DESC
    """
  )
  fun observeVersionMetadataForPackage(
    packageId: String
  ): Flow<List<ContentPackageVersionProjection>>

  @Query(
    """
    SELECT id, package_id, package_version, checksum, imported_at, validation_status, storage_relative_path, byte_size
    FROM content_package_versions
    WHERE package_id = :packageId
    ORDER BY imported_at DESC, id DESC
    """
  )
  suspend fun getVersionMetadataOnce(packageId: String): List<ContentPackageVersionProjection>

  @Query(
    "SELECT * FROM content_package_versions WHERE package_id = :packageId AND package_version = :version LIMIT 1"
  )
  suspend fun getVersionFull(packageId: String, version: String): ContentPackageVersionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVersion(entity: ContentPackageVersionEntity)
}
