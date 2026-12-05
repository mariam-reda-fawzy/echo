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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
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
import com.example.alert.AlertCapabilities
import com.example.data.local.CustomSoundEntity
import com.example.ui.components.EchoLogoMark
import com.example.ui.components.EchoSplashScreen
import com.example.ui.components.FullSoundAlertDialog
import com.example.ui.screens.AddCustomSoundScreen
import com.example.ui.screens.CustomizeAlertsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MySoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SoundAwareTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import com.example.util.EchoLocaleContext
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ROUTE_ADD_CUSTOM_SOUND = "add_custom_sound"
private const val ROUTE_CUSTOMIZE_ALERTS = "customize_alerts"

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
    MY_SOUNDS(
        route = "my_sounds",
        labelRes = R.string.nav_my_sounds,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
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
    val baseContext = LocalContext.current
    val language = uiState.preferences.language

    val echoLocaleContext = remember(baseContext, language) {
        EchoLocaleContext(
            language = language,
            localizedContext = LocaleHelper.createLocalizedContext(baseContext, language)
        )
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (uiState.preferences.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    SoundAwareTheme(
        darkTheme = useDarkTheme,
        isArabic = language == AppLanguage.ARABIC
    ) {
        CompositionLocalProvider(
            LocalEchoLocale provides echoLocaleContext,
            LocalLayoutDirection provides layoutDirection
        ) {
            EchoAppContent(
                uiState = uiState,
                viewModel = viewModel,
                baseContext = baseContext,
                echoLocaleContext = echoLocaleContext,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun EchoAppContent(
    uiState: SoundAwareUiState,
    viewModel: SoundAwareViewModel,
    baseContext: Context,
    echoLocaleContext: EchoLocaleContext,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(1050L)
            showSplash = false
        }
    }

    var editingCustomSound by remember { mutableStateOf<CustomSoundEntity?>(null) }
    var showFullAlertDialog by remember { mutableStateOf(false) }

    // Clear manual expanded banner dialog when activeAlert is dismissed
    val activeAlert = uiState.monitoring.activeAlert
    LaunchedEffect(activeAlert) {
        if (activeAlert == null) {
            showFullAlertDialog = false
        }
    }

    var hasMicPermission by remember {
        mutableStateOf(checkPermission(baseContext, Manifest.permission.RECORD_AUDIO))
    }
    var micPermissionDenied by remember { mutableStateOf(false) }
    var pendingMicAction by remember { mutableStateOf<PendingMicAction?>(null) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                checkPermission(baseContext, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = checkPermission(baseContext, Manifest.permission.RECORD_AUDIO)
                    if (hasMicPermission) micPermissionDenied = false
                    hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        checkPermission(baseContext, Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        true
                    }
                    viewModel.refreshCapabilities()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        viewModel.refreshCapabilities()
    }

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
        val micGranted = checkPermission(baseContext, Manifest.permission.RECORD_AUDIO)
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
            Uri.fromParts("package", baseContext.packageName, null)
        )
        baseContext.startActivity(intent)
    }

    val showFeedback: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TopLevelDestination.HOME.route
    val isTopLevelRoute = TopLevelDestination.entries.any { it.route == currentRoute }

    val navigateToDestination: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Full-focus Alert Dialog when active & expanded or high-priority
    if (showFullAlertDialog && activeAlert != null) {
        FullSoundAlertDialog(
            alert = activeAlert,
            isFlashlightActive = uiState.monitoring.isFlashlightActive,
            onDismiss = {
                showFullAlertDialog = false
                viewModel.dismissActiveAlert()
            },
            onSnooze = {
                showFullAlertDialog = false
                viewModel.snoozeActiveAlert(activeAlert.soundKey)
            },
            onStopFlashlight = viewModel::stopFlashlightPreview
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && isTopLevelRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopLevelDestination.entries.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val label = echoString(destination.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToDestination(destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
                    if (useNavRail && isTopLevelRoute) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                EchoLogoMark(
                                    size = 40.dp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
                                )
                            }
                        ) {
                            TopLevelDestination.entries.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val label = echoString(destination.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToDestination(destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
                                onExpandAlert = { showFullAlertDialog = true },
                                onDismissAlert = {
                                    showFullAlertDialog = false
                                    viewModel.dismissActiveAlert()
                                },
                                onSnoozeAlert = { soundKey ->
                                    showFullAlertDialog = false
                                    viewModel.snoozeActiveAlert(soundKey)
                                },
                                onStopFlashlight = viewModel::stopFlashlightPreview,
                                onNavigateToMySounds = {
                                    navigateToDestination(TopLevelDestination.MY_SOUNDS)
                                },
                                onNavigateToHistory = {
                                    navigateToDestination(TopLevelDestination.HISTORY)
                                },
                                onOpenFullScreenIntentSettings = {
                                    AlertCapabilities.openFullScreenIntentSettings(baseContext)
                                },
                                onOpenNotificationSettings = {
                                    AlertCapabilities.openNotificationSettings(baseContext)
                                },
                                onOpenBatterySettings = {
                                    AlertCapabilities.openBatteryOptimizationSettings(baseContext)
                                },
                                onOpenOverlaySettings = {
                                    AlertCapabilities.openOverlayPermissionSettings(baseContext)
                                }
                            )
                        }

                        composable(TopLevelDestination.MY_SOUNDS.route) {
                            MySoundsScreen(
                                enabledCategoryIds = uiState.preferences.enabledCategoryIds,
                                categoryAlertConfigs = uiState.preferences.categoryAlertConfigs,
                                customSounds = uiState.customSounds,
                                capabilities = uiState.capabilities,
                                flashlightConsentGranted = uiState.preferences.flashlightConsentGranted,
                                fullScreenConsentGranted = uiState.preferences.fullScreenConsentGranted,
                                liveCustomTest = uiState.monitoring.liveCustomTest,
                                playingCustomSoundId = uiState.playingCustomSoundId,
                                onToggleCategory = viewModel::setCategoryEnabled,
                                onSetAllCategories = viewModel::setAllCategoriesEnabled,
                                onSaveCategoryAlertConfig = { category, config ->
                                    viewModel.setCategoryAlertConfig(category, config)
                                    showFeedback(
                                        echoLocaleContext.getString(R.string.feedback_alerts_saved)
                                    )
                                },
                                onSaveCustomAlertConfig = { sound, config ->
                                    viewModel.setCustomSoundAlertConfig(sound, config)
                                    showFeedback(
                                        echoLocaleContext.getString(R.string.feedback_alerts_saved)
                                    )
                                },
                                onGrantFlashlightConsent = viewModel::grantFlashlightConsent,
                                onGrantFullScreenConsent = viewModel::grantFullScreenConsent,
                                onPreviewSoundAlert = { category, customSound, config ->
                                    viewModel.previewSoundAlert(category, customSound, config)
                                    if (!config.effectiveFullScreen()) {
                                        showFullAlertDialog = true
                                    }
                                },
                                onAddCustomSoundClick = {
                                    editingCustomSound = null
                                    navController.navigate(ROUTE_ADD_CUSTOM_SOUND)
                                },
                                onEditCustomSoundClick = { sound ->
                                    editingCustomSound = sound
                                    navController.navigate(ROUTE_ADD_CUSTOM_SOUND)
                                },
                                onToggleCustomEnabled = viewModel::setCustomSoundEnabled,
                                onDeleteCustomSound = { sound ->
                                    viewModel.deleteCustomSound(sound)
                                    showFeedback(
                                        echoLocaleContext.getString(R.string.feedback_sound_deleted, sound.name)
                                    )
                                },
                                onPlayCustomSound = viewModel::playCustomSoundSample,
                                onStartLiveTest = { sound ->
                                    ensureMicPermissionAndRun(PendingMicAction.StartLiveTest(sound))
                                },
                                onStopLiveTest = viewModel::stopLiveTestCustomSound,
                                onTriggerAlertPreview = { sound ->
                                    viewModel.triggerCustomSoundAlertPreview(sound)
                                    if (!sound.toAlertConfig().effectiveFullScreen()) {
                                        showFullAlertDialog = true
                                    }
                                }
                            )
                        }

                        composable(ROUTE_ADD_CUSTOM_SOUND) {
                            val target = editingCustomSound
                            AddCustomSoundScreen(
                                existingSound = target,
                                editorState = uiState.editorState,
                                onStartRecording = {
                                    ensureMicPermissionAndRun(PendingMicAction.StartCustomRecording)
                                },
                                onStopRecording = viewModel::stopCustomSampleRecording,
                                onImportAudioClick = {
                                    audioFilePickerLauncher.launch(arrayOf("audio/*"))
                                },
                                onPlayDraft = viewModel::playDraftSample,
                                onSave = { name, path, durationMs, sourceType, sigCsv, vib, notif, threshold, cooldown ->
                                    if (notif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.saveCustomSound(
                                        existing = target,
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
                                    editingCustomSound = null
                                    navController.popBackStack()
                                    showFeedback(
                                        echoLocaleContext.getString(R.string.feedback_sound_saved, name.trim())
                                    )
                                },
                                onCancel = { unsavedPath ->
                                    viewModel.resetEditorAndResumeMonitoring(unsavedPath)
                                    editingCustomSound = null
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable(TopLevelDestination.HISTORY.route) {
                            HistoryScreen(
                                records = uiState.filteredHistory,
                                totalCount = uiState.totalHistoryCount,
                                selectedFilter = uiState.selectedHistoryFilter,
                                onSelectFilter = viewModel::selectHistoryFilter,
                                onClearHistory = {
                                    viewModel.clearHistory()
                                    showFeedback(echoLocaleContext.getString(R.string.feedback_history_cleared))
                                },
                                onNavigateToHome = {
                                    navigateToDestination(TopLevelDestination.HOME)
                                }
                            )
                        }

                        composable(TopLevelDestination.SETTINGS.route) {
                            SettingsScreen(
                                preferences = uiState.preferences,
                                capabilities = uiState.capabilities,
                                totalHistoryCount = uiState.totalHistoryCount,
                                hasNotificationPermission = hasNotificationPermission,
                                onThemeModeSelected = viewModel::setThemeMode,
                                onLanguageSelected = { newLanguage ->
                                    if (newLanguage != uiState.preferences.language) {
                                        viewModel.setLanguage(newLanguage)
                                        val updatedCtx = LocaleHelper.createLocalizedContext(baseContext, newLanguage)
                                        showFeedback(updatedCtx.getString(R.string.feedback_language_updated))
                                    }
                                },
                                onOpenCustomizeAlerts = {
                                    viewModel.refreshCapabilities()
                                    navController.navigate(ROUTE_CUSTOMIZE_ALERTS)
                                },
                                onOpenFullScreenIntentSettings = {
                                    AlertCapabilities.openFullScreenIntentSettings(baseContext)
                                },
                                onOpenNotificationSettings = {
                                    AlertCapabilities.openNotificationSettings(baseContext)
                                },
                                onOpenBatterySettings = {
                                    AlertCapabilities.openBatteryOptimizationSettings(baseContext)
                                },
                                onOpenOverlaySettings = {
                                    AlertCapabilities.openOverlayPermissionSettings(baseContext)
                                },
                                onOpenAppInfoSettings = {
                                    AlertCapabilities.openAppInfoSettings(baseContext)
                                },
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
                                onVibrationEnabledChange = viewModel::setVibrationEnabled,
                                onTestVibration = {
                                    viewModel.testVibration()
                                    showFeedback(echoLocaleContext.getString(R.string.feedback_vibration_tested))
                                },
                                onVisualAlertOverlayChange = viewModel::setVisualAlertOverlayEnabled,
                                onAlertCooldownChange = viewModel::setAlertCooldownSeconds,
                                onConfidenceThresholdChange = viewModel::setConfidenceThreshold,
                                onClearHistory = {
                                    viewModel.clearHistory()
                                    showFeedback(echoLocaleContext.getString(R.string.feedback_history_cleared))
                                }
                            )
                        }

                        composable(ROUTE_CUSTOMIZE_ALERTS) {
                            CustomizeAlertsScreen(
                                preferences = uiState.preferences,
                                capabilities = uiState.capabilities,
                                isFlashlightActive = uiState.monitoring.isFlashlightActive,
                                onGrantFlashlightConsent = viewModel::grantFlashlightConsent,
                                onGrantFullScreenConsent = viewModel::grantFullScreenConsent,
                                onPreviewStyle = { style, flashDuration, flashSpeed, fsDuration, snooze, combined, flashConsent, fsConsent ->
                                    viewModel.previewGlobalAlertStyle(
                                        style = style,
                                        flashDurationSeconds = flashDuration,
                                        flashSpeed = flashSpeed,
                                        fullScreenDurationSeconds = fsDuration,
                                        snoozeEnabled = snooze,
                                        combinedOptions = combined,
                                        flashlightConsentGranted = flashConsent,
                                        fullScreenConsentGranted = fsConsent
                                    )
                                    val opensFullScreenActivity = style == com.example.model.AlertStyle.FULL_SCREEN_ALERT ||
                                        (style == com.example.model.AlertStyle.COMBINED && combined.fullScreen)
                                    if (!opensFullScreenActivity) {
                                        showFullAlertDialog = true
                                    }
                                },
                                onStopFlashlight = viewModel::stopFlashlightPreview,
                                onSave = { style, flashEnabled, flashConsent, flashDuration, flashSpeed, fsEnabled, fsConsent, fsDuration, snooze, combined ->
                                    viewModel.saveAlertExperienceSettings(
                                        defaultAlertStyle = style,
                                        flashlightAlertEnabled = flashEnabled,
                                        flashlightConsentGranted = flashConsent,
                                        flashDurationSeconds = flashDuration,
                                        flashSpeed = flashSpeed,
                                        fullScreenAlertEnabled = fsEnabled,
                                        fullScreenConsentGranted = fsConsent,
                                        fullScreenDurationSeconds = fsDuration,
                                        fullScreenSnoozeEnabled = snooze,
                                        combinedOptions = combined
                                    )
                                    navController.popBackStack()
                                    showFeedback(
                                        echoLocaleContext.getString(R.string.feedback_alerts_saved)
                                    )
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }

        // Minimal, elegant Echo splash overlay on initial app start
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 360))
        ) {
            EchoSplashScreen()
        }
    }
}

private fun checkPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
