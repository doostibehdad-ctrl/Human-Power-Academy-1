package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ReferenceValidationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenceValidationDao {
  @Query("SELECT * FROM reference_validations WHERE document_id = :documentId ORDER BY id ASC")
  fun observeValidationsForDocument(documentId: String): Flow<List<ReferenceValidationEntity>>

  @Query("SELECT * FROM reference_validations WHERE document_id = :documentId")
  suspend fun getValidationsOnce(documentId: String): List<ReferenceValidationEntity>

  @Query("DELETE FROM reference_validations WHERE document_id = :documentId")
  suspend fun deleteValidationsForDocument(documentId: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertValidations(entities: List<ReferenceValidationEntity>)
}
