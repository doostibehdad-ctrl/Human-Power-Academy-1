package com.humanpoweracademy.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PracticeUiState(
  val isPhaseOneFoundation: Boolean = true,
)

class PracticeViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(PracticeUiState())
  val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

  class Factory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(PracticeViewModel::class.java))
      return PracticeViewModel() as T
    }
  }
}
