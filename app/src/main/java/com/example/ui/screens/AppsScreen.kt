package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.AppInfo
import com.example.data.LaunchMode
import com.example.ui.MainUiState
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.PixelGroupCard
import com.example.ui.components.PixelSectionHeader
import com.example.ui.theme.ExpressiveMotion

@Composable
fun AppsScreen(
  uiState: MainUiState,
  onSearchQueryChange: (String) -> Unit,
  onTogglePinned: (String) -> Unit,
  onReorderPinned: (List<String>) -> Unit,
  onRemovePinned: (String) -> Unit,
  onToggleLaunchMode: (String) -> Unit,
  contentPadding: PaddingValues,
) {
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val defaultRowHeightPx = with(density) { 64.dp.toPx() }

  val pinnedSet = remember(uiState.settings.pinnedPackages) {
    uiState.settings.pinnedPackages.toSet()
  }

  // Local mirror for instantaneous drag-and-drop swapping before committing once to DataStore.
  val localPinned = remember { mutableStateListOf<AppInfo>() }
  var draggedPackage by remember { mutableStateOf<String?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var rowHeightPx by remember { mutableFloatStateOf(defaultRowHeightPx) }
  var dragStartIndex by remember { mutableIntStateOf(-1) }
  val latestOnReorder by rememberUpdatedState(onReorderPinned)

  LaunchedEffect(uiState.pinnedApps, draggedPackage) {
    if (draggedPackage == null) {
      localPinned.clear()
      localPinned.addAll(uiState.pinnedApps)
    }
  }

  LazyColumn(
    userScrollEnabled = draggedPackage == null,
    modifier = Modifier
      .fillMaxSize()
      .testTag("apps_screen_list"),
    contentPadding = PaddingValues(
      start = 16.dp,
      end = 16.dp,
      top = contentPadding.calculateTopPadding() + 8.dp,
      bottom = contentPadding.calculateBottomPadding() + 24.dp,
    ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Search input pill
    item(key = "search_bar") {
      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("apps_search_input"),
        placeholder = {
          Text(
            text = stringResource(R.string.apps_search_placeholder),
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        trailingIcon = {
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchQueryChange("") },
              modifier = Modifier.testTag("apps_search_clear_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.apps_search_clear_desc),
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
      )
    }

    // Pinned drag-and-drop section (shown when not filtering and there are pinned apps)
    if (uiState.searchQuery.isBlank() && localPinned.isNotEmpty()) {
      item(key = "pinned_header") {
        PixelSectionHeader(
          title = stringResource(R.string.apps_section_pinned_count, localPinned.size),
          action = {
            if (localPinned.size > 1) {
              Text(
                text = stringResource(R.string.apps_section_pinned_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
        )
      }
      item(key = "pinned_card") {
        PixelGroupCard {
          Column(modifier = Modifier.fillMaxWidth()) {
            localPinned.forEachIndexed { index, app ->
              key(app.packageName) {
                val isDragging = draggedPackage == app.packageName
                val showDivider = index < localPinned.lastIndex && !isDragging &&
                  draggedPackage != localPinned.getOrNull(index + 1)?.packageName

                PinnedAppRow(
                  app = app,
                  launchMode = uiState.settings.effectiveLaunchModeFor(app.packageName),
                  isDragging = isDragging,
                  dragOffsetY = if (isDragging) dragOffsetY else 0f,
                  canReorder = localPinned.size > 1,
                  onRowMeasured = { measuredPx ->
                    if (measuredPx > 0) rowHeightPx = measuredPx.toFloat()
                  },
                  onDragStart = {
                    draggedPackage = app.packageName
                    dragStartIndex = localPinned.indexOfFirst { it.packageName == app.packageName }
                    dragOffsetY = 0f
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  },
                  onDragDelta = { deltaY ->
                    if (draggedPackage != app.packageName) return@PinnedAppRow
                    dragOffsetY += deltaY
                    val currentIndex = localPinned.indexOfFirst { it.packageName == app.packageName }
                    if (currentIndex == -1) return@PinnedAppRow
                    val threshold = (rowHeightPx / 2f).coerceAtLeast(24f)

                    if (dragOffsetY > threshold && currentIndex < localPinned.lastIndex) {
                      val item = localPinned.removeAt(currentIndex)
                      localPinned.add(currentIndex + 1, item)
                      dragOffsetY -= rowHeightPx
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (dragOffsetY < -threshold && currentIndex > 0) {
                      val item = localPinned.removeAt(currentIndex)
                      localPinned.add(currentIndex - 1, item)
                      dragOffsetY += rowHeightPx
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                  },
                  onDragEnd = {
                    val endIndex = localPinned.indexOfFirst { it.packageName == app.packageName }
                    val reordered = localPinned.map { it.packageName }
                    val changed = dragStartIndex != -1 && endIndex != -1 && dragStartIndex != endIndex
                    draggedPackage = null
                    dragStartIndex = -1
                    dragOffsetY = 0f
                    if (changed) {
                      latestOnReorder(reordered)
                    }
                  },
                  onToggleLaunchMode = { onToggleLaunchMode(app.packageName) },
                  onRemove = { onRemovePinned(app.packageName) },
                )

                if (showDivider) {
                  HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                  )
                }
              }
            }
          }
        }
      }
    }

    // All installed apps section
    item(key = "all_apps_header") {
      PixelSectionHeader(title = stringResource(R.string.apps_section_all))
    }

    if (uiState.isLoadingApps) {
      item(key = "loading_state") {
        PixelGroupCard {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator()
            Text(
              text = stringResource(R.string.apps_loading),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else if (uiState.filteredApps.isEmpty()) {
      item(key = "empty_search") {
        PixelGroupCard {
          EmptyStateBanner(
            title = if (uiState.searchQuery.isNotBlank()) {
              stringResource(R.string.apps_no_results, uiState.searchQuery)
            } else {
              stringResource(R.string.apps_empty_installed)
            },
            description = "",
            icon = Icons.Rounded.SearchOff,
          )
        }
      }
    } else {
      itemsIndexed(
        items = uiState.filteredApps,
        key = { _, app -> "all_${app.packageName}" },
      ) { index, app ->
        val isPinned = pinnedSet.contains(app.packageName)
        val topRadius = if (index == 0) 24.dp else 6.dp
        val bottomRadius = if (index == uiState.filteredApps.lastIndex) 24.dp else 6.dp

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(
            topStart = topRadius,
            topEnd = topRadius,
            bottomStart = bottomRadius,
            bottomEnd = bottomRadius,
          ),
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          tonalElevation = 1.dp,
        ) {
          Column {
            val toggleCd = stringResource(R.string.apps_toggle_desc, app.label)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onTogglePinned(app.packageName) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics { contentDescription = toggleCd }
                .testTag("app_row_${app.packageName}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              AppIconAvatar(app = app, size = 44.dp, cornerRadius = 14.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = app.label,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = app.packageName,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Switch(
                checked = isPinned,
                onCheckedChange = { onTogglePinned(app.packageName) },
                thumbContent = if (isPinned) {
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
                modifier = Modifier.testTag("pin_switch_${app.packageName}"),
              )
            }
            if (index < uiState.filteredApps.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
              )
            }
          }
        }
      }
    }

    item(key = "bottom_spacer") {
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun PinnedAppRow(
  app: AppInfo,
  launchMode: LaunchMode,
  isDragging: Boolean,
  dragOffsetY: Float,
  canReorder: Boolean,
  onRowMeasured: (Int) -> Unit,
  onDragStart: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragEnd: () -> Unit,
  onToggleLaunchMode: () -> Unit,
  onRemove: () -> Unit,
) {
  val modeLabel = stringResource(
    if (launchMode == LaunchMode.BUBBLE) {
      R.string.apps_launch_mode_badge_bubble
    } else {
      R.string.apps_launch_mode_badge_fullscreen
    },
  )

  val rowScale by animateFloatAsState(
    targetValue = if (isDragging) 1.03f else 1f,
    animationSpec = ExpressiveMotion.iconBounceSpring(),
    label = "pinned_drag_scale",
  )
  val rowElevation by animateDpAsState(
    targetValue = if (isDragging) 10.dp else 0.dp,
    label = "pinned_drag_elevation",
  )
  val rowColor by animateColorAsState(
    targetValue = if (isDragging) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      Color.Transparent
    },
    label = "pinned_drag_color",
  )
  val dragHandleCd = stringResource(R.string.apps_drag_handle_cd, app.label)

  val latestOnDragStart by rememberUpdatedState(onDragStart)
  val latestOnDragDelta by rememberUpdatedState(onDragDelta)
  val latestOnDragEnd by rememberUpdatedState(onDragEnd)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .zIndex(if (isDragging) 1f else 0f)
      .onSizeChanged { onRowMeasured(it.height) }
      .graphicsLayer {
        translationY = dragOffsetY
        scaleX = rowScale
        scaleY = rowScale
        shadowElevation = rowElevation.toPx()
        shape = RoundedCornerShape(18.dp)
        clip = isDragging
      }
      .clip(RoundedCornerShape(18.dp))
      .background(rowColor)
      .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
      .testTag("pinned_row_${app.packageName}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Dedicated 48.dp drag handle target so dragging feels effortless and never conflicts with scroll.
    Box(
      modifier = Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(14.dp))
        .semantics { contentDescription = dragHandleCd }
        .then(
          if (canReorder) {
            Modifier.pointerInput(app.packageName) {
              detectDragGestures(
                onDragStart = { latestOnDragStart() },
                onDragEnd = { latestOnDragEnd() },
                onDragCancel = { latestOnDragEnd() },
                onDrag = { change, dragAmount ->
                  change.consume()
                  latestOnDragDelta(dragAmount.y)
                },
              )
            }
          } else {
            Modifier
          },
        )
        .testTag("drag_handle_${app.packageName}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.DragHandle,
        contentDescription = null,
        tint = if (isDragging) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (canReorder) 0.72f else 0.30f)
        },
        modifier = Modifier.size(22.dp),
      )
    }

    AppIconAvatar(app = app, size = 40.dp, cornerRadius = 12.dp)

    Column(
      modifier = Modifier
        .weight(1f)
        .padding(start = 4.dp),
    ) {
      Text(
        text = app.label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = modeLabel,
        style = MaterialTheme.typography.labelSmall,
        color = if (launchMode == LaunchMode.BUBBLE) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = 1,
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onToggleLaunchMode,
        modifier = Modifier.testTag("toggle_mode_${app.packageName}"),
      ) {
        Icon(
          imageVector = if (launchMode == LaunchMode.BUBBLE) {
            Icons.Rounded.OpenInNew
          } else {
            Icons.Rounded.OpenInFull
          },
          contentDescription = stringResource(R.string.apps_launch_mode_cd, app.label, modeLabel),
          tint = if (launchMode == LaunchMode.BUBBLE) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          modifier = Modifier.size(19.dp),
        )
      }
      IconButton(
        onClick = onRemove,
        modifier = Modifier.testTag("remove_pin_${app.packageName}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.apps_remove_desc, app.label),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
