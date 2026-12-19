package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PermissionHelper
import com.example.service.SidebarService
import com.example.ui.SidebarViewModel
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StyleScreen
import com.example.ui.theme.BordeTheme
import kotlinx.coroutines.launch

enum class BordeTab(
  @StringRes val labelRes: Int,
  @StringRes val titleRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  HOME(
    labelRes = R.string.nav_home,
    titleRes = R.string.app_name,
    selectedIcon = Icons.Rounded.Home,
    unselectedIcon = Icons.Outlined.Home,
    testTag = "nav_tab_home",
  ),
  APPS(
    labelRes = R.string.nav_apps,
    titleRes = R.string.apps_header_title,
    selectedIcon = Icons.Rounded.Apps,
    unselectedIcon = Icons.Outlined.Apps,
    testTag = "nav_tab_apps",
  ),
  STYLE(
    labelRes = R.string.nav_style,
    titleRes = R.string.style_header_title,
    selectedIcon = Icons.Rounded.Tune,
    unselectedIcon = Icons.Outlined.Tune,
    testTag = "nav_tab_style",
  ),
}

class MainActivity : ComponentActivity() {

  private val viewModel: SidebarViewModel by viewModels()
  private val pendingTabTarget = mutableStateOf<BordeTab?>(null)
  private val pendingTabTrigger = mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      handleNavigationIntent(intent)
    }
    enableEdgeToEdge()
    setContent {
      val targetTab by pendingTabTarget
      val tabTrigger by pendingTabTrigger
      BordeTheme {
        BordeApp(
          viewModel = viewModel,
          pendingTabTarget = targetTab,
          pendingTabTrigger = tabTrigger,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleNavigationIntent(intent)
  }

  private fun handleNavigationIntent(intent: Intent?) {
    if (intent == null) return
    when {
      intent.getBooleanExtra(SidebarService.EXTRA_OPEN_APP_PICKER, false) -> {
        intent.removeExtra(SidebarService.EXTRA_OPEN_APP_PICKER)
        pendingTabTarget.value = BordeTab.APPS
        pendingTabTrigger.intValue += 1
      }
      intent.getBooleanExtra(SidebarService.EXTRA_OPEN_STYLE_TAB, false) -> {
        intent.removeExtra(SidebarService.EXTRA_OPEN_STYLE_TAB)
        pendingTabTarget.value = BordeTab.STYLE
        pendingTabTrigger.intValue += 1
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BordeApp(
  viewModel: SidebarViewModel,
  pendingTabTarget: BordeTab?,
  pendingTabTrigger: Int,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  var currentTab by rememberSaveable { mutableStateOf(BordeTab.HOME) }
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  LaunchedEffect(pendingTabTrigger) {
    if (pendingTabTrigger > 0 && pendingTabTarget != null) {
      currentTab = pendingTabTarget
    }
  }

  val overlayHintMessage = stringResource(R.string.perm_overlay_required_hint)

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    viewModel.refreshPermissions()
  }

  val overlaySettingsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) {
    viewModel.refreshPermissions()
  }

  val usageAccessSettingsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) {
    viewModel.refreshPermissions()
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Return to Home tab on Back press when on secondary tabs
  BackHandler(enabled = currentTab != BordeTab.HOME) {
    currentTab = BordeTab.HOME
  }

  val requestOverlayPermission: () -> Unit = {
    overlaySettingsLauncher.launch(PermissionHelper.createOverlaySettingsIntent(context))
  }

  val requestUsageAccessPermission: () -> Unit = {
    usageAccessSettingsLauncher.launch(PermissionHelper.createUsageAccessSettingsIntent())
  }

  val requestNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (!PermissionHelper.hasNotificationPermission(context)) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      context.startActivity(PermissionHelper.createNotificationSettingsIntent(context))
    }
  }

  val onToggleService: (Boolean) -> Unit = { enabled ->
    val started = viewModel.setServiceEnabled(enabled)
    if (!started) {
      scope.launch {
        snackbarHostState.showSnackbar(overlayHintMessage)
      }
      requestOverlayPermission()
    }
  }

  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
    rememberTopAppBarState(),
  )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedScreen = maxWidth >= 840.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (isExpandedScreen) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
          Spacer(modifier = Modifier.weight(0.25f))
          BordeTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationRailItem(
              selected = selected,
              onClick = { currentTab = tab },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = stringResource(tab.labelRes),
                )
              },
              label = { Text(stringResource(tab.labelRes)) },
              modifier = Modifier.testTag(tab.testTag),
            )
          }
          Spacer(modifier = Modifier.weight(1f))
        }
      }

      Scaffold(
        modifier = Modifier
          .weight(1f)
          .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
          LargeTopAppBar(
            title = {
              Text(
                text = stringResource(currentTab.titleRes),
                style = MaterialTheme.typography.headlineMedium,
              )
            },
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.largeTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.surface,
              scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
          )
        },
        bottomBar = {
          if (!isExpandedScreen) {
            FloatingPillNavBar(
              currentTab = currentTab,
              onSelectTab = { currentTab = it },
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
              fadeIn(animationSpec = tween(220)) togetherWith
                fadeOut(animationSpec = tween(160))
            },
            label = "tab_content_transition",
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 720.dp),
          ) { tab ->
            when (tab) {
              BordeTab.HOME -> HomeScreen(
                uiState = uiState,
                onToggleService = onToggleService,
                onTogglePause = { viewModel.togglePause() },
                onStopService = { viewModel.stopService() },
                onRequestOverlayPermission = requestOverlayPermission,
                onRequestNotificationPermission = requestNotificationPermission,
                onRequestUsageAccessPermission = requestUsageAccessPermission,
                onNavigateToApps = { currentTab = BordeTab.APPS },
                onLaunchApp = { pkg -> viewModel.launchApp(pkg) },
                contentPadding = innerPadding,
              )

              BordeTab.APPS -> AppsScreen(
                uiState = uiState,
                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                onTogglePinned = { viewModel.togglePinnedApp(it) },
                onReorderPinned = { viewModel.reorderPinnedApps(it) },
                onRemovePinned = { viewModel.removePinnedApp(it) },
                onToggleLaunchMode = { viewModel.togglePerAppLaunchMode(it) },
                contentPadding = innerPadding,
              )

              BordeTab.STYLE -> StyleScreen(
                uiState = uiState,
                onSideChange = { viewModel.setSide(it) },
                onVerticalPositionChange = { viewModel.setVerticalPosition(it) },
                onHandleHeightChange = { viewModel.setHandleHeight(it) },
                onHandleThicknessChange = { viewModel.setHandleThickness(it) },
                onHandleOpacityChange = { viewModel.setHandleOpacity(it) },
                onHandleSensitivityChange = { viewModel.setHandleSensitivity(it) },
                onShowAppLabelsChange = { viewModel.setShowAppLabels(it) },
                onHideInLandscapeChange = { viewModel.setHideInLandscape(it) },
                onPanelLayoutChange = { viewModel.setPanelLayout(it) },
                onDefaultLaunchModeChange = { viewModel.setDefaultLaunchMode(it) },
                onFreeformWithShizukuChange = { viewModel.setFreeformWithShizukuEnabled(it) },
                onShizukuWindowModeChange = { viewModel.setShizukuWindowMode(it) },
                onRequestShizukuPermission = { viewModel.requestShizukuPermission() },
                onResetStyle = { viewModel.resetVisualStyle() },
                contentPadding = innerPadding,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingPillNavBar(
  currentTab: BordeTab,
  onSelectTab: (BordeTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 24.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 340.dp),
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
      tonalElevation = 6.dp,
      shadowElevation = 10.dp,
      border = BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
      ),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BordeTab.entries.forEach { tab ->
          val isSelected = currentTab == tab
          val indicatorColor by animateColorAsState(
            targetValue = if (isSelected) {
              MaterialTheme.colorScheme.secondaryContainer
            } else {
              Color.Transparent
            },
            label = "floating_nav_indicator",
          )
          val contentColor by animateColorAsState(
            targetValue = if (isSelected) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            label = "floating_nav_content",
          )

          Surface(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 52.dp)
              .clip(CircleShape)
              .semantics {
                selected = isSelected
                role = Role.Tab
              }
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = { onSelectTab(tab) },
              )
              .testTag(tab.testTag),
            shape = CircleShape,
            color = indicatorColor,
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = stringResource(tab.labelRes),
                tint = contentColor,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = stringResource(tab.labelRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

