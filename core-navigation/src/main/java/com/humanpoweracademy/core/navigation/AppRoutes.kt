package com.humanpoweracademy.core.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
  @Serializable data object Splash : AppRoute

  @Serializable data object Home : AppRoute

  @Serializable data object Ascent : AppRoute

  @Serializable data object Library : AppRoute

  @Serializable data object Practice : AppRoute

  @Serializable data object Progress : AppRoute

  @Serializable data object Settings : AppRoute

  @Serializable data class StageDetail(val stageId: String) : AppRoute

  @Serializable data class ChapterBrowser(
    val stageId: String? = null,
    val chapterId: String? = null,
  ) : AppRoute

  @Serializable data class LessonReader(val lessonId: String) : AppRoute

  @Serializable data class StoryViewer(
    val storyId: String? = null,
    val lessonId: String? = null,
  ) : AppRoute

  @Serializable data object Bookmarks : AppRoute

  @Serializable data class PersonalNotes(val lessonId: String? = null) : AppRoute

  @Serializable data object ReadingPreferences : AppRoute
}

enum class PrimaryDestination(
  val route: AppRoute,
  val testTag: String,
) {
  HOME(route = AppRoute.Home, testTag = "nav_tab_home"),
  ASCENT(route = AppRoute.Ascent, testTag = "nav_tab_ascent"),
  LIBRARY(route = AppRoute.Library, testTag = "nav_tab_library"),
  PRACTICE(route = AppRoute.Practice, testTag = "nav_tab_practice"),
  PROGRESS(route = AppRoute.Progress, testTag = "nav_tab_progress"),
}
