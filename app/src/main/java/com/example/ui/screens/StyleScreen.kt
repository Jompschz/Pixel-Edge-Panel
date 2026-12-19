package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HandleSensitivity
import com.example.data.LaunchMode
import com.example.data.PanelLayout
import com.example.data.ShizukuWindowMode
import com.example.data.SidebarSide
import com.example.shizuku.ShizukuStatus
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveSliderRow
import com.example.ui.components.PixelGroupCard
import com.example.ui.components.PixelSectionHeader
import com.example.ui.theme.BordeSuccessContainerDark
import com.example.ui.theme.BordeSuccessContainerLight
import com.example.ui.theme.BordeSuccessDark
import com.example.ui.theme.BordeSuccessLight
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleScreen(
  uiState: MainUiState,
  onSideChange: (SidebarSide) -> Unit,
  onVerticalPositionChange: (Float) -> Unit,
  onHandleHeightChange: (Float) -> Unit,
  onHandleThicknessChange: (Float) -> Unit,
  onHandleOpacityChange: (Float) -> Unit,
  onHandleSensitivityChange: (HandleSensitivity) -> Unit,
  onShowAppLabelsChange: (Boolean) -> Unit,
  onHideInLandscapeChange: (Boolean) -> Unit,
  onPanelLayoutChange: (PanelLayout) -> Unit,
  onDefaultLaunchModeChange: (LaunchMode) -> Unit,
  onFreeformWithShizukuChange: (Boolean) -> Unit,
  onShizukuWindowModeChange: (ShizukuWindowMode) -> Unit,
  onRequestShizukuPermission: () -> Unit,
  onResetStyle: () -> Unit,
  contentPadding: PaddingValues,
) {
  val settings = uiState.settings

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("style_screen_list"),
    contentPadding = PaddingValues(
      start = 16.dp,
      end = 16.dp,
      top = contentPadding.calculateTopPadding() + 8.dp,
      bottom = contentPadding.calculateBottomPadding() + 24.dp,
    ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Category 1: Position & Gestures
    item(key = "position_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.style_section_position),
          icon = Icons.Rounded.Place,
        )
        PixelGroupCard {
          // Side Selector
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.style_side_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = settings.side == SidebarSide.LEFT,
                onClick = { onSideChange(SidebarSide.LEFT) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("side_left_button"),
              ) {
                Text(stringResource(R.string.style_side_left))
              }
              SegmentedButton(
                selected = settings.side == SidebarSide.RIGHT,
                onClick = { onSideChange(SidebarSide.RIGHT) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("side_right_button"),
              ) {
                Text(stringResource(R.string.style_side_right))
              }
            }
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          ExpressiveSliderRow(
            icon = Icons.Rounded.SwapVert,
            label = stringResource(R.string.style_vertical_pos),
            valueText = "${(settings.verticalPosition * 100).roundToInt()}%",
            value = settings.verticalPosition,
            valueRange = 0.12f..0.88f,
            onValueChange = onVerticalPositionChange,
            testTag = "slider_vertical_position",
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              modifier = Modifier.size(36.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.ScreenRotation,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.style_hide_landscape_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.style_hide_landscape_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.hideInLandscape,
              onCheckedChange = onHideInLandscapeChange,
              thumbContent = if (settings.hideInLandscape) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                  )
                }
              } else {
                null
              },
              modifier = Modifier.testTag("switch_hide_in_landscape"),
            )
          }
        }
      }
    }

    // Category 2: Handle Appearance
    item(key = "handle_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.style_section_handle),
          icon = Icons.Rounded.Tune,
        )
        PixelGroupCard {
          ExpressiveSliderRow(
            icon = Icons.Rounded.Height,
            label = stringResource(R.string.style_handle_height),
            valueText = "${settings.handleHeightDp.roundToInt()} dp",
            value = settings.handleHeightDp,
            valueRange = 56f..180f,
            onValueChange = onHandleHeightChange,
            testTag = "slider_handle_height",
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          ExpressiveSliderRow(
            icon = Icons.Rounded.LineWeight,
            label = stringResource(R.string.style_handle_thickness),
            valueText = "${settings.handleThicknessDp.roundToInt()} dp",
            value = settings.handleThicknessDp,
            valueRange = 4f..18f,
            onValueChange = onHandleThicknessChange,
            testTag = "slider_handle_thickness",
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          ExpressiveSliderRow(
            icon = Icons.Rounded.Opacity,
            label = stringResource(R.string.style_handle_opacity),
            valueText = "${(settings.handleOpacity * 100).roundToInt()}%",
            value = settings.handleOpacity,
            valueRange = 0.20f..1.0f,
            onValueChange = onHandleOpacityChange,
            testTag = "slider_handle_opacity",
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          val sensitivityLow = stringResource(R.string.style_sensitivity_low)
          val sensitivityMedium = stringResource(R.string.style_sensitivity_medium)
          val sensitivityHigh = stringResource(R.string.style_sensitivity_high)
          val sensitivityText = when (settings.handleSensitivity) {
            HandleSensitivity.LOW -> sensitivityLow
            HandleSensitivity.MEDIUM -> sensitivityMedium
            HandleSensitivity.HIGH -> sensitivityHigh
          }

          ExpressiveSliderRow(
            icon = Icons.Rounded.TouchApp,
            label = stringResource(R.string.style_handle_sensitivity),
            supportingText = stringResource(R.string.style_handle_sensitivity_desc),
            valueText = sensitivityText,
            value = settings.handleSensitivity.level.toFloat(),
            valueRange = 0f..2f,
            steps = 1,
            stepLabels = listOf(sensitivityLow, sensitivityMedium, sensitivityHigh),
            onValueChange = { rawValue ->
              val mapped = HandleSensitivity.fromLevel(rawValue.roundToInt())
              if (mapped != settings.handleSensitivity) {
                onHandleSensitivityChange(mapped)
              }
            },
            testTag = "slider_handle_sensitivity",
          )
        }
      }
    }

    // Category 3: Panel Visuals
    item(key = "visuals_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.style_section_visuals),
          icon = Icons.Rounded.Palette,
        )
        PixelGroupCard {
          // Layout selector (Lista / Cuadrícula)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.style_layout_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = settings.panelLayout == PanelLayout.LIST,
                onClick = { onPanelLayoutChange(PanelLayout.LIST) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                  SegmentedButtonDefaults.Icon(active = settings.panelLayout == PanelLayout.LIST) {
                    Icon(
                      imageVector = Icons.Rounded.ViewAgenda,
                      contentDescription = null,
                      modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                    )
                  }
                },
                modifier = Modifier.testTag("layout_list_button"),
              ) {
                Text(stringResource(R.string.style_layout_list))
              }
              SegmentedButton(
                selected = settings.panelLayout == PanelLayout.GRID,
                onClick = { onPanelLayoutChange(PanelLayout.GRID) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                  SegmentedButtonDefaults.Icon(active = settings.panelLayout == PanelLayout.GRID) {
                    Icon(
                      imageVector = Icons.Rounded.GridView,
                      contentDescription = null,
                      modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                    )
                  }
                },
                modifier = Modifier.testTag("layout_grid_button"),
              ) {
                Text(stringResource(R.string.style_layout_grid))
              }
            }
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          // Show / hide app labels toggle
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              modifier = Modifier.size(36.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Label,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.style_show_labels_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.style_show_labels_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.showAppLabels,
              onCheckedChange = onShowAppLabelsChange,
              thumbContent = if (settings.showAppLabels) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                  )
                }
              } else {
                null
              },
              modifier = Modifier.testTag("switch_show_app_labels"),
            )
          }
        }
      }
    }

    // Category 4: Launch Behavior
    item(key = "panel_section") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.style_section_panel),
          icon = Icons.Rounded.DashboardCustomize,
        )
        PixelGroupCard {
          // Default Launch Mode selector (Fullscreen / Bubble)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.style_launch_mode_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = settings.defaultLaunchMode == LaunchMode.FULLSCREEN,
                onClick = { onDefaultLaunchModeChange(LaunchMode.FULLSCREEN) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                  SegmentedButtonDefaults.Icon(
                    active = settings.defaultLaunchMode == LaunchMode.FULLSCREEN,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.OpenInFull,
                      contentDescription = null,
                      modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                    )
                  }
                },
                modifier = Modifier.testTag("launch_mode_fullscreen_button"),
              ) {
                Text(stringResource(R.string.style_launch_mode_fullscreen))
              }
              SegmentedButton(
                selected = settings.defaultLaunchMode == LaunchMode.BUBBLE,
                onClick = { onDefaultLaunchModeChange(LaunchMode.BUBBLE) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                  SegmentedButtonDefaults.Icon(
                    active = settings.defaultLaunchMode == LaunchMode.BUBBLE,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.OpenInNew,
                      contentDescription = null,
                      modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                    )
                  }
                },
                modifier = Modifier.testTag("launch_mode_bubble_button"),
              ) {
                Text(stringResource(R.string.style_launch_mode_bubble))
              }
            }
            Text(
              text = stringResource(R.string.style_launch_mode_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Category 5: Floating Windows (Shizuku)
    item(key = "shizuku_section") {
      val isDark = isSystemInDarkTheme()
      val successTint = if (isDark) BordeSuccessDark else BordeSuccessLight
      val successBg = if (isDark) BordeSuccessContainerDark else BordeSuccessContainerLight
      val statusLabel = when (uiState.shizukuStatus) {
        ShizukuStatus.NOT_RUNNING -> stringResource(R.string.shizuku_status_not_running)
        ShizukuStatus.PERMISSION_REQUIRED -> stringResource(R.string.shizuku_status_permission_pending)
        ShizukuStatus.READY -> stringResource(R.string.shizuku_status_ready)
      }
      val statusContainerColor = when (uiState.shizukuStatus) {
        ShizukuStatus.READY -> successBg
        ShizukuStatus.PERMISSION_REQUIRED -> MaterialTheme.colorScheme.tertiaryContainer
        ShizukuStatus.NOT_RUNNING -> MaterialTheme.colorScheme.surfaceContainerHigh
      }
      val statusContentColor = when (uiState.shizukuStatus) {
        ShizukuStatus.READY -> successTint
        ShizukuStatus.PERMISSION_REQUIRED -> MaterialTheme.colorScheme.onTertiaryContainer
        ShizukuStatus.NOT_RUNNING -> MaterialTheme.colorScheme.onSurfaceVariant
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSectionHeader(
          title = stringResource(R.string.style_section_shizuku),
          icon = Icons.Rounded.PictureInPictureAlt,
        )
        PixelGroupCard {
          // Shizuku status + optional grant permission button
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
              Text(
                text = stringResource(R.string.shizuku_status_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Surface(
                shape = RoundedCornerShape(50),
                color = statusContainerColor,
              ) {
                Text(
                  text = statusLabel,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = statusContentColor,
                  modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("shizuku_status_badge"),
                )
              }
            }

            if (uiState.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
              FilledTonalButton(
                onClick = onRequestShizukuPermission,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("shizuku_grant_permission_button"),
              ) {
                Text(stringResource(R.string.shizuku_grant_permission_button))
              }
            }
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          // Freeform launch toggle
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              modifier = Modifier.size(36.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.PictureInPictureAlt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.shizuku_freeform_toggle_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.shizuku_freeform_toggle_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.freeformWithShizukuEnabled,
              onCheckedChange = onFreeformWithShizukuChange,
              thumbContent = if (settings.freeformWithShizukuEnabled) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                  )
                }
              } else {
                null
              },
              modifier = Modifier.testTag("switch_freeform_shizuku"),
            )
          }

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          )

          // Shizuku launch mode selector (Freeform clásico vs Burbuja experimental)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.shizuku_window_mode_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = settings.shizukuWindowMode == ShizukuWindowMode.FREEFORM,
                onClick = { onShizukuWindowModeChange(ShizukuWindowMode.FREEFORM) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("shizuku_mode_freeform_button"),
              ) {
                Text(stringResource(R.string.shizuku_window_mode_freeform))
              }
              SegmentedButton(
                selected = settings.shizukuWindowMode == ShizukuWindowMode.BUBBLE_EXPERIMENTAL,
                onClick = { onShizukuWindowModeChange(ShizukuWindowMode.BUBBLE_EXPERIMENTAL) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("shizuku_mode_bubble_button"),
              ) {
                Text(stringResource(R.string.shizuku_window_mode_bubble_exp))
              }
            }

            if (settings.shizukuWindowMode == ShizukuWindowMode.BUBBLE_EXPERIMENTAL) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = stringResource(R.string.shizuku_bubble_limitation_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("shizuku_bubble_limitation_text"),
                  )
                }
              }
            }
          }
        }
      }
    }

    // Reset button & footer signature
    item(key = "reset_button") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        FilledTonalButton(
          onClick = onResetStyle,
          modifier = Modifier
            .height(48.dp)
            .testTag("reset_style_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.style_reset_button))
        }

        Text(
          text = stringResource(R.string.style_footer_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("style_footer_note"),
        )
      }
    }
  }
}
