package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ThemeMode
import com.example.ui.CareerPilotViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FreeHubScreen
import com.example.ui.screens.InterviewPrepScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.ResumeTailorScreen
import com.example.ui.theme.CareerPilotTheme

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val JOBS = "jobs"
    const val RESUME = "resume"
    const val INTERVIEW = "interview"
    const val HUB = "hub"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(AppRoutes.DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavDestinationItem(AppRoutes.JOBS, "Jobs", Icons.Rounded.Work, Icons.Outlined.WorkOutline, "nav_jobs"),
    NavDestinationItem(AppRoutes.RESUME, "Resume", Icons.Rounded.Description, Icons.Outlined.Description, "nav_resume"),
    NavDestinationItem(AppRoutes.INTERVIEW, "Interview", Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver, "nav_interview"),
    NavDestinationItem(AppRoutes.HUB, "Hub", Icons.Rounded.DownloadForOffline, Icons.Outlined.DownloadForOffline, "nav_hub")
)

class MainActivity : ComponentActivity() {

    private var launchRouteExtra by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        launchRouteExtra = intent?.getStringExtra("route")

        setContent {
            val viewModel: CareerPilotViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val useDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            CareerPilotTheme(darkTheme = useDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CareerPilotAppShell(
                        viewModel = viewModel,
                        launchRouteExtra = launchRouteExtra,
                        onConsumedRouteExtra = { launchRouteExtra = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchRouteExtra = intent.getStringExtra("route")
    }
}

@Composable
private fun CareerPilotAppShell(
    viewModel: CareerPilotViewModel,
    launchRouteExtra: String?,
    onConsumedRouteExtra: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val applications by viewModel.applications.collectAsStateWithLifecycle()
    val profile by viewModel.resumeProfile.collectAsStateWithLifecycle()
    val sessions by viewModel.interviewSessions.collectAsStateWithLifecycle()
    val cachedListings by viewModel.cachedListings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()
    val streamRuntime by viewModel.streamRuntime.collectAsStateWithLifecycle()
    val searchLoading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val searchSourceStatus by viewModel.searchSourceStatus.collectAsStateWithLifecycle()
    val strategyState by viewModel.strategyState.collectAsStateWithLifecycle()
    val tailorState by viewModel.tailorState.collectAsStateWithLifecycle()
    val interviewGenState by viewModel.interviewGenState.collectAsStateWithLifecycle()
    val evalState by viewModel.evalState.collectAsStateWithLifecycle()
    val prefillTailorAppId by viewModel.prefillTailorAppId.collectAsStateWithLifecycle()
    val prefillInterviewAppId by viewModel.prefillInterviewAppId.collectAsStateWithLifecycle()

    var jobsInitialTab by remember { mutableStateOf(0) }
    var jobsOpenAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(launchRouteExtra) {
        when (launchRouteExtra) {
            "jobs_add" -> {
                jobsInitialTab = 0
                jobsOpenAddDialog = true
                navigateTopLevel(AppRoutes.JOBS)
                onConsumedRouteExtra()
            }
            "jobs_search" -> {
                jobsInitialTab = 1
                jobsOpenAddDialog = false
                navigateTopLevel(AppRoutes.JOBS)
                onConsumedRouteExtra()
            }
            "resume" -> {
                navigateTopLevel(AppRoutes.RESUME)
                onConsumedRouteExtra()
            }
            "interview" -> {
                navigateTopLevel(AppRoutes.INTERVIEW)
                onConsumedRouteExtra()
            }
            "hub" -> {
                navigateTopLevel(AppRoutes.HUB)
                onConsumedRouteExtra()
            }
            "dashboard" -> {
                navigateTopLevel(AppRoutes.DASHBOARD)
                onConsumedRouteExtra()
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.DASHBOARD

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (item.route == AppRoutes.JOBS) jobsOpenAddDialog = false
                                    navigateTopLevel(item.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (useRail) {
                    NavigationRail {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (item.route == AppRoutes.JOBS) jobsOpenAddDialog = false
                                    navigateTopLevel(item.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(AppRoutes.DASHBOARD) {
                            DashboardScreen(
                                applications = applications,
                                profile = profile,
                                cachedListings = cachedListings,
                                settings = settings,
                                isOnline = isOnline,
                                streamRuntime = streamRuntime,
                                onNavigateToJobs = {
                                    jobsInitialTab = 0
                                    jobsOpenAddDialog = false
                                    navigateTopLevel(AppRoutes.JOBS)
                                },
                                onNavigateToSearch = {
                                    jobsInitialTab = 1
                                    jobsOpenAddDialog = false
                                    navigateTopLevel(AppRoutes.JOBS)
                                },
                                onNavigateToResume = { navigateTopLevel(AppRoutes.RESUME) },
                                onNavigateToInterview = { navigateTopLevel(AppRoutes.INTERVIEW) },
                                onNavigateToHub = { navigateTopLevel(AppRoutes.HUB) },
                                onToggleTheme = { viewModel.setThemeMode(it) },
                                onToggleStream = { enabled -> viewModel.toggleLiveStream(enabled) },
                                onPulseStream = { viewModel.pulseStreamNow() },
                                onPinWidget = { viewModel.pinWidgetToHomeScreen() },
                                onSaveStreamMatch = { viewModel.saveListingToTracker(it) }
                            )
                        }

                        composable(AppRoutes.JOBS) {
                            JobsScreen(
                                initialTab = jobsInitialTab,
                                openAddDialogInitially = jobsOpenAddDialog,
                                applications = applications,
                                cachedListings = cachedListings,
                                settings = settings,
                                isOnline = isOnline,
                                searchLoading = searchLoading,
                                searchSourceStatus = searchSourceStatus,
                                strategyState = strategyState,
                                streamRuntime = streamRuntime,
                                onSaveApplication = { viewModel.saveApplication(it) },
                                onUpdateStatus = { app, st -> viewModel.updateApplicationStatus(app, st) },
                                onDeleteApplication = { viewModel.deleteApplication(it) },
                                onSearchFreeJobs = { viewModel.searchFreeJobs(it) },
                                onGenerateStrategy = { viewModel.generateSearchStrategy(it) },
                                onSaveListingToTracker = { viewModel.saveListingToTracker(it) },
                                onToggleStream = { enabled, q, interval ->
                                    viewModel.toggleLiveStream(enabled, q, interval)
                                },
                                onUpdateStreamConfig = { q, interval ->
                                    viewModel.updateStreamConfig(q, interval)
                                },
                                onPulseStream = { viewModel.pulseStreamNow() },
                                onTailorForApp = { appId ->
                                    viewModel.prepareTailorForApp(appId)
                                    navigateTopLevel(AppRoutes.RESUME)
                                },
                                onInterviewForApp = { appId ->
                                    viewModel.prepareInterviewForApp(appId)
                                    navigateTopLevel(AppRoutes.INTERVIEW)
                                }
                            )
                        }

                        composable(AppRoutes.RESUME) {
                            ResumeTailorScreen(
                                profile = profile,
                                applications = applications,
                                prefillAppId = prefillTailorAppId,
                                tailorState = tailorState,
                                onSaveProfile = { viewModel.saveResumeProfile(it) },
                                onTailor = { role, company, jd, appId ->
                                    viewModel.tailorResumeForRole(role, company, jd, appId)
                                },
                                onDownloadMarkdown = { viewModel.downloadResumeMarkdown(it) },
                                onDownloadHtml = { viewModel.downloadResumeHtml(it) },
                                onNotify = { viewModel.emitMessage(it) }
                            )
                        }

                        composable(AppRoutes.INTERVIEW) {
                            InterviewPrepScreen(
                                applications = applications,
                                sessions = sessions,
                                prefillAppId = prefillInterviewAppId,
                                genState = interviewGenState,
                                evalState = evalState,
                                onGenerateQuestions = { role, comp, cat, jd ->
                                    viewModel.generateInterviewDeck(role, comp, cat, jd)
                                },
                                onEvaluateAnswer = { session, ans ->
                                    viewModel.evaluatePracticeAnswer(session, ans)
                                },
                                onDeleteSession = { viewModel.deleteInterviewSession(it) },
                                onDownloadStudyGuide = { viewModel.downloadInterviewGuide() }
                            )
                        }

                        composable(AppRoutes.HUB) {
                            FreeHubScreen(
                                settings = settings,
                                applicationCount = applications.size,
                                interviewCount = sessions.size,
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetOfflineOnly = { viewModel.setOfflineOnlyMode(it) },
                                onDownloadResumeHtml = { viewModel.downloadResumeHtml(null) },
                                onDownloadResumeMd = { viewModel.downloadResumeMarkdown(null) },
                                onDownloadApplicationsCsv = { viewModel.downloadApplicationsCsv() },
                                onDownloadInterviewGuide = { viewModel.downloadInterviewGuide() },
                                onBuildBackupJson = { viewModel.buildBackupJson() },
                                onRestoreBackupJson = { viewModel.restoreBackupFromJson(it) },
                                onPinWidget = { viewModel.pinWidgetToHomeScreen() },
                                onPinShortcut = { id, shortLbl, longLbl, routeExtra ->
                                    viewModel.pinShortcutToHomeScreen(id, shortLbl, longLbl, routeExtra)
                                },
                                onNotify = { viewModel.emitMessage(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
