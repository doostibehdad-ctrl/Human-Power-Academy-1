package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.ReferenceDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenceDocumentDao {
  @Query("SELECT * FROM reference_documents ORDER BY updated_at DESC, document_id ASC")
  fun observeAllDocuments(): Flow<List<ReferenceDocumentEntity>>

  @Query("SELECT * FROM reference_documents WHERE document_id = :documentId LIMIT 1")
  fun observeDocumentById(documentId: String): Flow<ReferenceDocumentEntity?>

  @Query("SELECT * FROM reference_documents WHERE active_status = 1 ORDER BY document_id ASC")
  suspend fun getActiveDocumentsOnce(): List<ReferenceDocumentEntity>

  @Query("SELECT * FROM reference_documents ORDER BY document_id ASC")
  suspend fun getAllDocumentsOnce(): List<ReferenceDocumentEntity>

  @Query("SELECT * FROM reference_documents WHERE document_id = :documentId LIMIT 1")
  suspend fun getDocumentOnce(documentId: String): ReferenceDocumentEntity?

  @Upsert
  suspend fun upsertDocument(entity: ReferenceDocumentEntity)

  @Query("UPDATE reference_documents SET active_status = :active, updated_at = :updatedAt WHERE document_id = :documentId")
  suspend fun setActiveStatus(documentId: String, active: Boolean, updatedAt: Long)

  @Query("DELETE FROM reference_documents WHERE document_id = :documentId")
  suspend fun deleteDocumentById(documentId: String)
}
