package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.PersonalNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalNoteDao {
  @Query("SELECT * FROM personal_notes ORDER BY updated_at DESC, id DESC")
  fun observeAllNotes(): Flow<List<PersonalNoteEntity>>

  @Query("SELECT * FROM personal_notes WHERE lesson_id = :lessonId ORDER BY updated_at DESC, id DESC")
  fun observeNotesForLesson(lessonId: String): Flow<List<PersonalNoteEntity>>

  @Query("SELECT * FROM personal_notes WHERE id = :noteId LIMIT 1")
  suspend fun getNoteByIdOnce(noteId: Long): PersonalNoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNote(entity: PersonalNoteEntity): Long

  @Query("UPDATE personal_notes SET note_text = :noteText, updated_at = :updatedAt WHERE id = :noteId")
  suspend fun updateNoteText(noteId: Long, noteText: String, updatedAt: Long)

  @Query("DELETE FROM personal_notes WHERE id = :noteId")
  suspend fun deleteNoteById(noteId: Long)
}
