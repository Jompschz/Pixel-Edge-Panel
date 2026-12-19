package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.PixelGroupCard
import com.example.ui.components.PixelSectionHeader
import com.example.ui.theme.BordeSuccessContainerDark
import com.example.ui.theme.BordeSuccessContainerLight
import com.example.ui.theme.BordeSuccessDark
import com.example.ui.theme.BordeSuccessLight

@Composable
fun HomeScreen(
  uiState: MainUiState,
  onToggleService: (Boolean) -> Unit,
  onTogglePause: () -> Unit,
  onStopService: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onRequestUsageAccessPermission: () -> Unit,
  onNavigateToApps: () -> Unit,
  onLaunchApp: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  val isDark = isSystemInDarkTheme()
  val isActive = uiState.isServiceRunning && !uiState.settings.isPaused
  val isPaused = uiState.isServiceRunning && uiState.settings.isPaused

  val heroContainerColor by animateColorAsState(
    targetValue = when {
      isActive -> MaterialTheme.colorScheme.primaryContainer
      isPaused -> MaterialTheme.colorScheme.secondaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerLowest
    },
    animationSpec = tween(260),
    label = "hero_bg_color",
  )

  val heroContentColor = when {
    isActive -> MaterialTheme.colorScheme.onPrimaryContainer
    isPaused -> MaterialTheme.colorScheme.onSecondaryContainer
    else -> MaterialTheme.colorScheme.onSurface
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("home_screen_list"),
    contentPadding = PaddingValues(
      start = 16.dp,
      end = 16.dp,
      top = contentPadding.calculateTopPadding() + 8.dp,
      bottom = contentPadding.calculateBottomPadding() + 24.dp,
    ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Expressive Hero Control Card
    item(key = "hero_card") {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = heroContainerColor,
        tonalElevation = if (isActive) 3.dp else 1.dp,
      ) {
        Column(modifier = Modifier.padding(22.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              modifier = Modifier.size(52.dp),
              shape = RoundedCornerShape(18.dp),
              color = if (isActive) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.ViewSidebar,
                  contentDescription = null,
                  tint = if (isActive) {
                    MaterialTheme.colorScheme.onPrimary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  modifier = Modifier.size(26.dp),
                )
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = when {
                  isActive -> stringResource(R.string.hero_status_active)
                  isPaused -> stringResource(R.string.hero_status_paused)
                  else -> stringResource(R.string.hero_status_inactive)
                },
                style = MaterialTheme.typography.titleLarge,
                color = heroContentColor,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = when {
                  isActive -> stringResource(R.string.hero_desc_active)
                  isPaused -> stringResource(R.string.hero_desc_paused)
                  else -> stringResource(R.string.hero_desc_inactive)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = heroContentColor.copy(alpha = 0.80f),
              )
            }

            val switchCd = stringResource(R.string.hero_toggle_desc)
            Switch(
              checked = uiState.isServiceRunning,
              onCheckedChange = onToggleService,
              modifier = Modifier
                .semantics { contentDescription = switchCd }
                .testTag("main_service_switch"),
            )
          }

          AnimatedVisibility(
            visible = uiState.isServiceRunning,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FilledTonalButton(
                onClick = onTogglePause,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("pause_resume_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                  contentColor = MaterialTheme.colorScheme.onSurface,
                ),
              ) {
                Icon(
                  imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(
                    if (isPaused) R.string.action_resume else R.string.action_pause,
                  ),
                )
              }

              FilledTonalButton(
                onClick = onStopService,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("stop_service_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                  contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Stop,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_stop))
              }
            }
          }
        }
      }
    }

    // Permissions Section
    item(key = "permissions_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(title = stringResource(R.string.section_permissions))
        PixelGroupCard {
          PermissionRow(
            icon = Icons.Rounded.Layers,
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            granted = uiState.hasOverlayPermission,
            isDark = isDark,
            onGrantClick = onRequestOverlayPermission,
            testTag = "grant_overlay_button",
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )
          PermissionRow(
            icon = Icons.Rounded.NotificationsActive,
            title = stringResource(R.string.perm_notif_title),
            description = stringResource(R.string.perm_notif_desc),
            granted = uiState.hasNotificationPermission,
            isDark = isDark,
            onGrantClick = onRequestNotificationPermission,
            testTag = "grant_notif_button",
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )
          PermissionRow(
            icon = Icons.Rounded.History,
            title = stringResource(R.string.perm_usage_title),
            description = stringResource(R.string.perm_usage_desc),
            granted = uiState.hasUsageStatsPermission,
            isDark = isDark,
            onGrantClick = onRequestUsageAccessPermission,
            testTag = "grant_usage_access_button",
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )
          // Informational confirmation row for gesture exclusion
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              modifier = Modifier.size(42.dp),
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Gesture,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.perm_gesture_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.perm_gesture_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Quick Pinned Apps Preview Section
    item(key = "quick_pinned_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.section_quick_pinned),
          action = {
            TextButton(
              onClick = onNavigateToApps,
              modifier = Modifier.testTag("home_manage_apps_button"),
            ) {
              Text(stringResource(R.string.section_quick_pinned_manage))
            }
          },
        )
        PixelGroupCard {
          if (uiState.pinnedApps.isEmpty()) {
            EmptyStateBanner(
              title = stringResource(R.string.empty_pinned_title),
              description = stringResource(R.string.empty_pinned_desc),
              actionLabel = stringResource(R.string.empty_pinned_action),
              onAction = onNavigateToApps,
            )
          } else {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              items(uiState.pinnedApps, key = { it.packageName }) { app ->
                Column(
                  modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onLaunchApp(app.packageName) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  AppIconAvatar(app = app, size = 52.dp, cornerRadius = 16.dp)
                  Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(64.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionRow(
  icon: ImageVector,
  title: String,
  description: String,
  granted: Boolean,
  isDark: Boolean,
  onGrantClick: () -> Unit,
  testTag: String,
) {
  val successTint = if (isDark) BordeSuccessDark else BordeSuccessLight
  val successBg = if (isDark) BordeSuccessContainerDark else BordeSuccessContainerLight

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Surface(
      modifier = Modifier.size(42.dp),
      shape = RoundedCornerShape(14.dp),
      color = if (granted) successBg else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (granted) successTint else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(21.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (granted) {
      Surface(
        shape = CircleShape,
        color = successBg,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = successTint,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = stringResource(R.string.status_granted),
            style = MaterialTheme.typography.labelSmall,
            color = successTint,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    } else {
      FilledTonalButton(
        onClick = onGrantClick,
        modifier = Modifier
          .height(48.dp)
          .testTag(testTag),
        colors = ButtonDefaults.filledTonalButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
      ) {
        Text(stringResource(R.string.action_grant))
      }
    }
  }
}
