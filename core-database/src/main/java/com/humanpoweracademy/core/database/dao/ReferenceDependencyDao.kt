package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ReferenceDependencyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenceDependencyDao {
  @Query("SELECT * FROM reference_dependencies WHERE document_id = :documentId ORDER BY target_document_id ASC")
  fun observeDependenciesForDocument(documentId: String): Flow<List<ReferenceDependencyEntity>>

  @Query("SELECT * FROM reference_dependencies")
  fun observeAllDependencies(): Flow<List<ReferenceDependencyEntity>>

  @Query("SELECT * FROM reference_dependencies WHERE document_id = :documentId")
  suspend fun getDependenciesOnce(documentId: String): List<ReferenceDependencyEntity>

  @Query("DELETE FROM reference_dependencies WHERE document_id = :documentId")
  suspend fun deleteDependenciesForDocument(documentId: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDependencies(entities: List<ReferenceDependencyEntity>)
}
