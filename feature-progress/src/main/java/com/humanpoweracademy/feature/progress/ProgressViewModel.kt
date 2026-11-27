package com.humanpoweracademy.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.DatabaseFoundationRepository
import com.humanpoweracademy.core.model.LocalDataSnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ProgressUiState(
  val localData: LocalDataSnapshot = LocalDataSnapshot(),
)

class ProgressViewModel(
  databaseRepository: DatabaseFoundationRepository,
) : ViewModel() {

  val uiState: StateFlow<ProgressUiState> =
    databaseRepository.localDataSnapshotFlow
      .map { ProgressUiState(localData = it) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProgressUiState(),
      )

  class Factory(
    private val databaseRepository: DatabaseFoundationRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(ProgressViewModel::class.java))
      return ProgressViewModel(databaseRepository) as T
    }
  }
}
