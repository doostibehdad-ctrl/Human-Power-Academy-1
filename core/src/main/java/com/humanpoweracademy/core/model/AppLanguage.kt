package com.humanpoweracademy.core.model

enum class AppLanguage(
  val code: String,
  val isRtl: Boolean,
) {
  PERSIAN(code = "fa", isRtl = true),
  ENGLISH(code = "en", isRtl = false);

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PERSIAN
  }
}
