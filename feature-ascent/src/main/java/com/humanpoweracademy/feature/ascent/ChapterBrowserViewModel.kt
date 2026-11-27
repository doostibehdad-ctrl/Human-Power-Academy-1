package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.ChapterDetailData
import com.humanpoweracademy.core.learning.ChapterSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ChapterBrowserUiState(
  val availableChapters: List<ChapterSummary> = emptyList(),
  val activeChapterDetail: ChapterDetailData? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterBrowserViewModel(
  private val stageIdFilter: String?,
  initialChapterId: String?,
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  private val selectedChapterIdFlow = MutableStateFlow(initialChapterId)

  private val chaptersPoolFlow =
    learningRepository.homeDataFlow.map { home ->
      if (stageIdFilter == null) home.availableChapters
      else home.availableChapters.filter { it.chapter.stageId == stageIdFilter }
    }

  val uiState: StateFlow<ChapterBrowserUiState> =
    combine(chaptersPoolFlow, selectedChapterIdFlow) { chapters, selectedId ->
        val resolvedId = selectedId ?: chapters.firstOrNull()?.chapter?.chapterId
        chapters to resolvedId
      }
      .flatMapLatest { (chapters, resolvedId) ->
        if (resolvedId == null) {
          flowOf(ChapterBrowserUiState(availableChapters = chapters, activeChapterDetail = null))
        } else {
          learningRepository.observeChapterDetail(resolvedId).map { detail ->
            ChapterBrowserUiState(
              availableChapters = chapters,
              activeChapterDetail = detail,
            )
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChapterBrowserUiState(),
      )

  fun selectChapter(chapterId: String) {
    selectedChapterIdFlow.value = chapterId
  }

  class Factory(
    private val stageId: String?,
    private val chapterId: String?,
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(ChapterBrowserViewModel::class.java))
      return ChapterBrowserViewModel(stageId, chapterId, learningRepository) as T
    }
  }
}
