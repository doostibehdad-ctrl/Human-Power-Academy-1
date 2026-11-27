package com.humanpoweracademy.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun HpaSurfaceCard(
  modifier: Modifier = Modifier,
  elevatedLayer: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val containerColor =
    if (elevatedLayer) MaterialTheme.colorScheme.surfaceContainer
    else MaterialTheme.colorScheme.surfaceContainerLow

  val cardShape = RoundedCornerShape(HpaTheme.cards.cornerRadius)
  val border = BorderStroke(HpaTheme.cards.borderWidth, HpaTheme.semanticColors.surfaceHairline)

  if (onClick != null) {
    Card(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = cardShape,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = border,
      elevation = CardDefaults.cardElevation(defaultElevation = HpaTheme.elevation.flat),
    ) {
      Column(
        modifier = Modifier.padding(HpaTheme.cards.innerPadding),
        content = content,
      )
    }
  } else {
    Card(
      modifier = modifier.fillMaxWidth(),
      shape = cardShape,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = border,
      elevation = CardDefaults.cardElevation(defaultElevation = HpaTheme.elevation.flat),
    ) {
      Column(
        modifier = Modifier.padding(HpaTheme.cards.innerPadding),
        content = content,
      )
    }
  }
}

@Composable
fun HpaEmptyStateCard(
  icon: ImageVector,
  iconContentDescription: String,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  technicalTag: String? = null,
  actionLabel: String? = null,
  actionTestTag: String? = null,
  onActionClick: (() -> Unit)? = null,
) {
  HpaSurfaceCard(
    modifier = modifier,
    elevatedLayer = false,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
    ) {
      Box(
        modifier =
          Modifier
            .size(44.dp)
            .background(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              shape = RoundedCornerShape(12.dp),
            )
            .border(
              width = HpaTheme.borders.hairline,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
              shape = RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = iconContentDescription,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (technicalTag != null) {
          Spacer(modifier = Modifier.height(4.dp))
          HpaTechnicalTag(text = technicalTag)
        }
      }
    }

    Spacer(modifier = Modifier.height(HpaTheme.spacing.sm))

    Text(
      text = description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (actionLabel != null && onActionClick != null) {
      Spacer(modifier = Modifier.height(HpaTheme.spacing.md))
      HpaSecondaryButton(
        text = actionLabel,
        onClick = onActionClick,
        modifier =
          if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier,
      )
    }
  }
}

@Composable
fun HpaSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  technicalCode: String? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (technicalCode != null) {
      Spacer(modifier = Modifier.width(HpaTheme.spacing.sm))
      HpaTechnicalTag(text = technicalCode)
    }
  }
}

@Composable
fun HpaTechnicalTag(
  text: String,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Surface(
      modifier = modifier,
      shape = RoundedCornerShape(8.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline),
    ) {
      Text(
        text = text,
        style = HpaTheme.editorialText.technicalIdentifier,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun HpaLtrBrandWordmark(
  text: String,
  modifier: Modifier = Modifier,
  large: Boolean = false,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Text(
      text = text,
      style =
        if (large) HpaTheme.editorialText.brandWordmarkLarge
        else HpaTheme.editorialText.brandWordmark,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = modifier,
    )
  }
}

@Composable
fun HpaPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  leadingIcon: ImageVector? = null,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.defaultMinSize(minHeight = HpaTheme.buttons.minHeight),
    shape = RoundedCornerShape(HpaTheme.buttons.cornerRadius),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
    contentPadding =
      PaddingValues(
        horizontal = HpaTheme.buttons.horizontalPadding,
        vertical = HpaTheme.buttons.verticalPadding,
      ),
  ) {
    if (leadingIcon != null) {
      Icon(
        imageVector = leadingIcon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(HpaTheme.buttons.iconSpacing))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun HpaSecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  leadingIcon: ImageVector? = null,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.defaultMinSize(minHeight = HpaTheme.buttons.minHeight),
    shape = RoundedCornerShape(HpaTheme.buttons.cornerRadius),
    border = BorderStroke(HpaTheme.borders.hairline, MaterialTheme.colorScheme.outline),
    colors =
      ButtonDefaults.outlinedButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
    contentPadding =
      PaddingValues(
        horizontal = HpaTheme.buttons.horizontalPadding,
        vertical = HpaTheme.buttons.verticalPadding,
      ),
  ) {
    if (leadingIcon != null) {
      Icon(
        imageVector = leadingIcon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(HpaTheme.buttons.iconSpacing))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun HpaHairlineDivider(modifier: Modifier = Modifier) {
  HorizontalDivider(
    modifier = modifier,
    thickness = HpaTheme.borders.hairline,
    color = HpaTheme.semanticColors.surfaceHairlineSubtle,
  )
}
