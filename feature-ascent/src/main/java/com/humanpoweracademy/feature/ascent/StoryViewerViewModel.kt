package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.ReadingPreferences
import com.humanpoweracademy.core.learning.StoryViewerData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class StoryViewerUiState(
  val storyData: StoryViewerData? = null,
  val readingPreferences: ReadingPreferences = ReadingPreferences(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class StoryViewerViewModel(
  initialStoryId: String?,
  private val lessonId: String?,
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  private val activeStoryIdFlow = MutableStateFlow(initialStoryId)

  val uiState: StateFlow<StoryViewerUiState> =
    combine(
        activeStoryIdFlow.flatMapLatest { sId ->
          learningRepository.observeStoryViewer(storyId = sId, lessonId = if (sId == null) lessonId else null)
        },
        learningRepository.readingPreferencesFlow,
      ) { storyData, prefs ->
        StoryViewerUiState(
          storyData = storyData,
          readingPreferences = prefs,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StoryViewerUiState(),
      )

  fun openStory(storyId: String) {
    activeStoryIdFlow.value = storyId
  }

  class Factory(
    private val storyId: String?,
    private val lessonId: String?,
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(StoryViewerViewModel::class.java))
      return StoryViewerViewModel(storyId, lessonId, learningRepository) as T
    }
  }
}
