package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ContentValidationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentValidationDao {
  @Query("SELECT * FROM content_validations WHERE package_id = :packageId ORDER BY id ASC")
  fun observeValidationsForPackage(packageId: String): Flow<List<ContentValidationEntity>>

  @Query("SELECT * FROM content_validations WHERE package_id = :packageId ORDER BY id ASC")
  suspend fun getValidationsForPackageOnce(packageId: String): List<ContentValidationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertValidations(entities: List<ContentValidationEntity>)

  @Query("DELETE FROM content_validations WHERE package_id = :packageId")
  suspend fun deleteValidationsForPackage(packageId: String)
}
