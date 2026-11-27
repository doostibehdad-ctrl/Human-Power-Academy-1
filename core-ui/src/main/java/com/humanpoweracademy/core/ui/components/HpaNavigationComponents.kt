package com.humanpoweracademy.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.theme.HpaTheme

data class HpaNavItem(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val selected: Boolean,
  val testTag: String,
  val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HpaTopAppBar(
  title: String,
  showBackNavigation: Boolean,
  showSettingsAction: Boolean,
  onBackClick: () -> Unit,
  onSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    CenterAlignedTopAppBar(
      title = {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      navigationIcon = {
        if (showBackNavigation) {
          IconButton(
            onClick = onBackClick,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("top_bar_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
              contentDescription = stringResource(R.string.cd_navigate_back),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      },
      actions = {
        if (showSettingsAction) {
          IconButton(
            onClick = onSettingsClick,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("top_bar_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = stringResource(R.string.cd_open_settings),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      colors =
        TopAppBarDefaults.centerAlignedTopAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
          titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
    HpaHairlineDivider()
  }
}

@Composable
fun HpaBottomNavigationBar(
  items: List<HpaNavItem>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    HpaHairlineDivider()
    NavigationBar(
      containerColor = HpaTheme.semanticColors.navBarBackground,
      tonalElevation = HpaTheme.elevation.flat,
      windowInsets = WindowInsets.navigationBars,
    ) {
      items.forEach { item ->
        NavigationBarItem(
          selected = item.selected,
          onClick = item.onClick,
          modifier = Modifier.testTag(item.testTag),
          icon = {
            Icon(
              imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
              contentDescription = item.label,
              modifier = Modifier.size(HpaTheme.navigation.iconSize),
            )
          },
          label = {
            Text(
              text = item.label,
              style = MaterialTheme.typography.labelMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors =
            NavigationBarItemDefaults.colors(
              selectedIconColor = MaterialTheme.colorScheme.primary,
              selectedTextColor = MaterialTheme.colorScheme.onSurface,
              indicatorColor = HpaTheme.semanticColors.navBarActiveIndicator,
              unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
              unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
      }
    }
  }
}

@Composable
fun HpaNavigationRail(
  items: List<HpaNavItem>,
  modifier: Modifier = Modifier,
) {
  NavigationRail(
    modifier = modifier,
    containerColor = HpaTheme.semanticColors.navBarBackground,
  ) {
    items.forEach { item ->
      NavigationRailItem(
        selected = item.selected,
        onClick = item.onClick,
        modifier = Modifier.testTag(item.testTag),
        icon = {
          Icon(
            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.label,
            modifier = Modifier.size(HpaTheme.navigation.iconSize),
          )
        },
        label = {
          Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        colors =
          NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = HpaTheme.semanticColors.navBarActiveIndicator,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
      )
    }
  }
}
