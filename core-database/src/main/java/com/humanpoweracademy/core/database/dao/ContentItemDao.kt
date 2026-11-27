package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.humanpoweracademy.core.database.entity.ContentItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentItemDao {
  @Query("SELECT * FROM content_items ORDER BY order_number ASC, content_id ASC")
  fun observeAllItems(): Flow<List<ContentItemEntity>>

  @Query("SELECT * FROM content_items WHERE package_id = :packageId ORDER BY order_number ASC, content_id ASC")
  fun observeItemsForPackage(packageId: String): Flow<List<ContentItemEntity>>

  @Query("SELECT * FROM content_items ORDER BY order_number ASC, content_id ASC")
  suspend fun getAllItemsOnce(): List<ContentItemEntity>

  @Query("SELECT * FROM content_items WHERE package_id = :packageId ORDER BY order_number ASC, content_id ASC")
  suspend fun getItemsForPackageOnce(packageId: String): List<ContentItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertItems(items: List<ContentItemEntity>)

  @Query("DELETE FROM content_items WHERE package_id = :packageId")
  suspend fun deleteItemsForPackage(packageId: String)
}
