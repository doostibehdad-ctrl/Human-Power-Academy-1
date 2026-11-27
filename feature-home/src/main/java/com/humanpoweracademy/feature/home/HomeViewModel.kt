package com.humanpoweracademy.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.DatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.LearningHomeData
import com.humanpoweracademy.core.model.AppFoundationInfo
import com.humanpoweracademy.core.model.LocalDataSnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
  val foundationInfo: AppFoundationInfo = AppFoundationInfo(),
  val localData: LocalDataSnapshot = LocalDataSnapshot(),
  val learningHome: LearningHomeData =
    LearningHomeData(
      currentStage = null,
      stages = emptyList(),
      lastOpenedLesson = null,
      continueLesson = null,
      availableChapters = emptyList(),
      recentLessons = emptyList(),
      totalActiveLessons = 0,
      completedLessonsCount = 0,
      overallProgressFraction = 0f,
      hasActiveContent = false,
      bookmarksCount = 0,
      notesCount = 0,
    ),
)

class HomeViewModel(
  databaseRepository: DatabaseFoundationRepository,
  learningExperienceRepository: LearningExperienceRepository,
) : ViewModel() {

  val uiState: StateFlow<HomeUiState> =
    combine(
        databaseRepository.localDataSnapshotFlow,
        learningExperienceRepository.homeDataFlow,
      ) { snapshot, homeData ->
        HomeUiState(
          foundationInfo = AppFoundationInfo(),
          localData = snapshot,
          learningHome = homeData,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
      )

  class Factory(
    private val databaseRepository: DatabaseFoundationRepository,
    private val learningExperienceRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(HomeViewModel::class.java))
      return HomeViewModel(databaseRepository, learningExperienceRepository) as T
    }
  }
}
