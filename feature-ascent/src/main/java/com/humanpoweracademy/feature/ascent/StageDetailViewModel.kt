package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.StageDetailData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class StageDetailViewModel(
  stageId: String,
  learningRepository: LearningExperienceRepository,
) : ViewModel() {

  val detailState: StateFlow<StageDetailData?> =
    learningRepository
      .observeStageDetail(stageId)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
      )

  class Factory(
    private val stageId: String,
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(StageDetailViewModel::class.java))
      return StageDetailViewModel(stageId, learningRepository) as T
    }
  }
}
