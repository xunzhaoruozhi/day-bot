package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DayOsApplication
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiCabinScreen
import com.example.ui.screens.AiPlanAssessmentScreen
import com.example.ui.screens.AiSettingsScreen
import com.example.ui.screens.AppCenterScreen
import com.example.ui.screens.AssetsScreen
import com.example.ui.screens.BodyScreen
import com.example.ui.screens.DevicePermissionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.LiabilitiesManagementScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlanMaintenanceScreen
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.PrivateDiaryScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ProjectBoardScreen
import com.example.ui.screens.RealtimeVoiceScreen
import com.example.ui.screens.StorageBoxScreen
import com.example.ui.screens.StudyTrackerScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WorkoutTrackScreen
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsPrimaryGradient
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.TextMuted
import com.example.viewmodel.DayOsViewModel

object DayOsRoutes {
    const val HOME = "home"
    const val PLAN = "plan"
    const val AI = "ai"
    const val APPS = "apps"
    const val PROFILE = "profile"
    const val BODY = "body"
    const val SLEEP = "sleep"
    const val TASKS = "tasks"
    const val ASSETS = "assets"
    const val ASSETS_LIABILITIES = "assets_liabilities"
    const val ASSETS_STORAGE = "assets_storage"
    const val PLAN_MAINTENANCE = "plan_maintenance"
    const val AI_ASSESSMENT = "ai_assessment"
    const val AI_SETTINGS = "ai_settings"
    const val AI_CABIN = "ai_cabin"
    const val REALTIME_VOICE = "realtime_voice"
    const val DEVICE_PERMISSIONS = "device_permissions"
    const val WORKOUT_TRACK = "workout_track"
    const val EXT_STUDY = "ext/study"
    const val EXT_DIARY = "ext/diary"
    const val EXT_KB = "ext/kb"
    const val EXT_PROJ = "ext/proj"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isCenterOrb: Boolean = false
)

@Composable
fun DayOsApp() {
    val app = LocalContext.current.applicationContext as DayOsApplication
    val viewModel: DayOsViewModel = viewModel(factory = app.appContainer.dayOsViewModelFactory())
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (!state.onboardingCompleted) {
        OnboardingScreen(state = state, viewModel = viewModel)
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DayOsRoutes.HOME

    val bottomItems = listOf(
        BottomNavItem(DayOsRoutes.HOME, "首页", Icons.Filled.Home, Icons.Outlined.Home),
        BottomNavItem(DayOsRoutes.PLAN, "计划", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
        BottomNavItem(DayOsRoutes.AI, "AI 助手", Icons.Filled.AutoAwesome, Icons.Filled.AutoAwesome, isCenterOrb = true),
        BottomNavItem(DayOsRoutes.APPS, "应用", Icons.Filled.Widgets, Icons.Outlined.Widgets),
        BottomNavItem(DayOsRoutes.PROFILE, "我的", Icons.Filled.Person, Icons.Outlined.Person)
    )

    val topLevelRoutes = bottomItems.map { it.route }.toSet()
    val showBottomBar = currentRoute in topLevelRoutes

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CanvasWhite,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                DayOsBottomBar(
                    items = bottomItems,
                    currentRoute = currentRoute,
                    onSelect = ::navigateTopLevel
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = DayOsRoutes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (!showBottomBar) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    else Modifier
                )
        ) {
            composable(DayOsRoutes.HOME) {
                HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateBody = { navController.navigate(DayOsRoutes.BODY) },
                    onNavigateSleep = { navController.navigate(DayOsRoutes.SLEEP) },
                    onNavigateTasks = { navController.navigate(DayOsRoutes.TASKS) },
                    onNavigateAssets = { navController.navigate(DayOsRoutes.ASSETS) },
                    onNavigatePlan = { navigateTopLevel(DayOsRoutes.PLAN) },
                    onNavigateMaintenance = { navController.navigate(DayOsRoutes.PLAN_MAINTENANCE) },
                    onNavigateAi = { navigateTopLevel(DayOsRoutes.AI) },
                    onNavigateWorkout = { navController.navigate(DayOsRoutes.WORKOUT_TRACK) },
                    onNavigateRoute = { route ->
                        when (route) {
                            DayOsRoutes.EXT_STUDY,
                            DayOsRoutes.EXT_DIARY,
                            DayOsRoutes.EXT_KB,
                            DayOsRoutes.EXT_PROJ -> navController.navigate(route)
                        }
                    },
                    onNavigateAiCabin = { navController.navigate(DayOsRoutes.AI_CABIN) },
                    onNavigateRealtimeVoice = { navController.navigate(DayOsRoutes.REALTIME_VOICE) }
                )
            }
            composable(DayOsRoutes.PLAN) {
                PlanScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateMaintenance = { navController.navigate(DayOsRoutes.PLAN_MAINTENANCE) },
                    onNavigateAi = { navigateTopLevel(DayOsRoutes.AI) }
                )
            }
            composable(DayOsRoutes.AI) {
                AiAssistantScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenMaintenance = { navController.navigate(DayOsRoutes.PLAN_MAINTENANCE) },
                    onOpenSettings = { navController.navigate(DayOsRoutes.AI_SETTINGS) },
                    onOpenAiCabin = { navController.navigate(DayOsRoutes.AI_CABIN) },
                    onOpenRealtimeVoice = { navController.navigate(DayOsRoutes.REALTIME_VOICE) },
                    onOpenDevicePermissions = { navController.navigate(DayOsRoutes.DEVICE_PERMISSIONS) }
                )
            }
            composable(DayOsRoutes.APPS) {
                AppCenterScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateRoute = { route ->
                        when (route) {
                            DayOsRoutes.AI_CABIN,
                            DayOsRoutes.REALTIME_VOICE,
                            DayOsRoutes.DEVICE_PERMISSIONS,
                            DayOsRoutes.BODY,
                            DayOsRoutes.SLEEP,
                            DayOsRoutes.TASKS,
                            DayOsRoutes.ASSETS,
                            DayOsRoutes.ASSETS_LIABILITIES,
                            DayOsRoutes.ASSETS_STORAGE,
                            DayOsRoutes.PLAN_MAINTENANCE,
                            DayOsRoutes.WORKOUT_TRACK,
                            DayOsRoutes.EXT_STUDY,
                            DayOsRoutes.EXT_DIARY,
                            DayOsRoutes.EXT_KB,
                            DayOsRoutes.EXT_PROJ -> navController.navigate(route)
                        }
                    }
                )
            }
            composable(DayOsRoutes.PROFILE) {
                ProfileSettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenAiSettings = { navController.navigate(DayOsRoutes.AI_SETTINGS) },
                    onOpenWorkoutTrack = { navController.navigate(DayOsRoutes.WORKOUT_TRACK) },
                    onOpenDevicePermissions = { navController.navigate(DayOsRoutes.DEVICE_PERMISSIONS) }
                )
            }
            composable(DayOsRoutes.AI_SETTINGS) {
                AiSettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.AI_CABIN) {
                AiCabinScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenRealtimeVoice = { navController.navigate(DayOsRoutes.REALTIME_VOICE) },
                    onOpenDevicePermissions = { navController.navigate(DayOsRoutes.DEVICE_PERMISSIONS) },
                    onOpenAiSettings = { navController.navigate(DayOsRoutes.AI_SETTINGS) },
                    onOpenPlanMaintenance = { navController.navigate(DayOsRoutes.PLAN_MAINTENANCE) }
                )
            }
            composable(DayOsRoutes.REALTIME_VOICE) {
                RealtimeVoiceScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate(DayOsRoutes.AI_SETTINGS) }
                )
            }
            composable(DayOsRoutes.DEVICE_PERMISSIONS) {
                DevicePermissionsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.WORKOUT_TRACK) {
                WorkoutTrackScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.BODY) {
                BodyScreen(
                    state = state,
                    viewModel = viewModel,
                    initialTab = 0,
                    onBack = { navController.popBackStack() },
                    onOpenWorkoutTrack = { navController.navigate(DayOsRoutes.WORKOUT_TRACK) }
                )
            }
            composable(DayOsRoutes.SLEEP) {
                BodyScreen(
                    state = state,
                    viewModel = viewModel,
                    initialTab = 3,
                    onBack = { navController.popBackStack() },
                    onOpenWorkoutTrack = { navController.navigate(DayOsRoutes.WORKOUT_TRACK) }
                )
            }
            composable(DayOsRoutes.TASKS) {
                TasksScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.ASSETS) {
                AssetsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenLiabilities = { navController.navigate(DayOsRoutes.ASSETS_LIABILITIES) },
                    onOpenStorageBox = { navController.navigate(DayOsRoutes.ASSETS_STORAGE) }
                )
            }
            composable(DayOsRoutes.ASSETS_LIABILITIES) {
                LiabilitiesManagementScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.ASSETS_STORAGE) {
                StorageBoxScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.PLAN_MAINTENANCE) {
                PlanMaintenanceScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenAssessment = { navController.navigate(DayOsRoutes.AI_ASSESSMENT) }
                )
            }
            composable(DayOsRoutes.AI_ASSESSMENT) {
                AiPlanAssessmentScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onApplied = {
                        navController.popBackStack(DayOsRoutes.PLAN_MAINTENANCE, inclusive = false)
                    }
                )
            }
            composable(DayOsRoutes.EXT_STUDY) {
                StudyTrackerScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.EXT_DIARY) {
                PrivateDiaryScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.EXT_KB) {
                KnowledgeBaseScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(DayOsRoutes.EXT_PROJ) {
                ProjectBoardScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun DayOsBottomBar(
    items: List<BottomNavItem>,
    currentRoute: String,
    onSelect: (String) -> Unit
) {
    Surface(
        color = CardWhite,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(CardBorder)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    if (item.isCenterOrb) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelect(item.route) }
                                .padding(vertical = 2.dp)
                                .testTag("nav_${item.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .shadow(elevation = if (selected) 8.dp else 4.dp, shape = CircleShape)
                                    .clip(CircleShape)
                                    .background(DayOsPrimaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.selectedIcon,
                                    contentDescription = item.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MintDeep else TextMuted
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(item.route) }
                                .padding(vertical = 8.dp)
                                .testTag("nav_${item.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = if (selected) MintPrimary else TextMuted,
                                modifier = Modifier.size(23.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MintDeep else TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
