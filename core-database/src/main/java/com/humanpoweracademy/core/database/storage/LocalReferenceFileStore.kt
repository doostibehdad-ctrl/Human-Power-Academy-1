package com.humanpoweracademy.core.database.storage

import android.content.Context
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * App-private durable storage for original imported JSON reference files.
 * Stores deterministic relative paths instead of temporary SAF URIs.
 */
class LocalReferenceFileStore(context: Context) {
  private val rootDir = File(context.applicationContext.filesDir, DIRECTORY_NAME)

  fun writeJsonVersion(
    documentId: String,
    version: String,
    checksumSha256: String,
    jsonContent: String,
  ): StoredReferenceFile {
    if (!rootDir.exists()) {
      rootDir.mkdirs()
    }
    val safeDocId = sanitizeToken(documentId)
    val safeVersion = sanitizeToken(version)
    val shortChecksum = checksumSha256.take(12).ifBlank { "000000000000" }
    val relativePath = "$DIRECTORY_NAME/${safeDocId}__v${safeVersion}__$shortChecksum.json"
    val targetFile = File(rootDir.parentFile, relativePath)
    val bytes = jsonContent.toByteArray(StandardCharsets.UTF_8)
    targetFile.writeBytes(bytes)
    return StoredReferenceFile(
      relativePath = relativePath,
      byteSize = bytes.size.toLong(),
    )
  }

  fun readJson(relativePath: String): String? {
    val baseDir = rootDir.parentFile ?: return null
    val targetFile = File(baseDir, relativePath)
    if (!targetFile.exists() || !targetFile.isFile) return null
    return targetFile.readText(StandardCharsets.UTF_8)
  }

  fun deleteRelativePaths(relativePaths: Collection<String>) {
    val baseDir = rootDir.parentFile ?: return
    relativePaths.forEach { path ->
      val file = File(baseDir, path)
      if (file.exists() && file.isFile) {
        file.delete()
      }
    }
  }

  fun isInitialSeedCompleted(): Boolean = File(rootDir, SEED_MARKER_FILE).exists()

  fun markInitialSeedCompleted() {
    if (!rootDir.exists()) {
      rootDir.mkdirs()
    }
    File(rootDir, SEED_MARKER_FILE).writeText("seeded_v2", StandardCharsets.UTF_8)
  }

  private fun sanitizeToken(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "doc" }

  data class StoredReferenceFile(
    val relativePath: String,
    val byteSize: Long,
  )

  companion object {
    const val DIRECTORY_NAME = "reference_documents"
    private const val SEED_MARKER_FILE = ".initial_seed_v2.done"
  }
}
