package com.humanpoweracademy.core.model

enum class AppThemeMode(val storageKey: String) {
  DARK_OBSIDIAN("obsidian_dark"),
  DARK_GRAPHITE("graphite_dark"),
  LIGHT_EDITORIAL("light_editorial");

  companion object {
    fun fromKey(key: String?): AppThemeMode =
      entries.firstOrNull { it.storageKey == key } ?: DARK_OBSIDIAN
  }
}
