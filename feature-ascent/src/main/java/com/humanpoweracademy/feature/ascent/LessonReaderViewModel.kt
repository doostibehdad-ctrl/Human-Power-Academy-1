package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.learning.LessonReaderData
import com.humanpoweracademy.core.learning.ReadingPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LessonReaderUiState(
  val isLoading: Boolean = true,
  val data: LessonReaderData? = null,
  val readingPreferences: ReadingPreferences = ReadingPreferences(),
  val newNoteDraft: String = "",
)

class LessonReaderViewModel(
  private val lessonId: String,
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  private val noteDraftFlow = MutableStateFlow("")
  private var openedRecorded = false

  init {
    viewModelScope.launch {
      if (!openedRecorded) {
        openedRecorded = true
        learningRepository.markLessonOpened(lessonId)
      }
    }
  }

  val uiState: StateFlow<LessonReaderUiState> =
    combine(
        learningRepository.observeLessonReader(lessonId),
        learningRepository.readingPreferencesFlow,
        noteDraftFlow,
      ) { readerData, prefs, draft ->
        LessonReaderUiState(
          isLoading = false,
          data = readerData,
          readingPreferences = prefs,
          newNoteDraft = draft,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LessonReaderUiState(),
      )

  fun toggleBookmark() {
    viewModelScope.launch { learningRepository.toggleBookmark(lessonId) }
  }

  fun toggleCompleted() {
    val currentStatus = uiState.value.data?.progress?.status
    val nextCompleted = currentStatus != LessonProgressStatus.COMPLETED
    viewModelScope.launch {
      learningRepository.setLessonCompleted(lessonId = lessonId, completed = nextCompleted)
    }
  }

  fun saveReadingPosition(scrollIndex: Int, scrollOffset: Int, progressFraction: Float) {
    viewModelScope.launch {
      learningRepository.updateReadingPosition(
        lessonId = lessonId,
        scrollIndex = scrollIndex,
        scrollOffset = scrollOffset,
        progressFraction = progressFraction,
      )
    }
  }

  fun onNoteDraftChange(text: String) {
    noteDraftFlow.value = text
  }

  fun saveNewNote() {
    val text = noteDraftFlow.value.trim()
    if (text.isEmpty()) return
    noteDraftFlow.value = ""
    viewModelScope.launch {
      learningRepository.addNote(lessonId = lessonId, noteText = text)
    }
  }

  class Factory(
    private val lessonId: String,
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(LessonReaderViewModel::class.java))
      return LessonReaderViewModel(lessonId, learningRepository) as T
    }
  }
}
