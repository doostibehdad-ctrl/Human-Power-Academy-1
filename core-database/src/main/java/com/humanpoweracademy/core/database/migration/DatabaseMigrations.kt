package com.humanpoweracademy.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit non-destructive Room migration foundation.
 *
 * - v1 -> v2 (Phase 02): Adds Reference Registry, Version History, Dependency, and Validation tables.
 * - v2 -> v3 (Phase 03): Adds Content Package Management, Hierarchical Content Items, Dependencies,
 *   Import Audit History, Validations, and Non-Cascading User Content Progress tables.
 * - Existing user data and Reference Registry tables are preserved intact.
 */
object DatabaseMigrations {
  const val CURRENT_SCHEMA_VERSION = 4

  val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reference_documents` (
            `document_id` TEXT NOT NULL,
            `document_type` TEXT NOT NULL,
            `category` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `version` TEXT NOT NULL,
            `language` TEXT NOT NULL,
            `imported_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            `validation_status` TEXT NOT NULL,
            `active_status` INTEGER NOT NULL,
            `checksum` TEXT NOT NULL,
            `format_name` TEXT,
            `schema_version` TEXT,
            `template_type` TEXT,
            `storage_relative_path` TEXT NOT NULL,
            PRIMARY KEY(`document_id`)
          )
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reference_document_versions` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `document_id` TEXT NOT NULL,
            `version` TEXT NOT NULL,
            `checksum` TEXT NOT NULL,
            `imported_at` INTEGER NOT NULL,
            `validation_status` TEXT NOT NULL,
            `storage_relative_path` TEXT NOT NULL,
            `byte_size` INTEGER NOT NULL,
            `original_json_content` TEXT NOT NULL,
            FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_reference_document_versions_document_id` ON `reference_document_versions` (`document_id`)"
        )
        db.execSQL(
          "CREATE UNIQUE INDEX IF NOT EXISTS `index_reference_document_versions_document_id_version` ON `reference_document_versions` (`document_id`, `version`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reference_dependencies` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `document_id` TEXT NOT NULL,
            `target_document_id` TEXT NOT NULL,
            `required_version` TEXT,
            `dependency_type` TEXT NOT NULL,
            FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_reference_dependencies_document_id` ON `reference_dependencies` (`document_id`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reference_validations` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `document_id` TEXT NOT NULL,
            `document_version` TEXT NOT NULL,
            `rule_id` TEXT NOT NULL,
            `classification` TEXT NOT NULL,
            `severity` TEXT NOT NULL,
            `source_document_id` TEXT,
            `field_path` TEXT,
            `message_fa` TEXT NOT NULL,
            `message_en` TEXT NOT NULL,
            `validated_at` INTEGER NOT NULL,
            FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_reference_validations_document_id` ON `reference_validations` (`document_id`)"
        )

        db.execSQL(
          "UPDATE `local_application_metadata` SET `schema_version` = 2, `architecture_phase` = 'PHASE_02_JSON_AND_REFERENCE' WHERE `id` = 1"
        )
      }
    }

  val MIGRATION_2_3: Migration =
    object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `content_packages` (
            `package_id` TEXT NOT NULL,
            `package_type` TEXT NOT NULL,
            `package_role` TEXT NOT NULL,
            `schema_version` TEXT NOT NULL,
            `package_version` TEXT NOT NULL,
            `language` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `description` TEXT NOT NULL,
            `created_at` TEXT NOT NULL,
            `imported_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            `validation_status` TEXT NOT NULL,
            `active_status` INTEGER NOT NULL,
            `checksum` TEXT NOT NULL,
            `storage_relative_path` TEXT NOT NULL,
            `parts_count` INTEGER NOT NULL,
            `chapters_count` INTEGER NOT NULL,
            `lessons_count` INTEGER NOT NULL,
            `scenarios_count` INTEGER NOT NULL,
            `practices_count` INTEGER NOT NULL,
            `exams_count` INTEGER NOT NULL,
            `sources_count` INTEGER NOT NULL,
            `is_update` INTEGER NOT NULL,
            `replaces_package_id` TEXT,
            `content_ids_json` TEXT NOT NULL,
            PRIMARY KEY(`package_id`)
          )
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `content_package_versions` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `package_id` TEXT NOT NULL,
            `package_version` TEXT NOT NULL,
            `checksum` TEXT NOT NULL,
            `imported_at` INTEGER NOT NULL,
            `validation_status` TEXT NOT NULL,
            `storage_relative_path` TEXT NOT NULL,
            `byte_size` INTEGER NOT NULL,
            `original_json_content` TEXT NOT NULL,
            FOREIGN KEY(`package_id`) REFERENCES `content_packages`(`package_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_package_versions_package_id` ON `content_package_versions` (`package_id`)"
        )
        db.execSQL(
          "CREATE UNIQUE INDEX IF NOT EXISTS `index_content_package_versions_package_id_package_version` ON `content_package_versions` (`package_id`, `package_version`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `content_items` (
            `content_id` TEXT NOT NULL,
            `package_id` TEXT NOT NULL,
            `item_type` TEXT NOT NULL,
            `parent_id` TEXT,
            `stage_id` TEXT,
            `order_number` INTEGER NOT NULL,
            `title` TEXT NOT NULL,
            `description` TEXT NOT NULL,
            `checksum` TEXT NOT NULL,
            `raw_json_object` TEXT NOT NULL,
            PRIMARY KEY(`content_id`),
            FOREIGN KEY(`package_id`) REFERENCES `content_packages`(`package_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_items_package_id` ON `content_items` (`package_id`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_items_item_type_stage_id` ON `content_items` (`item_type`, `stage_id`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_items_parent_id` ON `content_items` (`parent_id`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `package_dependencies` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `package_id` TEXT NOT NULL,
            `target_id` TEXT NOT NULL,
            `required_version` TEXT,
            `dependency_type` TEXT NOT NULL,
            FOREIGN KEY(`package_id`) REFERENCES `content_packages`(`package_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_package_dependencies_package_id` ON `package_dependencies` (`package_id`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `content_import_history` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `package_id` TEXT NOT NULL,
            `package_version` TEXT NOT NULL,
            `operation_type` TEXT NOT NULL,
            `result` TEXT NOT NULL,
            `error_count` INTEGER NOT NULL,
            `warning_count` INTEGER NOT NULL,
            `summary_fa` TEXT NOT NULL,
            `summary_en` TEXT NOT NULL,
            `details_json` TEXT NOT NULL,
            `occurred_at` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_import_history_package_id` ON `content_import_history` (`package_id`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_import_history_occurred_at` ON `content_import_history` (`occurred_at`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `content_validations` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `package_id` TEXT NOT NULL,
            `package_version` TEXT NOT NULL,
            `rule_id` TEXT NOT NULL,
            `classification` TEXT NOT NULL,
            `severity` TEXT NOT NULL,
            `source_document_id` TEXT,
            `field_path` TEXT,
            `message_fa` TEXT NOT NULL,
            `message_en` TEXT NOT NULL,
            `validated_at` INTEGER NOT NULL,
            FOREIGN KEY(`package_id`) REFERENCES `content_packages`(`package_id`) ON UPDATE NO ACTION ON DELETE CASCADE
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_content_validations_package_id` ON `content_validations` (`package_id`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `user_content_progress` (
            `content_id` TEXT NOT NULL,
            `item_type` TEXT NOT NULL,
            `progress_state` TEXT NOT NULL,
            `note_text` TEXT,
            `score_percent` INTEGER,
            `is_orphaned` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`content_id`)
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_user_content_progress_is_orphaned` ON `user_content_progress` (`is_orphaned`)"
        )

        db.execSQL(
          "UPDATE `local_application_metadata` SET `schema_version` = 3, `architecture_phase` = 'PHASE_03_CONTENT_MANAGEMENT' WHERE `id` = 1"
        )
      }
    }

  val MIGRATION_3_4: Migration =
    object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `lesson_progress` (
            `lesson_id` TEXT NOT NULL,
            `package_id` TEXT NOT NULL,
            `status` TEXT NOT NULL,
            `last_opened_at` INTEGER,
            `completed_at` INTEGER,
            `reading_position` REAL NOT NULL,
            `updated_at` INTEGER NOT NULL,
            `is_orphaned` INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(`lesson_id`)
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_lesson_progress_package_id` ON `lesson_progress` (`package_id`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_lesson_progress_status` ON `lesson_progress` (`status`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_lesson_progress_last_opened_at` ON `lesson_progress` (`last_opened_at`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `bookmarks` (
            `lesson_id` TEXT NOT NULL,
            `package_id` TEXT NOT NULL,
            `title_snapshot` TEXT NOT NULL,
            `stage_id` TEXT,
            `created_at` INTEGER NOT NULL,
            PRIMARY KEY(`lesson_id`)
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_bookmarks_created_at` ON `bookmarks` (`created_at`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `personal_notes` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `lesson_id` TEXT NOT NULL,
            `package_id` TEXT NOT NULL,
            `note_text` TEXT NOT NULL,
            `created_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_personal_notes_lesson_id` ON `personal_notes` (`lesson_id`)"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_personal_notes_updated_at` ON `personal_notes` (`updated_at`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reading_positions` (
            `lesson_id` TEXT NOT NULL,
            `package_id` TEXT NOT NULL,
            `scroll_index` INTEGER NOT NULL,
            `scroll_offset` INTEGER NOT NULL,
            `progress_fraction` REAL NOT NULL,
            `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`lesson_id`)
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_reading_positions_updated_at` ON `reading_positions` (`updated_at`)"
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `reading_preferences` (
            `id` INTEGER NOT NULL,
            `text_size` TEXT NOT NULL,
            `line_spacing` TEXT NOT NULL,
            `reading_theme` TEXT NOT NULL,
            `content_width` TEXT NOT NULL,
            `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent()
        )
        db.execSQL(
          """
          INSERT OR IGNORE INTO `reading_preferences` (`id`, `text_size`, `line_spacing`, `reading_theme`, `content_width`, `updated_at`)
          VALUES (1, 'medium', 'comfortable', 'follow_app', 'balanced', 0)
          """.trimIndent()
        )

        db.execSQL(
          "UPDATE `local_application_metadata` SET `schema_version` = 4, `architecture_phase` = 'PHASE_04_EDUCATIONAL_EXPERIENCE' WHERE `id` = 1"
        )
      }
    }

  val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
