package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
  @Query("SELECT * FROM bookmarks ORDER BY created_at DESC")
  fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks WHERE lesson_id = :lessonId LIMIT 1")
  fun observeBookmark(lessonId: String): Flow<BookmarkEntity?>

  @Query("SELECT * FROM bookmarks WHERE lesson_id = :lessonId LIMIT 1")
  suspend fun getBookmarkOnce(lessonId: String): BookmarkEntity?

  @Upsert
  suspend fun upsertBookmark(entity: BookmarkEntity)

  @Query("DELETE FROM bookmarks WHERE lesson_id = :lessonId")
  suspend fun deleteBookmark(lessonId: String)
}
