package com.humanpoweracademy.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.ReadingContentWidth
import com.humanpoweracademy.core.learning.ReadingLineSpacing
import com.humanpoweracademy.core.learning.ReadingPreferences
import com.humanpoweracademy.core.learning.ReadingTextSize
import com.humanpoweracademy.core.learning.ReadingThemePreference
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReadingPreferencesViewModel(
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  val preferences: StateFlow<ReadingPreferences> =
    learningRepository.readingPreferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = ReadingPreferences(),
    )

  fun setTextSize(textSize: ReadingTextSize) {
    viewModelScope.launch {
      learningRepository.updateReadingPreferences { it.copy(textSize = textSize) }
    }
  }

  fun setLineSpacing(lineSpacing: ReadingLineSpacing) {
    viewModelScope.launch {
      learningRepository.updateReadingPreferences { it.copy(lineSpacing = lineSpacing) }
    }
  }

  fun setReadingTheme(readingTheme: ReadingThemePreference) {
    viewModelScope.launch {
      learningRepository.updateReadingPreferences { it.copy(readingTheme = readingTheme) }
    }
  }

  fun setContentWidth(contentWidth: ReadingContentWidth) {
    viewModelScope.launch {
      learningRepository.updateReadingPreferences { it.copy(contentWidth = contentWidth) }
    }
  }

  class Factory(
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(ReadingPreferencesViewModel::class.java))
      return ReadingPreferencesViewModel(learningRepository) as T
    }
  }
}
