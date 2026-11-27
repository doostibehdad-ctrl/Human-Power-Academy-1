package com.humanpoweracademy.feature.ascent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.PersonalNoteRecord
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun PersonalNotesScreen(
  viewModel: PersonalNotesViewModel,
  lessonIdFilter: String?,
  onNavigateToLesson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val notes by viewModel.notes.collectAsStateWithLifecycle()

  PersonalNotesContent(
    notes = notes,
    lessonIdFilter = lessonIdFilter,
    onCreateNote = { text -> lessonIdFilter?.let { viewModel.createNote(it, text) } },
    onUpdateNote = viewModel::updateNote,
    onDeleteNote = viewModel::deleteNote,
    onOpenLesson = onNavigateToLesson,
    modifier = modifier,
  )
}

@Composable
fun PersonalNotesContent(
  notes: List<PersonalNoteRecord>,
  lessonIdFilter: String?,
  onCreateNote: (String) -> Unit,
  onUpdateNote: (Long, String) -> Unit,
  onDeleteNote: (Long) -> Unit,
  onOpenLesson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingNote by remember { mutableStateOf<PersonalNoteRecord?>(null) }
  var editDraft by remember { mutableStateOf("") }
  var pendingDeleteNote by remember { mutableStateOf<PersonalNoteRecord?>(null) }
  var newNoteDraft by remember { mutableStateOf("") }

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_personal_notes"),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("personal_notes_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
    ) {
      if (lessonIdFilter != null) {
        item(key = "notes_add_for_lesson") {
          HpaSurfaceCard(elevatedLayer = true) {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              HpaTechnicalTag(text = lessonIdFilter)
              OutlinedTextField(
                value = newNoteDraft,
                onValueChange = { newNoteDraft = it },
                placeholder = { Text(stringResource(R.string.lesson_add_note_placeholder)) },
                modifier = Modifier.fillMaxWidth().testTag("notes_new_input"),
                minLines = 2,
              )
              HpaPrimaryButton(
                text = stringResource(R.string.lesson_save_note),
                onClick = {
                  onCreateNote(newNoteDraft)
                  newNoteDraft = ""
                },
                enabled = newNoteDraft.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("notes_save_new_button"),
              )
            }
          }
        }
      }

      if (notes.isEmpty()) {
        item(key = "notes_empty") {
          HpaEmptyStateCard(
            icon = Icons.Outlined.EditNote,
            iconContentDescription = stringResource(R.string.nav_personal_notes),
            title = stringResource(R.string.notes_empty_title),
            description = stringResource(R.string.notes_empty_desc),
            modifier = Modifier.testTag("notes_empty_card"),
          )
        }
      } else {
        items(
          items = notes,
          key = { it.id },
        ) { note ->
          HpaSurfaceCard(modifier = Modifier.testTag("note_card_${note.id}")) {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              HpaTechnicalTag(text = note.lessonId)
              Text(
                text = note.noteText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
              ) {
                HpaSecondaryButton(
                  text = stringResource(R.string.notes_open_lesson),
                  onClick = { onOpenLesson(note.lessonId) },
                  leadingIcon = Icons.Outlined.OpenInNew,
                  modifier = Modifier.weight(1f).testTag("note_open_lesson_${note.id}"),
                )
                HpaSecondaryButton(
                  text = stringResource(R.string.notes_edit),
                  onClick = {
                    editingNote = note
                    editDraft = note.noteText
                  },
                  leadingIcon = Icons.Outlined.Edit,
                  modifier = Modifier.weight(1f).testTag("note_edit_${note.id}"),
                )
                HpaSecondaryButton(
                  text = stringResource(R.string.notes_delete),
                  onClick = { pendingDeleteNote = note },
                  leadingIcon = Icons.Outlined.DeleteOutline,
                  modifier = Modifier.weight(1f).testTag("note_delete_${note.id}"),
                )
              }
            }
          }
        }
      }
    }
  }

  val noteBeingEdited = editingNote
  if (noteBeingEdited != null) {
    AlertDialog(
      onDismissRequest = { editingNote = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      title = { Text(text = stringResource(R.string.notes_edit_dialog_title)) },
      text = {
        OutlinedTextField(
          value = editDraft,
          onValueChange = { editDraft = it },
          modifier = Modifier.fillMaxWidth().testTag("note_edit_input"),
          minLines = 3,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onUpdateNote(noteBeingEdited.id, editDraft)
            editingNote = null
          },
          enabled = editDraft.isNotBlank(),
          modifier = Modifier.testTag("note_edit_save_button"),
        ) {
          Text(text = stringResource(R.string.notes_save_changes))
        }
      },
      dismissButton = {
        TextButton(onClick = { editingNote = null }) {
          Text(text = stringResource(R.string.ref_cancel))
        }
      },
    )
  }

  val notePendingDelete = pendingDeleteNote
  if (notePendingDelete != null) {
    AlertDialog(
      onDismissRequest = { pendingDeleteNote = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      title = { Text(text = stringResource(R.string.notes_delete_confirm_title)) },
      text = { Text(text = stringResource(R.string.notes_delete_confirm_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteNote(notePendingDelete.id)
            pendingDeleteNote = null
          },
          modifier = Modifier.testTag("note_delete_confirm_button"),
        ) {
          Text(text = stringResource(R.string.notes_delete))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeleteNote = null },
          modifier = Modifier.testTag("note_delete_cancel_button"),
        ) {
          Text(text = stringResource(R.string.ref_cancel))
        }
      },
    )
  }
}
