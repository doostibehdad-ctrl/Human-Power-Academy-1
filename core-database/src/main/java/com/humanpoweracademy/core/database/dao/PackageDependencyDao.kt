package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.PackageDependencyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PackageDependencyDao {
  @Query("SELECT * FROM package_dependencies ORDER BY package_id ASC, id ASC")
  fun observeAllDependencies(): Flow<List<PackageDependencyEntity>>

  @Query("SELECT * FROM package_dependencies WHERE package_id = :packageId ORDER BY id ASC")
  fun observeDependenciesForPackage(packageId: String): Flow<List<PackageDependencyEntity>>

  @Query("SELECT * FROM package_dependencies ORDER BY package_id ASC, id ASC")
  suspend fun getAllDependenciesOnce(): List<PackageDependencyEntity>

  @Query("SELECT * FROM package_dependencies WHERE package_id = :packageId ORDER BY id ASC")
  suspend fun getDependenciesForPackageOnce(packageId: String): List<PackageDependencyEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDependencies(dependencies: List<PackageDependencyEntity>)

  @Query("DELETE FROM package_dependencies WHERE package_id = :packageId")
  suspend fun deleteDependenciesForPackage(packageId: String)
}
