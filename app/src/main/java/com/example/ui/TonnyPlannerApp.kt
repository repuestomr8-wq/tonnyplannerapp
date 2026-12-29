package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.ColorfulBarsChartIcon
import com.example.ui.components.ColorfulCalendarIcon
import com.example.ui.components.CreateItemBottomSheet
import com.example.ui.components.InboxTrayIcon
import com.example.ui.components.MoreDotsCircleIcon
import com.example.ui.components.TonnyMiniAvatar
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.FocusModeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.TonnySpaceScreen
import com.example.ui.screens.UserScreen
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyNavBarActivePill
import com.example.ui.theme.TonnyNavBarBg
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.viewmodel.TonnyPlannerViewModel

object TonnyRoutes {
    const val TODAY = "today"
    const val CALENDAR = "calendar"
    const val TONNY = "tonny"
    const val PROGRESS = "progress"
    const val USER = "user"
}

private data class BottomTab(
    val route: String,
    val label: String
)

private val bottomTabs = listOf(
    BottomTab(route = TonnyRoutes.TODAY, label = "Bandeja"),
    BottomTab(route = TonnyRoutes.CALENDAR, label = "Calendario"),
    BottomTab(route = TonnyRoutes.TONNY, label = "Tonny"),
    BottomTab(route = TonnyRoutes.PROGRESS, label = "Progreso"),
    BottomTab(route = TonnyRoutes.USER, label = "Más")
)

@Composable
private fun BottomTabIcon(route: String, iconSize: Dp = 28.dp) {
    when (route) {
        TonnyRoutes.TODAY -> InboxTrayIcon(size = iconSize)
        TonnyRoutes.CALENDAR -> ColorfulCalendarIcon(size = iconSize)
        TonnyRoutes.TONNY -> TonnyMiniAvatar(size = iconSize + 2.dp, withBackgroundCircle = false)
        TonnyRoutes.PROGRESS -> ColorfulBarsChartIcon(size = iconSize)
        else -> MoreDotsCircleIcon(size = iconSize)
    }
}

@Composable
fun TonnyPlannerApp(
    viewModel: TonnyPlannerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TonnyRoutes.TODAY
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshForCurrentDay()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.feedbackBanner) {
        val msg = uiState.feedbackBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearFeedbackBanner()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp
        val isFocusOverlayVisible = uiState.focusSession != null && uiState.isFocusOverlayOpen
        val hideChrome = isFocusOverlayVisible || uiState.isOnboardingVisible

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = TonnyBg,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = TonnySurfaceElevated,
                        contentColor = TonnyTextPrimary,
                        actionColor = TonnyEmeraldBright
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail && !hideChrome) {
                    TonnyUnifiedBottomBar(
                        currentRoute = currentRoute,
                        onSelectRoute = navigateToTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && !hideChrome) {
                    TonnyUnifiedNavigationRail(
                        currentRoute = currentRoute,
                        onSelectRoute = navigateToTab
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = TonnyRoutes.TODAY,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(TonnyRoutes.TODAY) {
                            TodayScreen(
                                uiState = uiState,
                                onSelectDate = viewModel::selectDate,
                                onNavigateToCalendar = { navigateToTab(TonnyRoutes.CALENDAR) },
                                onNavigateToTonny = { navigateToTab(TonnyRoutes.TONNY) },
                                onToggleItem = viewModel::toggleItemCompletion,
                                onEditItem = viewModel::openEditSheet,
                                onFocusItem = viewModel::openFocusMode,
                                onCompleteFocusBlock = viewModel::completeActiveFocusTask,
                                onCancelFocusBlock = viewModel::closeFocusMode,
                                onDeleteItem = viewModel::deleteItem,
                                onOpenCreateSheet = { viewModel.openCreateSheet(uiState.selectedDate, null) }
                            )
                        }
                        composable(TonnyRoutes.CALENDAR) {
                            CalendarScreen(
                                uiState = uiState,
                                onSelectDate = viewModel::selectDate,
                                onShiftWeek = viewModel::shiftCalendarWeek,
                                onJumpToToday = viewModel::jumpToToday,
                                onToggleItem = viewModel::toggleItemCompletion,
                                onEditItem = viewModel::openEditSheet,
                                onFocusItem = viewModel::openFocusMode,
                                onDeleteItem = viewModel::deleteItem,
                                onDuplicateItem = viewModel::duplicateItem,
                                onAddItemAtTime = { startTime -> viewModel.openCreateSheet(uiState.selectedDate, startTime) },
                                onToggleGoogleSync = viewModel::onToggleGoogleCalendarSync,
                                onConfirmGoogleAuth = viewModel::confirmGoogleCalendarAuth,
                                onCancelGoogleAuth = viewModel::cancelGoogleCalendarAuth,
                                onManualSync = viewModel::triggerManualCalendarSync,
                                onToggleCalendarNotifications = { enabled ->
                                    viewModel.updateUserPreferences(calendarNotificationsEnabled = enabled)
                                },
                                onRetryLoad = viewModel::retryLoadCalendar,
                                onDismissFeedback = viewModel::clearFeedbackBanner
                            )
                        }
                        composable(TonnyRoutes.TONNY) {
                            TonnySpaceScreen(
                                uiState = uiState,
                                onBackClick = { navigateToTab(TonnyRoutes.TODAY) },
                                onComposerTextChanged = viewModel::updateComposerText,
                                onListeningChanged = viewModel::setAssistantListening,
                                onVoiceError = viewModel::setAssistantVoiceError,
                                onFallbackToText = viewModel::fallbackVoiceToTextSilently,
                                onTtsSupportedChanged = viewModel::setTtsSupported,
                                onToggleTtsMuted = viewModel::toggleTtsMuted,
                                onSendMessage = viewModel::sendAssistantMessage,
                                onTtsSpeakingStarted = viewModel::onTtsSpeakingStarted,
                                onTtsSpeakingFinished = viewModel::onTtsSpeakingFinished,
                                onAudioLevelChanged = viewModel::updateAudioLevel,
                                onUpdateMessageDraft = viewModel::updateMessageDraft,
                                onConfirmMessageDraft = viewModel::confirmMessageDraft
                            )
                        }
                        composable(TonnyRoutes.PROGRESS) {
                            ProgressScreen(uiState = uiState)
                        }
                        composable(TonnyRoutes.USER) {
                            UserScreen(
                                uiState = uiState,
                                onSignInOrCreateAccount = viewModel::signInOrCreateAccount,
                                onContinueWithGoogle = viewModel::startGoogleSignIn,
                                onSignOut = viewModel::signOut,
                                onUpdatePreferences = viewModel::updateUserPreferences,
                                onReopenOnboarding = viewModel::reopenOnboarding
                            )
                        }
                    }
                }
            }
        }

        // Initial Onboarding Flow (4 questions + editable first-item + optional auth step)
        if (uiState.isOnboardingVisible) {
            OnboardingScreen(
                initialAnswers = uiState.onboarding,
                isAlreadyAuthenticated = uiState.userProfile.isAuthenticated,
                isAuthLoading = uiState.isAuthLoading,
                authErrorMessage = uiState.authErrorMessage,
                onClearAuthError = viewModel::clearAuthError,
                onComplete = viewModel::completeOnboarding,
                onCompleteWithEmailAuth = viewModel::completeOnboardingWithEmailAuth,
                onContinueWithGoogle = viewModel::completeOnboardingAndStartGoogleSignIn,
                onSkip = viewModel::skipOnboarding
            )
        }

        // Focus Mode Full-Screen Overlay (back minimizes to live inline "Bloque en curso" card)
        val activeFocus = uiState.focusSession
        if (activeFocus != null && uiState.isFocusOverlayOpen) {
            FocusModeScreen(
                session = activeFocus,
                onboardingMinutes = uiState.onboarding.dailyMinutes,
                morningBonusEnabled = uiState.userProfile.preferences.morningBonusTipsEnabled,
                onSelectPreset = viewModel::selectFocusPreset,
                onToggleTimer = viewModel::toggleFocusTimer,
                onResetTimer = viewModel::resetFocusTimer,
                onCompleteTask = viewModel::completeActiveFocusTask,
                onCloseFocus = viewModel::minimizeFocusOverlay
            )
        }

        // Manual Create / Edit Bottom Sheet with Start & End Time Range
        if (uiState.showCreateSheet) {
            CreateItemBottomSheet(
                editingItem = uiState.editingItem,
                initialDate = uiState.createSheetDate,
                initialStartTime = uiState.createSheetStartTime,
                initialEndTime = uiState.createSheetEndTime,
                use24HourFormat = uiState.userProfile.preferences.use24HourFormat,
                onDismiss = viewModel::dismissCreateSheet,
                onConfirm = { title, type, date, start, end, iconKey ->
                    viewModel.saveManualItem(title, type, date, start, end, iconKey)
                }
            )
        }
    }
}

@Composable
private fun TonnyUnifiedBottomBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = TonnyNavBarBg,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = TonnyBorder.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomTabs.forEach { tab ->
                    val isSelected = currentRoute == tab.route
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .semantics {
                                contentDescription = tab.label
                                role = Role.Tab
                                semanticsSelected = isSelected
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) { onSelectRoute(tab.route) }
                            .testTag("nav_tab_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .width(60.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSelected) TonnyNavBarActivePill else Color.Transparent)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = TonnyCyan.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            BottomTabIcon(route = tab.route, iconSize = 28.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TonnyUnifiedNavigationRail(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxHeight()) {
        Surface(
            modifier = Modifier.fillMaxHeight(),
            color = TonnyNavBarBg
        ) {
            Column(
                modifier = Modifier
                    .width(84.dp)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 16.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                bottomTabs.forEach { tab ->
                    val isSelected = currentRoute == tab.route
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .semantics {
                                contentDescription = tab.label
                                role = Role.Tab
                                semanticsSelected = isSelected
                            }
                            .clickable { onSelectRoute(tab.route) }
                            .testTag("nav_rail_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .width(58.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSelected) TonnyNavBarActivePill else Color.Transparent)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = TonnyCyan.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            BottomTabIcon(route = tab.route, iconSize = 28.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        VerticalDivider(thickness = 1.dp, color = TonnyBorder.copy(alpha = 0.7f))
    }
}

