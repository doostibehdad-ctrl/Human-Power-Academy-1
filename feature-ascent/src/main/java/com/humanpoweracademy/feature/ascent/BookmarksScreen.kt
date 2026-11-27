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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.BookmarkRecord
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun BookmarksScreen(
  viewModel: BookmarksViewModel,
  onNavigateToLesson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

  BookmarksContent(
    bookmarks = bookmarks,
    onOpenLesson = onNavigateToLesson,
    onRemoveBookmark = viewModel::removeBookmark,
    modifier = modifier,
  )
}

@Composable
fun BookmarksContent(
  bookmarks: List<BookmarkRecord>,
  onOpenLesson: (String) -> Unit,
  onRemoveBookmark: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().testTag("screen_bookmarks"),
    contentAlignment = Alignment.TopCenter,
  ) {
    if (bookmarks.isEmpty()) {
      HpaEmptyStateCard(
        icon = Icons.Outlined.BookmarkBorder,
        iconContentDescription = stringResource(R.string.nav_bookmarks),
        title = stringResource(R.string.bookmarks_empty_title),
        description = stringResource(R.string.bookmarks_empty_desc),
        modifier =
          Modifier.padding(HpaTheme.spacing.screenHorizontal)
            .widthIn(max = 680.dp)
            .testTag("bookmarks_empty_card"),
      )
      return@Box
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("bookmarks_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
    ) {
      items(
        items = bookmarks,
        key = { it.lessonId },
      ) { bookmark ->
        HpaSurfaceCard(modifier = Modifier.testTag("bookmark_card_${bookmark.lessonId}")) {
          Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = bookmark.titleSnapshot,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              HpaTechnicalTag(text = bookmark.lessonId)
            }
            bookmark.stageId?.let { stageId ->
              HpaTechnicalTag(text = stageId)
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
            ) {
              HpaPrimaryButton(
                text = stringResource(R.string.bookmarks_open_lesson),
                onClick = { onOpenLesson(bookmark.lessonId) },
                leadingIcon = Icons.Outlined.OpenInNew,
                modifier = Modifier.weight(1f).testTag("bookmark_open_${bookmark.lessonId}"),
              )
              HpaSecondaryButton(
                text = stringResource(R.string.bookmarks_remove),
                onClick = { onRemoveBookmark(bookmark.lessonId) },
                leadingIcon = Icons.Outlined.DeleteOutline,
                modifier = Modifier.weight(1f).testTag("bookmark_remove_${bookmark.lessonId}"),
              )
            }
          }
        }
      }
    }
  }
}
