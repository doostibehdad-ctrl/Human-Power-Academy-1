package com.humanpoweracademy.core.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController

fun NavHostController.navigateToPrimaryDestination(destination: PrimaryDestination) {
  navigate(destination.route) {
    popUpTo(AppRoute.Home) {
      saveState = true
    }
    launchSingleTop = true
    restoreState = true
  }
}

fun NavHostController.navigateToSettings() {
  navigate(AppRoute.Settings) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToStageDetail(stageId: String) {
  navigate(AppRoute.StageDetail(stageId = stageId)) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToChapterBrowser(stageId: String? = null, chapterId: String? = null) {
  navigate(AppRoute.ChapterBrowser(stageId = stageId, chapterId = chapterId)) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToLessonReader(lessonId: String) {
  navigate(AppRoute.LessonReader(lessonId = lessonId)) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToStoryViewer(storyId: String? = null, lessonId: String? = null) {
  navigate(AppRoute.StoryViewer(storyId = storyId, lessonId = lessonId)) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToBookmarks() {
  navigate(AppRoute.Bookmarks) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToPersonalNotes(lessonId: String? = null) {
  navigate(AppRoute.PersonalNotes(lessonId = lessonId)) {
    launchSingleTop = true
  }
}

fun NavHostController.navigateToReadingPreferences() {
  navigate(AppRoute.ReadingPreferences) {
    launchSingleTop = true
  }
}

fun NavDestination?.isPrimaryDestinationSelected(destination: PrimaryDestination): Boolean =
  this?.hierarchy?.any { navDest ->
    when (destination) {
      PrimaryDestination.HOME -> navDest.hasRoute<AppRoute.Home>()
      PrimaryDestination.ASCENT -> navDest.hasRoute<AppRoute.Ascent>()
      PrimaryDestination.LIBRARY -> navDest.hasRoute<AppRoute.Library>()
      PrimaryDestination.PRACTICE -> navDest.hasRoute<AppRoute.Practice>()
      PrimaryDestination.PROGRESS -> navDest.hasRoute<AppRoute.Progress>()
    }
  } == true

fun NavDestination?.shouldShowBottomBar(): Boolean =
  this?.let { navDest ->
    PrimaryDestination.entries.any { navDest.isPrimaryDestinationSelected(it) }
  } == true

fun NavDestination?.isSettingsDestination(): Boolean =
  this?.hierarchy?.any { it.hasRoute<AppRoute.Settings>() } == true

fun NavDestination?.isSecondaryDestination(): Boolean =
  this?.let { navDest ->
    !shouldShowBottomBar() && navDest.hasRoute<AppRoute.Splash>().not()
  } == true

