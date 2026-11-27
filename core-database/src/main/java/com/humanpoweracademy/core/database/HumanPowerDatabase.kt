package com.humanpoweracademy.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.humanpoweracademy.core.database.dao.ApplicationSettingsDao
import com.humanpoweracademy.core.database.dao.BookmarkDao
import com.humanpoweracademy.core.database.dao.ContentImportHistoryDao
import com.humanpoweracademy.core.database.dao.ContentItemDao
import com.humanpoweracademy.core.database.dao.ContentPackageDao
import com.humanpoweracademy.core.database.dao.ContentPackageVersionDao
import com.humanpoweracademy.core.database.dao.ContentValidationDao
import com.humanpoweracademy.core.database.dao.LessonProgressDao
import com.humanpoweracademy.core.database.dao.LocalApplicationMetadataDao
import com.humanpoweracademy.core.database.dao.PackageDependencyDao
import com.humanpoweracademy.core.database.dao.PersonalNoteDao
import com.humanpoweracademy.core.database.dao.ReadingPositionDao
import com.humanpoweracademy.core.database.dao.ReadingPreferenceDao
import com.humanpoweracademy.core.database.dao.ReferenceDependencyDao
import com.humanpoweracademy.core.database.dao.ReferenceDocumentDao
import com.humanpoweracademy.core.database.dao.ReferenceDocumentVersionDao
import com.humanpoweracademy.core.database.dao.ReferenceValidationDao
import com.humanpoweracademy.core.database.dao.UserContentProgressDao
import com.humanpoweracademy.core.database.entity.ApplicationSettingsEntity
import com.humanpoweracademy.core.database.entity.BookmarkEntity
import com.humanpoweracademy.core.database.entity.ContentImportHistoryEntity
import com.humanpoweracademy.core.database.entity.ContentItemEntity
import com.humanpoweracademy.core.database.entity.ContentPackageEntity
import com.humanpoweracademy.core.database.entity.ContentPackageVersionEntity
import com.humanpoweracademy.core.database.entity.ContentValidationEntity
import com.humanpoweracademy.core.database.entity.LessonProgressEntity
import com.humanpoweracademy.core.database.entity.LocalApplicationMetadataEntity
import com.humanpoweracademy.core.database.entity.PackageDependencyEntity
import com.humanpoweracademy.core.database.entity.PersonalNoteEntity
import com.humanpoweracademy.core.database.entity.ReadingPositionEntity
import com.humanpoweracademy.core.database.entity.ReadingPreferenceEntity
import com.humanpoweracademy.core.database.entity.ReferenceDependencyEntity
import com.humanpoweracademy.core.database.entity.ReferenceDocumentEntity
import com.humanpoweracademy.core.database.entity.ReferenceDocumentVersionEntity
import com.humanpoweracademy.core.database.entity.ReferenceValidationEntity
import com.humanpoweracademy.core.database.entity.UserContentProgressEntity
import com.humanpoweracademy.core.database.migration.DatabaseMigrations

@Database(
  entities = [
    ApplicationSettingsEntity::class,
    LocalApplicationMetadataEntity::class,
    ReferenceDocumentEntity::class,
    ReferenceDocumentVersionEntity::class,
    ReferenceDependencyEntity::class,
    ReferenceValidationEntity::class,
    ContentPackageEntity::class,
    ContentPackageVersionEntity::class,
    ContentItemEntity::class,
    PackageDependencyEntity::class,
    ContentImportHistoryEntity::class,
    ContentValidationEntity::class,
    UserContentProgressEntity::class,
    LessonProgressEntity::class,
    BookmarkEntity::class,
    PersonalNoteEntity::class,
    ReadingPositionEntity::class,
    ReadingPreferenceEntity::class,
  ],
  version = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
  exportSchema = false,
)
abstract class HumanPowerDatabase : RoomDatabase() {
  abstract fun applicationSettingsDao(): ApplicationSettingsDao

  abstract fun localApplicationMetadataDao(): LocalApplicationMetadataDao

  abstract fun referenceDocumentDao(): ReferenceDocumentDao

  abstract fun referenceDocumentVersionDao(): ReferenceDocumentVersionDao

  abstract fun referenceDependencyDao(): ReferenceDependencyDao

  abstract fun referenceValidationDao(): ReferenceValidationDao

  abstract fun contentPackageDao(): ContentPackageDao

  abstract fun contentPackageVersionDao(): ContentPackageVersionDao

  abstract fun contentItemDao(): ContentItemDao

  abstract fun packageDependencyDao(): PackageDependencyDao

  abstract fun contentImportHistoryDao(): ContentImportHistoryDao

  abstract fun contentValidationDao(): ContentValidationDao

  abstract fun userContentProgressDao(): UserContentProgressDao

  abstract fun lessonProgressDao(): LessonProgressDao

  abstract fun bookmarkDao(): BookmarkDao

  abstract fun personalNoteDao(): PersonalNoteDao

  abstract fun readingPositionDao(): ReadingPositionDao

  abstract fun readingPreferenceDao(): ReadingPreferenceDao
}
