package com.example.service

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppInfo
import com.example.data.LaunchMode
import com.example.data.PanelLayout
import com.example.data.SidebarSettings
import com.example.data.SidebarSide
import com.example.ui.theme.ExpressiveMotion
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun EdgeHandlePill(
  settings: SidebarSettings,
  isPressed: Boolean,
  isDragging: Boolean,
  pullOffsetPx: Float,
  modifier: Modifier = Modifier,
) {
  val isRight = settings.side == SidebarSide.RIGHT

  val scaleY by animateFloatAsState(
    targetValue = when {
      isDragging -> 1.18f
      isPressed -> 1.10f
      else -> 1f
    },
    animationSpec = ExpressiveMotion.iconBounceSpring(),
    label = "handle_scale_y",
  )
  val scaleX by animateFloatAsState(
    targetValue = when {
      isDragging -> 1.38f
      isPressed -> 1.22f
      else -> 1f
    },
    animationSpec = ExpressiveMotion.iconBounceSpring(),
    label = "handle_scale_x",
  )

  val handleCd = stringResource(R.string.overlay_handle_cd)
  val effectiveAlpha = if (isDragging) 1f else settings.handleOpacity
  val pillColor = MaterialTheme.colorScheme.primary.copy(alpha = effectiveAlpha)
  val rimColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
    alpha = if (isDragging) 0.96f else (settings.handleOpacity * 0.85f).coerceIn(0.3f, 0.9f),
  )

  // Touch handling (inward swipe-to-open & 350ms long-press vertical drag) lives in SidebarService's OnTouchListener.
  Box(
    modifier = modifier
      .width(settings.handleSensitivity.touchWidthDp.dp)
      .height(settings.handleHeightDp.dp + 24.dp)
      .semantics { contentDescription = handleCd }
      .testTag("overlay_edge_handle"),
    contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart,
  ) {
    Surface(
      modifier = Modifier
        .padding(horizontal = 3.dp)
        .width(settings.handleThicknessDp.dp)
        .height(settings.handleHeightDp.dp)
        .graphicsLayer {
          this.scaleX = scaleX
          this.scaleY = scaleY
          translationX = (pullOffsetPx * 0.22f).coerceIn(-18f, 18f)
        },
      shape = CircleShape,
      color = pillColor,
      border = BorderStroke(if (isDragging) 1.6.dp else 1.2.dp, rimColor),
      shadowElevation = if (isDragging) 10.dp else 6.dp,
    ) {}
  }
}

@Composable
fun EdgePanelOverlay(
  settings: SidebarSettings,
  pinnedApps: List<AppInfo>,
  recentApps: List<AppInfo>,
  isClosing: Boolean,
  onDismissRequest: () -> Unit,
  onDismissFinished: () -> Unit,
  onAppLaunch: (AppInfo, LaunchMode) -> Unit,
  onRecentSwitch: (AppInfo) -> Unit,
  onRecentForceStop: (AppInfo) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAppPicker: () -> Unit,
  onTapHaptic: (View) -> Unit = { view ->
    view.performHapticFeedback(
      HapticFeedbackConstants.CONTEXT_CLICK,
      HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
    )
  },
  onForceStopHaptic: (View) -> Unit = { view ->
    view.performHapticFeedback(
      HapticFeedbackConstants.LONG_PRESS,
      HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
    )
  },
  onPanelTransform: (translationX: Float, scale: Float, alpha: Float) -> Unit = { _, _, _ -> },
) {
  val isRight = settings.side == SidebarSide.RIGHT
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current

  val progress = remember { Animatable(0f) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isClosing) {
    if (!isClosing) {
      progress.animateTo(1f, animationSpec = ExpressiveMotion.panelProgressSpring())
    } else {
      progress.animateTo(0f, animationSpec = tween(durationMillis = 200))
      onDismissFinished()
    }
  }

  val slideDistancePx = with(density) { 180.dp.toPx() }
  val dismissThresholdPx = with(density) { 72.dp.toPx() }
  val currentTranslationX =
    ((1f - progress.value) * slideDistancePx).let { if (isRight) it else -it } + dragOffsetPx
  val currentScale = 0.90f + (0.10f * progress.value)
  val currentAlpha = progress.value.coerceIn(0f, 1f)

  LaunchedEffect(currentTranslationX, currentScale, currentAlpha) {
    onPanelTransform(currentTranslationX, currentScale, currentAlpha)
  }

  val panelShape = RoundedCornerShape(28.dp)
  val panelWidth = if (settings.panelLayout == PanelLayout.GRID) 216.dp else 108.dp

  Surface(
    modifier = Modifier
      .width(panelWidth)
      .fillMaxHeight()
      .pointerInput(isRight) {
        detectHorizontalDragGestures(
          onDragStart = { dragOffsetPx = 0f },
          onDragEnd = {
            val pushedOut = if (isRight) {
              dragOffsetPx > dismissThresholdPx
            } else {
              dragOffsetPx < -dismissThresholdPx
            }
            if (pushedOut || abs(dragOffsetPx) > dismissThresholdPx * 1.4f) {
              onDismissRequest()
            } else {
              scope.launch {
                val back = Animatable(dragOffsetPx)
                back.animateTo(0f, animationSpec = ExpressiveMotion.panelProgressSpring()) {
                  dragOffsetPx = value
                }
              }
            }
          },
          onDragCancel = { dragOffsetPx = 0f },
          onHorizontalDrag = { _, dragAmount ->
            val candidate = dragOffsetPx + dragAmount
            dragOffsetPx = if (isRight) candidate.coerceAtLeast(-24f) else candidate.coerceAtMost(24f)
          },
        )
      }
      // Consume taps inside the panel so they don't trigger outside dismiss.
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
      )
      .testTag("overlay_panel_surface"),
    shape = panelShape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 6.dp,
    shadowElevation = 4.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
          // Prominent Recent Apps switcher capsule (up to 5 running/recent apps, excluding pinned).
          if (recentApps.isNotEmpty()) {
            val recentCd = stringResource(R.string.overlay_recent_apps_cd)
            val displayRecents = recentApps.take(5)

            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .semantics { contentDescription = recentCd }
                .testTag("overlay_recent_apps_section"),
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = stringResource(R.string.overlay_recents_header),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )

                if (settings.panelLayout == PanelLayout.GRID) {
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    displayRecents.chunked(3).forEach { rowApps ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        rowApps.forEach { app ->
                          OverlayAppItem(
                            app = app,
                            showLabel = settings.showAppLabels,
                            launchMode = LaunchMode.FULLSCREEN,
                            onTapHaptic = onTapHaptic,
                            onLongPressHaptic = onForceStopHaptic,
                            onClick = { onRecentSwitch(app) },
                            onLongClick = { onRecentForceStop(app) },
                            iconSize = 50.dp,
                            horizontalPadding = 2.dp,
                            modifier = Modifier
                              .weight(1f, fill = false)
                              .testTag("recent_app_${app.packageName}"),
                          )
                        }
                      }
                    }
                  }
                } else {
                  val recentsListState = rememberLazyListState()
                  val showRecentsTopFade by remember { derivedStateOf { recentsListState.canScrollBackward } }
                  val showRecentsBottomFade by remember { derivedStateOf { recentsListState.canScrollForward } }
                  LazyColumn(
                    state = recentsListState,
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(max = 264.dp)
                      .fadingVerticalEdges(
                        showTopFade = showRecentsTopFade,
                        showBottomFade = showRecentsBottomFade,
                        fadeLengthDp = 12f,
                      ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    items(displayRecents, key = { it.packageName }) { app ->
                      OverlayAppItem(
                        app = app,
                        showLabel = settings.showAppLabels,
                        launchMode = LaunchMode.FULLSCREEN,
                        onTapHaptic = onTapHaptic,
                        onLongPressHaptic = onForceStopHaptic,
                        onClick = { onRecentSwitch(app) },
                        onLongClick = { onRecentForceStop(app) },
                        iconSize = 50.dp,
                        modifier = Modifier
                          .fillMaxWidth()
                          .testTag("recent_app_${app.packageName}"),
                      )
                    }
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Subtle Expressive pill divider between recent apps capsule and pinned apps
            Box(
              modifier = Modifier
                .width(34.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
            )

            Spacer(modifier = Modifier.height(6.dp))
          }

          // Pinned apps content fills remaining height below recent apps and scrolls smoothly.
          // When pinnedApps is empty, only the circular '+' button is rendered inside this section.
          val listState = rememberLazyListState()
          val gridState = rememberLazyGridState()

          AnimatedContent(
            targetState = settings.panelLayout,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "overlay_layout_transition",
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) { layout ->
            if (layout == PanelLayout.GRID) {
              val showTopFade by remember { derivedStateOf { gridState.canScrollBackward } }
              val showBottomFade by remember { derivedStateOf { gridState.canScrollForward } }
              LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                  .fillMaxSize()
                  .fadingVerticalEdges(showTopFade = showTopFade, showBottomFade = showBottomFade)
                  .testTag("overlay_pinned_apps_grid"),
              ) {
                items(pinnedApps, key = { it.packageName }) { app ->
                  val effectiveMode = settings.effectiveLaunchModeFor(app.packageName)
                  OverlayAppItem(
                    app = app,
                    showLabel = settings.showAppLabels,
                    launchMode = effectiveMode,
                    onTapHaptic = onTapHaptic,
                    onClick = { onAppLaunch(app, effectiveMode) },
                    onLongClick = { onAppLaunch(app, effectiveMode.alternate()) },
                  )
                }
                item(key = "add_apps_button") {
                  OverlayAddAppsButton(
                    onTapHaptic = onTapHaptic,
                    onClick = onOpenAppPicker,
                  )
                }
              }
            } else {
              val showTopFade by remember { derivedStateOf { listState.canScrollBackward } }
              val showBottomFade by remember { derivedStateOf { listState.canScrollForward } }
              LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .fillMaxSize()
                  .fadingVerticalEdges(showTopFade = showTopFade, showBottomFade = showBottomFade)
                  .testTag("overlay_pinned_apps_list"),
              ) {
                items(pinnedApps, key = { it.packageName }) { app ->
                  val effectiveMode = settings.effectiveLaunchModeFor(app.packageName)
                  OverlayAppItem(
                    app = app,
                    showLabel = settings.showAppLabels,
                    launchMode = effectiveMode,
                    onTapHaptic = onTapHaptic,
                    onClick = { onAppLaunch(app, effectiveMode) },
                    onLongClick = { onAppLaunch(app, effectiveMode.alternate()) },
                  )
                }
                item(key = "add_apps_button") {
                  OverlayAddAppsButton(
                    onTapHaptic = onTapHaptic,
                    onClick = onOpenAppPicker,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
          )
          Spacer(modifier = Modifier.height(2.dp))

          // Bottom quick controls (settings, plus close in grid mode)
          if (settings.panelLayout == PanelLayout.GRID) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("overlay_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = stringResource(R.string.overlay_settings_cd),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
              IconButton(
                onClick = onDismissRequest,
                modifier = Modifier.testTag("overlay_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.overlay_close_cd),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          } else {
            Box(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("overlay_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = stringResource(R.string.overlay_settings_cd),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OverlayAppItem(
  app: AppInfo,
  showLabel: Boolean,
  launchMode: LaunchMode,
  onTapHaptic: (View) -> Unit,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier.fillMaxWidth(),
  iconSize: Dp = 56.dp,
  horizontalPadding: Dp = 4.dp,
  onLongPressHaptic: ((View) -> Unit)? = null,
) {
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.86f else 1f,
    animationSpec = ExpressiveMotion.iconBounceSpring(),
    label = "app_icon_bounce",
  )

  Column(
    modifier = modifier
      .widthIn(min = 48.dp)
      .heightIn(min = 48.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(18.dp))
      .combinedClickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(bounded = true),
        onClick = {
          onTapHaptic(view)
          onClick()
        },
        onLongClick = {
          if (onLongPressHaptic != null) {
            onLongPressHaptic(view)
          } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          }
          onLongClick()
        },
      )
      .padding(horizontal = horizontalPadding, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(if (showLabel) 4.dp else 0.dp),
  ) {
    Box(contentAlignment = Alignment.BottomEnd) {
      Surface(
        modifier = Modifier.size(iconSize),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 2.dp,
      ) {
        if (app.icon != null) {
          Image(
            bitmap = app.icon,
            contentDescription = app.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .padding(3.dp)
              .clip(RoundedCornerShape(15.dp)),
          )
        } else {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = app.label.take(1).uppercase(),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      // Subtle badge when the app defaults to bubble/floating launch mode
      if (launchMode == LaunchMode.BUBBLE) {
        Surface(
          modifier = Modifier.size(20.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.OpenInNew,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(11.dp),
            )
          }
        }
      }
    }

    if (showLabel) {
      Text(
        text = app.label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .alpha(0.92f),
      )
    }
  }
}

@Composable
private fun OverlayAddAppsButton(
  onTapHaptic: (View) -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier.fillMaxWidth(),
) {
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.88f else 1f,
    animationSpec = ExpressiveMotion.iconBounceSpring(),
    label = "add_apps_bounce",
  )

  Column(
    modifier = modifier
      .widthIn(min = 48.dp)
      .heightIn(min = 48.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(18.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(bounded = true),
        onClick = {
          onTapHaptic(view)
          onClick()
        },
      )
      .padding(horizontal = 4.dp, vertical = 6.dp)
      .testTag("overlay_add_apps_button"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      modifier = Modifier.size(56.dp),
      shape = CircleShape,
      color = MaterialTheme.colorScheme.secondaryContainer,
      tonalElevation = 2.dp,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = stringResource(R.string.overlay_add_apps_cd),
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

private fun Modifier.fadingVerticalEdges(
  showTopFade: Boolean,
  showBottomFade: Boolean,
  fadeLengthDp: Float = 16f,
): Modifier {
  if (!showTopFade && !showBottomFade) return this
  return this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
      drawContent()
      val fadePx = (fadeLengthDp * density).coerceAtMost(size.height / 2f)
      if (fadePx <= 0f) return@drawWithContent
      if (showTopFade) {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black),
            startY = 0f,
            endY = fadePx,
          ),
          blendMode = BlendMode.DstIn,
        )
      }
      if (showBottomFade) {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color.Black, Color.Transparent),
            startY = size.height - fadePx,
            endY = size.height,
          ),
          blendMode = BlendMode.DstIn,
        )
      }
    }
}

