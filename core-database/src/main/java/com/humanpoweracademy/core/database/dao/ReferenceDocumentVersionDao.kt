package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ReferenceDocumentVersionEntity
import kotlinx.coroutines.flow.Flow

data class ReferenceVersionMetadataProjection(
  val id: Long,
  val document_id: String,
  val version: String,
  val checksum: String,
  val imported_at: Long,
  val validation_status: String,
  val storage_relative_path: String,
  val byte_size: Long,
)

@Dao
interface ReferenceDocumentVersionDao {
  @Query(
    """
    SELECT id, document_id, version, checksum, imported_at, validation_status, storage_relative_path, byte_size
    FROM reference_document_versions
    WHERE document_id = :documentId
    ORDER BY imported_at DESC, id DESC
    """
  )
  fun observeVersionMetadataForDocument(
    documentId: String
  ): Flow<List<ReferenceVersionMetadataProjection>>

  @Query(
    """
    SELECT id, document_id, version, checksum, imported_at, validation_status, storage_relative_path, byte_size
    FROM reference_document_versions
    WHERE document_id = :documentId
    ORDER BY imported_at DESC, id DESC
    """
  )
  suspend fun getVersionMetadataOnce(documentId: String): List<ReferenceVersionMetadataProjection>

  @Query(
    "SELECT * FROM reference_document_versions WHERE document_id = :documentId AND version = :version LIMIT 1"
  )
  suspend fun getVersionFull(documentId: String, version: String): ReferenceDocumentVersionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVersion(entity: ReferenceDocumentVersionEntity)
}
