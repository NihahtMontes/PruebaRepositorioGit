package com.nihaht.lockapp.ui.main

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.data.AppSettings
import com.nihaht.lockapp.diagnostics.ErrorLog
import com.nihaht.lockapp.permissions.PermissionChecker
import com.nihaht.lockapp.ui.applist.AppListScreen
import com.nihaht.lockapp.ui.applist.AppListViewModel
import com.nihaht.lockapp.ui.applist.AppLockEditorScreen
import com.nihaht.lockapp.ui.diagnostics.DiagnosticsScreen
import com.nihaht.lockapp.ui.diagnostics.DiagnosticsViewModel
import com.nihaht.lockapp.ui.gate.MasterSetupScreen
import com.nihaht.lockapp.ui.gate.MasterUnlockScreen
import com.nihaht.lockapp.ui.permissions.PermissionsScreen
import com.nihaht.lockapp.ui.settings.BackgroundScreen
import com.nihaht.lockapp.ui.settings.ChangeMasterScreen
import com.nihaht.lockapp.ui.settings.IconDisguiseScreen
import com.nihaht.lockapp.ui.components.AppPickerScreen
import com.nihaht.lockapp.ui.habits.ContentFilterScreen
import com.nihaht.lockapp.ui.habits.FocusScreen
import com.nihaht.lockapp.ui.habits.NightScheduleScreen
import com.nihaht.lockapp.ui.habits.PauseSettingsScreen
import com.nihaht.lockapp.ui.habits.StreakScreen
import com.nihaht.lockapp.ui.settings.SettingsScreen

private object Routes {
    const val APPS = "apps"
    const val APP = "app/{pkg}"
    const val SETTINGS = "settings"
    const val CHANGE_MASTER = "change_master"
    const val BACKGROUND = "background"
    const val PERMISSIONS = "permissions"
    const val ONBOARDING = "onboarding"
    const val DIAGNOSTICS = "diagnostics"
    const val ICON = "icon"
    const val NIGHT = "night"
    const val NIGHT_APPS = "night_apps"
    const val FOCUS = "focus"
    const val FOCUS_APPS = "focus_apps"
    const val PAUSE = "pause"
    const val CONTENT_FILTER = "content_filter"
    const val STREAK = "streak"

    fun app(packageName: String) = "app/${Uri.encode(packageName)}"
}

/**
 * Solo ejecuta [block] si esta pantalla sigue activa. Evita que dos toques
 * rápidos en "Atrás" saquen dos pantallas y dejen la app en blanco.
 */
private inline fun NavBackStackEntry.ifResumed(block: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) block()
}

/** Raíz de la interfaz: primero el PIN maestro y después la navegación normal. */
@Composable
fun LockAppRoot(
    mainViewModel: MainViewModel,
    appListViewModel: AppListViewModel,
    onRequestMasterBiometric: () -> Unit,
) {
    val gate by mainViewModel.gate.collectAsStateWithLifecycle()
    val busy by mainViewModel.busy.collectAsStateWithLifecycle()
    val masterEntry by mainViewModel.masterEntry.state.collectAsStateWithLifecycle()
    val rootSettings by mainViewModel.settings.collectAsStateWithLifecycle()
    val haptics = rootSettings?.patternHaptics ?: true

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (gate) {
            Gate.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            Gate.SETUP -> MasterSetupScreen(
                busy = busy,
                haptics = haptics,
                onChosen = mainViewModel::createMasterCredential,
            )
            Gate.LOCKED -> {
                val biometric = mainViewModel.canUseBiometricForMaster()
                LaunchedEffect(Unit) {
                    if (biometric && masterEntry.lockoutRemainingMs == 0L) onRequestMasterBiometric()
                }
                MasterUnlockScreen(
                    kind = mainViewModel.masterKind(),
                    entry = masterEntry,
                    controller = mainViewModel.masterEntry,
                    biometricAvailable = biometric,
                    haptics = haptics,
                    onBiometric = onRequestMasterBiometric,
                )
            }
            Gate.UNLOCKED -> {
                val settings by mainViewModel.settings.collectAsStateWithLifecycle()
                settings?.let { MainNavigation(it, mainViewModel, appListViewModel) }
            }
        }
    }
}

@Composable
private fun MainNavigation(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    appListViewModel: AppListViewModel,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val busy by mainViewModel.busy.collectAsStateWithLifecycle()
    val openDiagnostics by mainViewModel.openDiagnostics.collectAsStateWithLifecycle()
    var protectionReady by remember {
        mutableStateOf(PermissionChecker.isProtectionReady(context, settings.detectionMode))
    }
    var serviceResponding by remember { mutableStateOf(true) }
    var crashToReview by remember { mutableStateOf(ErrorLog.hasUnseenCrash()) }
    // Si el modo elegido no tiene sus permisos, se empieza por el asistente.
    val start = remember { if (protectionReady) Routes.APPS else Routes.ONBOARDING }

    LifecycleResumeEffect(settings.detectionMode) {
        protectionReady = PermissionChecker.isProtectionReady(context, settings.detectionMode)
        serviceResponding = settings.detectionMode != com.nihaht.lockapp.data.DetectionMode.ACCESSIBILITY ||
            !PermissionChecker.isAccessibilityServiceEnabled(context) ||
            context.appContainer.status.accessibilityConnected
        crashToReview = ErrorLog.hasUnseenCrash()
        appListViewModel.refresh()
        onPauseOrDispose { }
    }

    // Abierto desde un aviso: ir directamente al diagnóstico.
    LaunchedEffect(openDiagnostics) {
        if (openDiagnostics) {
            mainViewModel.consumeOpenDiagnostics()
            navController.navigate(Routes.DIAGNOSTICS) { launchSingleTop = true }
        }
    }

    NavHost(navController = navController, startDestination = start) {
        composable(Routes.ONBOARDING) { entry ->
            PermissionsScreen(
                isOnboarding = true,
                detectionMode = settings.detectionMode,
                onOpeningSystemSettings = mainViewModel::allowSystemSettingsTemporarily,
                onContinue = {
                    entry.ifResumed {
                        navController.navigate(Routes.APPS) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.PERMISSIONS) { entry ->
            PermissionsScreen(
                isOnboarding = false,
                detectionMode = settings.detectionMode,
                onOpeningSystemSettings = mainViewModel::allowSystemSettingsTemporarily,
                onContinue = { entry.ifResumed { navController.popBackStack() } },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.APPS) { entry ->
            AppListScreen(
                viewModel = appListViewModel,
                paused = settings.paused,
                protectionReady = protectionReady,
                serviceResponding = serviceResponding,
                crashToReview = crashToReview,
                onOpenApp = { pkg -> entry.ifResumed { navController.navigate(Routes.app(pkg)) } },
                onOpenSettings = { entry.ifResumed { navController.navigate(Routes.SETTINGS) } },
                onOpenPermissions = { entry.ifResumed { navController.navigate(Routes.PERMISSIONS) } },
                onOpenDiagnostics = { entry.ifResumed { navController.navigate(Routes.DIAGNOSTICS) } },
                onOpenFocus = { entry.ifResumed { navController.navigate(Routes.FOCUS) } },
                onOpenStreak = { entry.ifResumed { navController.navigate(Routes.STREAK) } },
                focusActive = settings.focusEndAt > System.currentTimeMillis(),
                focusRemainingMin = com.nihaht.lockapp.service.HabitGate.focusRemainingMin(settings.focusEndAt, System.currentTimeMillis()),
            )
        }
        composable(
            route = Routes.APP,
            arguments = listOf(navArgument("pkg") { type = NavType.StringType }),
        ) { entry ->
            val packageName = entry.arguments?.getString("pkg").orEmpty()
            AppLockEditorScreen(
                packageName = packageName,
                viewModel = appListViewModel,
                biometricHardware = settings.biometricEnabled && mainViewModel.isBiometricHardwareAvailable(),
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(
                settings = settings,
                biometricHardware = mainViewModel.isBiometricHardwareAvailable(),
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onChangeMaster = {
                    entry.ifResumed {
                        mainViewModel.startChangeMaster()
                        navController.navigate(Routes.CHANGE_MASTER)
                    }
                },
                onBiometricChange = mainViewModel::setBiometricEnabled,
                onPausedChange = mainViewModel::setPaused,
                onGraceChange = mainViewModel::setGracePeriod,
                onRelockChange = mainViewModel::setRelockOnScreenOff,
                onDetectionModeChange = mainViewModel::setDetectionMode,
                onPatternHapticsChange = mainViewModel::setPatternHaptics,
                onLockSystemSettingsChange = mainViewModel::setLockSystemSettings,
                onAllowSettingsTemporarily = mainViewModel::allowSystemSettingsTemporarily,
                onDeactivateAdmin = mainViewModel::deactivateDeviceAdmin,
                onProtectRecentsChange = mainViewModel::setProtectRecents,
                onOpenBackground = { entry.ifResumed { navController.navigate(Routes.BACKGROUND) } },
                onOpenIcon = { entry.ifResumed { navController.navigate(Routes.ICON) } },
                onOpenNight = { entry.ifResumed { navController.navigate(Routes.NIGHT) } },
                onOpenFocus = { entry.ifResumed { navController.navigate(Routes.FOCUS) } },
                onOpenPause = { entry.ifResumed { navController.navigate(Routes.PAUSE) } },
                onOpenContentFilter = { entry.ifResumed { navController.navigate(Routes.CONTENT_FILTER) } },
                onOpenStreak = { entry.ifResumed { navController.navigate(Routes.STREAK) } },
                onOpenPermissions = { entry.ifResumed { navController.navigate(Routes.PERMISSIONS) } },
                onOpenDiagnostics = { entry.ifResumed { navController.navigate(Routes.DIAGNOSTICS) } },
                onLockNow = mainViewModel::lockNow,
            )
        }
        composable(Routes.CHANGE_MASTER) { entry ->
            val step by mainViewModel.changeMasterStep.collectAsStateWithLifecycle()
            val verifyEntry by mainViewModel.changeMasterEntry.state.collectAsStateWithLifecycle()
            ChangeMasterScreen(
                step = step,
                verifyKind = mainViewModel.masterKind(),
                verifyEntry = verifyEntry,
                verifyController = mainViewModel.changeMasterEntry,
                busy = busy,
                haptics = settings.patternHaptics,
                onNewChosen = mainViewModel::saveNewMasterCredential,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.BACKGROUND) { entry ->
            BackgroundScreen(
                current = settings.background,
                busy = busy,
                onSelect = mainViewModel::setBackground,
                onImagePicked = mainViewModel::setImageBackground,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.ICON) { entry ->
            IconDisguiseScreen(
                current = settings.iconOption,
                onChoose = mainViewModel::setIconOption,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.NIGHT) { entry ->
            NightScheduleScreen(
                settings = settings,
                onEnabledChange = mainViewModel::setNightEnabled,
                onWindowChange = mainViewModel::setNightWindow,
                onOpenApps = { entry.ifResumed { navController.navigate(Routes.NIGHT_APPS) } },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.NIGHT_APPS) { entry ->
            AppPickerScreen(
                title = "Apps de noche",
                selected = settings.nightApps,
                onToggle = { pkg ->
                    val cur = settings.nightApps
                    mainViewModel.setNightApps(if (pkg in cur) cur - pkg else cur + pkg)
                },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.FOCUS) { entry ->
            FocusScreen(
                settings = settings,
                onStart = mainViewModel::startFocus,
                onRequestEnd = mainViewModel::requestEndFocus,
                onDurationChange = mainViewModel::setFocusDuration,
                onOpenApps = { entry.ifResumed { navController.navigate(Routes.FOCUS_APPS) } },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.FOCUS_APPS) { entry ->
            AppPickerScreen(
                title = "Apps de ocio",
                selected = settings.focusApps,
                onToggle = { pkg ->
                    val cur = settings.focusApps
                    mainViewModel.setFocusApps(if (pkg in cur) cur - pkg else cur + pkg)
                },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.PAUSE) { entry ->
            PauseSettingsScreen(
                settings = settings,
                onEnabledChange = mainViewModel::setPauseEnabled,
                onPhraseChange = mainViewModel::setPausePhrase,
                onSecondsChange = mainViewModel::setPauseSeconds,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.CONTENT_FILTER) { entry ->
            ContentFilterScreen(
                onBeforeSystemScreen = mainViewModel::allowSystemSettingsTemporarily,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.STREAK) { entry ->
            StreakScreen(
                settings = settings,
                todayDone = mainViewModel.isTodayDone(settings),
                onChallengeNameChange = mainViewModel::setChallengeName,
                onMarkDone = mainViewModel::markTodayDone,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable(Routes.DIAGNOSTICS) { entry ->
            val diagnosticsViewModel: DiagnosticsViewModel = viewModel()
            DiagnosticsScreen(
                viewModel = diagnosticsViewModel,
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onOpenPermissions = { entry.ifResumed { navController.navigate(Routes.PERMISSIONS) } },
                onCopied = { context.appContainer.errors.info("Informe copiado. Pégalo en el chat.") },
            )
        }
    }
}

