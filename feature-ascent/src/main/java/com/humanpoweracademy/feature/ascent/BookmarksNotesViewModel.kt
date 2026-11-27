package com.humanpoweracademy.feature.ascent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.LearningExperienceRepository
import com.humanpoweracademy.core.learning.BookmarkRecord
import com.humanpoweracademy.core.learning.PersonalNoteRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  val bookmarks: StateFlow<List<BookmarkRecord>> =
    learningRepository.bookmarksFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  fun removeBookmark(lessonId: String) {
    viewModelScope.launch { learningRepository.removeBookmark(lessonId) }
  }

  class Factory(
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(BookmarksViewModel::class.java))
      return BookmarksViewModel(learningRepository) as T
    }
  }
}

class PersonalNotesViewModel(
  private val lessonIdFilter: String?,
  private val learningRepository: LearningExperienceRepository,
) : ViewModel() {

  val notes: StateFlow<List<PersonalNoteRecord>> =
    learningRepository.allNotesFlow
      .map { list ->
        if (lessonIdFilter == null) list
        else list.filter { it.lessonId == lessonIdFilter }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  fun createNote(lessonId: String, text: String) {
    viewModelScope.launch { learningRepository.addNote(lessonId, text) }
  }

  fun updateNote(noteId: Long, text: String) {
    viewModelScope.launch { learningRepository.updateNote(noteId, text) }
  }

  fun deleteNote(noteId: Long) {
    viewModelScope.launch { learningRepository.deleteNote(noteId) }
  }

  class Factory(
    private val lessonIdFilter: String?,
    private val learningRepository: LearningExperienceRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(PersonalNotesViewModel::class.java))
      return PersonalNotesViewModel(lessonIdFilter, learningRepository) as T
    }
  }
}
