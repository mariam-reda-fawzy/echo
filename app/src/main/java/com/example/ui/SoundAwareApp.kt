package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.CustomSoundEntity
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MySoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundsScreen

private enum class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    SOUNDS(
        route = "sounds",
        labelRes = R.string.nav_sounds,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_sounds"
    ),
    MY_SOUNDS(
        route = "my_sounds",
        labelRes = R.string.nav_my_sounds,
        selectedIcon = Icons.Rounded.RecordVoiceOver,
        unselectedIcon = Icons.Outlined.RecordVoiceOver,
        testTag = "nav_my_sounds"
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
}

private sealed class PendingMicAction {
    data object StartMonitoring : PendingMicAction()
    data object StartCustomRecording : PendingMicAction()
    data class StartLiveTest(val sound: CustomSoundEntity) : PendingMicAction()
}

@Composable
fun SoundAwareApp(
    viewModel: SoundAwareViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()

    var hasMicPermission by remember {
        mutableStateOf(checkPermission(context, Manifest.permission.RECORD_AUDIO))
    }
    var micPermissionDenied by remember { mutableStateOf(false) }
    var pendingMicAction by remember { mutableStateOf<PendingMicAction?>(null) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                checkPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        )
    }

    // Re-check permissions when returning from Android App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = checkPermission(context, Manifest.permission.RECORD_AUDIO)
                if (hasMicPermission) micPermissionDenied = false
                hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    checkPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Zero-permission Storage Access Framework picker for importing custom sound files
    val audioFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importCustomAudioFile(uri)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            micPermissionDenied = false
            when (action) {
                PendingMicAction.StartMonitoring, null -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        uiState.preferences.notificationsEnabled &&
                        !hasNotificationPermission
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.startListening()
                }
                PendingMicAction.StartCustomRecording -> {
                    viewModel.startCustomSampleRecording()
                }
                is PendingMicAction.StartLiveTest -> {
                    viewModel.startLiveTestCustomSound(action.sound)
                }
            }
        } else {
            micPermissionDenied = true
        }
    }

    val ensureMicPermissionAndRun: (PendingMicAction) -> Unit = { action ->
        val micGranted = checkPermission(context, Manifest.permission.RECORD_AUDIO)
        hasMicPermission = micGranted
        if (micGranted) {
            when (action) {
                PendingMicAction.StartMonitoring -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        uiState.preferences.notificationsEnabled &&
                        !hasNotificationPermission
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.startListening()
                }
                PendingMicAction.StartCustomRecording -> {
                    viewModel.startCustomSampleRecording()
                }
                is PendingMicAction.StartLiveTest -> {
                    viewModel.startLiveTestCustomSound(action.sound)
                }
            }
        } else {
            pendingMicAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        context.startActivity(intent)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TopLevelDestination.HOME.route

    val navigateToDestination: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToDestination(destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToDestination(destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TopLevelDestination.HOME.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(TopLevelDestination.HOME.route) {
                        HomeScreen(
                            uiState = uiState,
                            hasMicPermission = hasMicPermission,
                            micPermissionDeniedPermanently = micPermissionDenied,
                            onStartListeningClick = {
                                ensureMicPermissionAndRun(PendingMicAction.StartMonitoring)
                            },
                            onStopListeningClick = viewModel::stopListening,
                            onRequestMicPermission = {
                                pendingMicAction = PendingMicAction.StartMonitoring
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onOpenAppSettings = openAppSettings,
                            onRetryModelSetup = viewModel::retryModelSetup,
                            onDismissAlert = viewModel::dismissActiveAlert,
                            onNavigateToSounds = {
                                navigateToDestination(TopLevelDestination.SOUNDS)
                            },
                            onNavigateToHistory = {
                                navigateToDestination(TopLevelDestination.HISTORY)
                            }
                        )
                    }

                    composable(TopLevelDestination.SOUNDS.route) {
                        SoundsScreen(
                            enabledCategoryIds = uiState.preferences.enabledCategoryIds,
                            onToggleCategory = viewModel::setCategoryEnabled,
                            onSetAllCategories = viewModel::setAllCategoriesEnabled
                        )
                    }

                    composable(TopLevelDestination.MY_SOUNDS.route) {
                        MySoundsScreen(
                            customSounds = uiState.customSounds,
                            editorState = uiState.editorState,
                            liveCustomTest = uiState.monitoring.liveCustomTest,
                            playingCustomSoundId = uiState.playingCustomSoundId,
                            onStartSampleRecording = {
                                ensureMicPermissionAndRun(PendingMicAction.StartCustomRecording)
                            },
                            onStopSampleRecording = viewModel::stopCustomSampleRecording,
                            onLaunchAudioImporter = {
                                audioFilePickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onPlayDraftSample = viewModel::playDraftSample,
                            onSaveCustomSound = { existing, name, path, durationMs, sourceType, sigCsv, vib, notif, threshold, cooldown ->
                                if (notif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.saveCustomSound(
                                    existing = existing,
                                    name = name,
                                    filePath = path,
                                    durationMs = durationMs,
                                    sourceType = sourceType,
                                    signatureCsv = sigCsv,
                                    vibrationEnabled = vib,
                                    notificationEnabled = notif,
                                    confidenceThreshold = threshold,
                                    cooldownSeconds = cooldown
                                )
                            },
                            onDismissEditor = viewModel::resetEditorAndResumeMonitoring,
                            onToggleEnabled = viewModel::setCustomSoundEnabled,
                            onDeleteCustomSound = viewModel::deleteCustomSound,
                            onPlayCustomSound = viewModel::playCustomSoundSample,
                            onStartLiveTest = { sound ->
                                ensureMicPermissionAndRun(PendingMicAction.StartLiveTest(sound))
                            },
                            onStopLiveTest = viewModel::stopLiveTestCustomSound,
                            onTriggerAlertPreview = viewModel::triggerCustomSoundAlertPreview
                        )
                    }

                    composable(TopLevelDestination.HISTORY.route) {
                        HistoryScreen(
                            records = uiState.filteredHistory,
                            totalCount = uiState.totalHistoryCount,
                            selectedFilter = uiState.selectedHistoryFilter,
                            onSelectFilter = viewModel::selectHistoryFilter,
                            onClearHistory = viewModel::clearHistory
                        )
                    }

                    composable(TopLevelDestination.SETTINGS.route) {
                        SettingsScreen(
                            preferences = uiState.preferences,
                            modelState = uiState.monitoring.modelState,
                            totalHistoryCount = uiState.totalHistoryCount,
                            hasNotificationPermission = hasNotificationPermission,
                            onConfidenceThresholdChange = viewModel::setConfidenceThreshold,
                            onVibrationEnabledChange = viewModel::setVibrationEnabled,
                            onNotificationsEnabledChange = { enabled ->
                                viewModel.setNotificationsEnabled(enabled)
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onTestVibration = viewModel::testVibration,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }
        }
    }
}

private fun checkPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
