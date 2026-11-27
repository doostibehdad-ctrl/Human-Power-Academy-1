package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.LearningStageSummary
import com.humanpoweracademy.core.learning.StageProgressStatus
import com.humanpoweracademy.core.model.AscentStage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AscentUiState(
  val stageSummaries: List<LearningStageSummary> =
    AscentStage.entries.map {
      LearningStageSummary(
        stage = it,
        part = null,
        status = StageProgressStatus.NOT_AVAILABLE,
        chaptersCount = 0,
        lessonsCount = 0,
        completedLessonsCount = 0,
        inProgressLessonsCount = 0,
        progressFraction = 0f,
        prerequisiteStageIds = emptyList(),
      )
    },
)

class AscentViewModel(
  learningRepository: LearningExperienceRepository,
) : ViewModel() {

  val uiState: StateFlow<AscentUiState> =
    learningRepository.stagesFlow
      .map { list ->
        val resolved =
          if (list.isEmpty()) AscentUiState().stageSummaries
          else list
        AscentUiState(stageSummaries = resolved)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AscentUiState(),
      )

  class Factory(
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(AscentViewModel::class.java))
      return AscentViewModel(learningRepository) as T
    }
  }
}
