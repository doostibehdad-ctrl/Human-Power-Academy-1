package com.humanpoweracademy.core.model

/**
 * Official 7-stage structural roadmap of HUMAN POWER ACADEMY.
 * In Phase 01 these represent navigation & structural placeholders without invented lesson content.
 */
enum class AscentStage(
  val stableId: String,
  val orderIndex: Int,
  val englishCode: String,
  val persianTitle: String,
  val englishTitle: String,
) {
  SEE(
    stableId = "ASCENT_01_SEE",
    orderIndex = 1,
    englishCode = "SEE",
    persianTitle = "دیدن",
    englishTitle = "See",
  ),
  UNDERSTAND(
    stableId = "ASCENT_02_UNDERSTAND",
    orderIndex = 2,
    englishCode = "UNDERSTAND",
    persianTitle = "فهمیدن",
    englishTitle = "Understand",
  ),
  CONNECT(
    stableId = "ASCENT_03_CONNECT",
    orderIndex = 3,
    englishCode = "CONNECT",
    persianTitle = "ارتباط برقرار کردن",
    englishTitle = "Connect",
  ),
  INFLUENCE(
    stableId = "ASCENT_04_INFLUENCE",
    orderIndex = 4,
    englishCode = "INFLUENCE",
    persianTitle = "اثر گذاشتن",
    englishTitle = "Influence",
  ),
  NAVIGATE(
    stableId = "ASCENT_05_NAVIGATE",
    orderIndex = 5,
    englishCode = "NAVIGATE",
    persianTitle = "مدیریت موقعیتهای دشوار",
    englishTitle = "Navigate",
  ),
  INTEGRATE(
    stableId = "ASCENT_06_INTEGRATE",
    orderIndex = 6,
    englishCode = "INTEGRATE",
    persianTitle = "ترکیب مهارتها",
    englishTitle = "Integrate",
  ),
  MASTERY(
    stableId = "ASCENT_07_MASTERY",
    orderIndex = 7,
    englishCode = "MASTERY",
    persianTitle = "تسلط",
    englishTitle = "Mastery",
  );

  val formattedOrder: String
    get() = orderIndex.toString().padStart(2, '0')

  companion object {
    fun fromStableId(id: String?): AscentStage? =
      if (id == null) null else entries.firstOrNull { it.stableId == id }
  }
}
