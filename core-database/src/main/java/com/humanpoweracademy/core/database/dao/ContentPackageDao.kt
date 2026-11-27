package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.ContentPackageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentPackageDao {
  @Query("SELECT * FROM content_packages ORDER BY updated_at DESC, package_id ASC")
  fun observeAllPackages(): Flow<List<ContentPackageEntity>>

  @Query("SELECT * FROM content_packages WHERE package_id = :packageId LIMIT 1")
  fun observePackageById(packageId: String): Flow<ContentPackageEntity?>

  @Query("SELECT * FROM content_packages ORDER BY updated_at DESC, package_id ASC")
  suspend fun getAllPackagesOnce(): List<ContentPackageEntity>

  @Query("SELECT * FROM content_packages WHERE package_id = :packageId LIMIT 1")
  suspend fun getPackageOnce(packageId: String): ContentPackageEntity?

  @Query("SELECT COUNT(*) FROM content_packages")
  suspend fun countPackages(): Int

  @Upsert
  suspend fun upsertPackage(entity: ContentPackageEntity)

  @Query("UPDATE content_packages SET active_status = :active, updated_at = :updatedAt WHERE package_id = :packageId")
  suspend fun setActiveStatus(packageId: String, active: Boolean, updatedAt: Long)

  @Query("DELETE FROM content_packages WHERE package_id = :packageId")
  suspend fun deletePackageById(packageId: String)
}
