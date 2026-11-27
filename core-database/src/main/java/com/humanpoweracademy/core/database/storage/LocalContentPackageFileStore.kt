package com.humanpoweracademy.core.database.storage

import android.content.Context
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * App-private durable storage for original imported educational content package JSON files.
 * Kept strictly separated from Reference Documents (`reference_documents/`).
 */
class LocalContentPackageFileStore(context: Context) {
  private val rootDir = File(context.applicationContext.filesDir, DIRECTORY_NAME)

  fun writePackageVersion(
    packageId: String,
    version: String,
    checksumSha256: String,
    jsonContent: String,
  ): StoredPackageFile {
    if (!rootDir.exists()) {
      rootDir.mkdirs()
    }
    val safePkgId = sanitizeToken(packageId)
    val safeVersion = sanitizeToken(version)
    val shortChecksum = checksumSha256.take(12).ifBlank { "000000000000" }
    val relativePath = "$DIRECTORY_NAME/${safePkgId}__v${safeVersion}__$shortChecksum.json"
    val targetFile = File(rootDir.parentFile, relativePath)
    val bytes = jsonContent.toByteArray(StandardCharsets.UTF_8)
    targetFile.writeBytes(bytes)
    return StoredPackageFile(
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

  private fun sanitizeToken(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "pkg" }

  data class StoredPackageFile(
    val relativePath: String,
    val byteSize: Long,
  )

  companion object {
    const val DIRECTORY_NAME = "content_packages"
  }
}
