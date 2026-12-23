package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.AppDestination
import com.example.data.AppLanguage
import com.example.data.ClipMindAiRepository
import com.example.data.ClipMindRepository
import com.example.data.PreferencesRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.firebase.configureAppCheck
import com.example.media.LocalVideoInfo
import com.example.media.RealVideoClipper
import com.example.ui.components.ClipMindTopBar
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClipPreviewDialog
import com.example.ui.screens.ClipPreviewPayload
import com.example.ui.screens.DemoScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.PricingScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.ClipMindTheme
import com.example.viewmodel.AppStateViewModel
import com.example.viewmodel.UserSessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            ClipMindRootApp()
        }
    }
}

private data class NavEntry(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
private fun ClipMindRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val aiRepo = remember { ClipMindAiRepository() }
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val firestoreRepo = remember(context) { ClipMindRepository(context.applicationContext) }

    val appVm: AppStateViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AppStateViewModel(prefsRepo, aiRepo) }
        }
    )

    val language by appVm.language.collectAsStateWithLifecycle()
    val darkMode by appVm.darkMode.collectAsStateWithLifecycle()
    val demoState by appVm.demoState.collectAsStateWithLifecycle()
    val demoLocalVideo by appVm.demoLocalVideo.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var destination by remember { mutableStateOf(AppDestination.LANDING) }
    var previewPayload by remember { mutableStateOf<ClipPreviewPayload?>(null) }
    var previewOnSourceAttached by remember { mutableStateOf<(Uri) -> Unit>({}) }
    var workspaceLocalVideo by remember { mutableStateOf<LocalVideoInfo?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {}
        )
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openDownloadUrl: (String) -> Unit = { url ->
        if (url.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                showMessage(strings.mp4PendingBackendNote)
            }
        } else {
            showMessage(strings.mp4PendingBackendNote)
        }
    }

    ClipMindTheme(darkTheme = darkMode, isArabic = language.isRtl) {
        val signedInUser = currentUser
        if (signedInUser == null) {
            ClipMindShell(
                strings = strings,
                language = language,
                darkMode = darkMode,
                isSignedIn = false,
                destination = destination,
                snackbarHostState = snackbarHostState,
                onSelectDestination = { destination = it },
                onLanguageSelected = { appVm.setLanguage(it) },
                onToggleDarkMode = { appVm.toggleDarkMode() },
                onLogoClick = { destination = AppDestination.LANDING },
                onAuthClick = { destination = AppDestination.AUTH }
            ) {
                if (destination != AppDestination.LANDING) {
                    BackHandler { destination = AppDestination.LANDING }
                }
                when (destination) {
                    AppDestination.LANDING -> LandingScreen(
                        strings = strings,
                        onStartNow = { destination = AppDestination.AUTH },
                        onTryDemo = { destination = AppDestination.DEMO },
                        onOpenPricing = { destination = AppDestination.PRICING }
                    )

                    AppDestination.DEMO -> DemoScreen(
                        strings = strings,
                        demoState = demoState,
                        selectedLocalVideo = demoLocalVideo,
                        onLocalVideoSelected = { appVm.setDemoLocalVideo(it) },
                        onRunDemo = { url, hint -> appVm.runDemoAnalysis(url, hint, language) },
                        onSignInToSave = { destination = AppDestination.AUTH },
                        onOpenPricing = { destination = AppDestination.PRICING },
                        onShowMessage = showMessage
                    )

                    AppDestination.PRICING -> PricingScreen(
                        strings = strings,
                        isSignedIn = false,
                        profile = null,
                        paymentsState = UiState.Idle,
                        paymentActionState = UiState.Idle,
                        onStartChargilyCheckout = { _, _ -> },
                        onSubmitBaridiMobProof = { _, _, _ -> },
                        onClearPaymentAction = {},
                        onOpenCheckoutUrl = openDownloadUrl,
                        onShowMessage = showMessage,
                        onRequireSignIn = { destination = AppDestination.AUTH }
                    )

                    else -> AuthScreen(
                        strings = strings,
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                            destination = AppDestination.WORKSPACE
                        },
                        onTryDemo = { destination = AppDestination.DEMO }
                    )
                }
            }
        } else {
            val uid = signedInUser.uid
            key(uid) {
                val sessionVm: UserSessionViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer { UserSessionViewModel(uid, firestoreRepo, aiRepo) }
                    }
                )

                val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
                val projectsState by sessionVm.projectsState.collectAsStateWithLifecycle()
                val hasMoreProjects by sessionVm.hasMoreProjects.collectAsStateWithLifecycle()
                val isLoadingMoreProjects by sessionVm.isLoadingMoreProjects.collectAsStateWithLifecycle()
                val paymentsState by sessionVm.paymentsState.collectAsStateWithLifecycle()
                val selectedProjectId by sessionVm.selectedProjectId.collectAsStateWithLifecycle()
                val selectedClipsState by sessionVm.selectedClipsState.collectAsStateWithLifecycle()
                val workspaceActionState by sessionVm.workspaceActionState.collectAsStateWithLifecycle()
                val settingsActionState by sessionVm.settingsActionState.collectAsStateWithLifecycle()
                val paymentActionState by sessionVm.paymentActionState.collectAsStateWithLifecycle()
                val projectSourceUris by sessionVm.projectSourceUris.collectAsStateWithLifecycle()

                val profile: UserProfile? = (profileState as? UiState.Success)?.data

                LaunchedEffect(uid) {
                    sessionVm.bootstrapProfile(language, darkMode)
                }

                LaunchedEffect(workspaceActionState) {
                    if (workspaceActionState is UiState.Success) {
                        showMessage(strings.projectSavedSuccess)
                        sessionVm.clearWorkspaceAction()
                        destination = AppDestination.PROJECTS
                    }
                }

                var lastSubmittedWasBaridiMob by remember { mutableStateOf(false) }

                LaunchedEffect(paymentActionState) {
                    if (paymentActionState is UiState.Success) {
                        showMessage(
                            if (lastSubmittedWasBaridiMob) strings.baridiMobSubmittedMsg
                            else strings.checkoutCreatedMsg
                        )
                    }
                }

                val activeDest = if (destination == AppDestination.AUTH) {
                    AppDestination.WORKSPACE
                } else {
                    destination
                }

                ClipMindShell(
                    strings = strings,
                    language = language,
                    darkMode = darkMode,
                    isSignedIn = true,
                    destination = activeDest,
                    snackbarHostState = snackbarHostState,
                    onSelectDestination = { destination = it },
                    onLanguageSelected = { newLang ->
                        appVm.setLanguage(newLang)
                        profile?.let {
                            sessionVm.saveSettings(it.displayName, newLang, darkMode) {}
                        }
                    },
                    onToggleDarkMode = {
                        val next = !darkMode
                        appVm.setDarkMode(next)
                        profile?.let {
                            sessionVm.saveSettings(it.displayName, language, next) {}
                        }
                    },
                    onLogoClick = { destination = AppDestination.LANDING },
                    onAuthClick = { destination = AppDestination.SETTINGS }
                ) {
                    if (activeDest != AppDestination.WORKSPACE && selectedProjectId == null) {
                        BackHandler { destination = AppDestination.WORKSPACE }
                    }
                    when (activeDest) {
                        AppDestination.LANDING -> LandingScreen(
                            strings = strings,
                            onStartNow = { destination = AppDestination.WORKSPACE },
                            onTryDemo = { destination = AppDestination.DEMO },
                            onOpenPricing = { destination = AppDestination.PRICING }
                        )

                        AppDestination.DEMO -> DemoScreen(
                            strings = strings,
                            demoState = demoState,
                            selectedLocalVideo = demoLocalVideo,
                            onLocalVideoSelected = { appVm.setDemoLocalVideo(it) },
                            onRunDemo = { url, hint -> appVm.runDemoAnalysis(url, hint, language) },
                            onSignInToSave = { destination = AppDestination.WORKSPACE },
                            onOpenPricing = { destination = AppDestination.PRICING },
                            onShowMessage = showMessage
                        )

                        AppDestination.WORKSPACE -> WorkspaceScreen(
                            strings = strings,
                            profile = profile,
                            actionState = workspaceActionState,
                            selectedLocalVideo = workspaceLocalVideo,
                            onLocalVideoSelected = { workspaceLocalVideo = it },
                            onCreateProject = { url, hint, count, dur, localVideo ->
                                sessionVm.createProjectFromWorkspace(
                                    sourceUrl = url,
                                    topicHint = hint,
                                    clipCount = count,
                                    targetDurationSec = dur,
                                    language = language,
                                    localVideoInfo = localVideo
                                )
                            },
                            onOpenPricing = { destination = AppDestination.PRICING }
                        )

                        AppDestination.PROJECTS -> {
                            val currentSourceUri = selectedProjectId?.let { projectSourceUris[it] }
                            ProjectsScreen(
                                strings = strings,
                                projectsState = projectsState,
                                selectedProjectId = selectedProjectId,
                                clipsState = selectedClipsState,
                                attachedSourceUri = currentSourceUri,
                                onAttachSourceVideo = { projectId, uri ->
                                    sessionVm.attachSourceVideoToProject(projectId, uri)
                                },
                                onSelectProject = { sessionVm.selectProject(it) },
                                onDeleteProject = { sessionVm.deleteProject(it) },
                                onOpenWorkspace = { destination = AppDestination.WORKSPACE },
                                onPreviewClip = { clip ->
                                    val pid = selectedProjectId
                                    previewOnSourceAttached = { uri ->
                                        if (pid != null) {
                                            sessionVm.attachSourceVideoToProject(pid, uri)
                                        }
                                    }
                                    previewPayload = ClipPreviewPayload(
                                        title = clip.title,
                                        hookText = clip.hookText,
                                        transcriptExcerpt = clip.transcriptExcerpt,
                                        startTimeSec = clip.startTimeSec,
                                        endTimeSec = clip.endTimeSec,
                                        durationSec = clip.durationSec,
                                        viralScore = clip.viralScore,
                                        hashtags = clip.hashtags,
                                        videoDownloadUrl = clip.videoDownloadUrl,
                                        sourceVideoUri = currentSourceUri
                                    )
                                },
                                onDownloadClip = { clip ->
                                    if (clip.videoDownloadUrl.startsWith("http://") ||
                                        clip.videoDownloadUrl.startsWith("https://")
                                    ) {
                                        openDownloadUrl(clip.videoDownloadUrl)
                                    } else {
                                        val pid = selectedProjectId
                                        previewOnSourceAttached = { uri ->
                                            if (pid != null) {
                                                sessionVm.attachSourceVideoToProject(pid, uri)
                                            }
                                        }
                                        previewPayload = ClipPreviewPayload(
                                            title = clip.title,
                                            hookText = clip.hookText,
                                            transcriptExcerpt = clip.transcriptExcerpt,
                                            startTimeSec = clip.startTimeSec,
                                            endTimeSec = clip.endTimeSec,
                                            durationSec = clip.durationSec,
                                            viralScore = clip.viralScore,
                                            hashtags = clip.hashtags,
                                            videoDownloadUrl = clip.videoDownloadUrl,
                                            sourceVideoUri = currentSourceUri,
                                            autoStartExport = currentSourceUri != null
                                        )
                                    }
                                },
                                onShowMessage = showMessage,
                                hasMoreProjects = hasMoreProjects,
                                isLoadingMoreProjects = isLoadingMoreProjects,
                                onLoadMoreProjects = { sessionVm.loadMoreProjects() }
                            )
                        }

                        AppDestination.PRICING -> PricingScreen(
                            strings = strings,
                            isSignedIn = true,
                            profile = profile,
                            paymentsState = paymentsState,
                            paymentActionState = paymentActionState,
                            onStartChargilyCheckout = { method, refCode ->
                                lastSubmittedWasBaridiMob = false
                                sessionVm.initiateChargilyCheckout(method, refCode)
                            },
                            onSubmitBaridiMobProof = { refCode, txRef, note ->
                                lastSubmittedWasBaridiMob = true
                                sessionVm.submitBaridiMobProof(refCode, txRef, note)
                            },
                            onClearPaymentAction = { sessionVm.clearPaymentAction() },
                            onOpenCheckoutUrl = openDownloadUrl,
                            onShowMessage = showMessage,
                            onRequireSignIn = {}
                        )

                        AppDestination.SETTINGS, AppDestination.AUTH -> SettingsScreen(
                            strings = strings,
                            profile = profile,
                            currentLanguage = language,
                            darkMode = darkMode,
                            saveState = settingsActionState,
                            onLanguageSelected = { newLang ->
                                appVm.setLanguage(newLang)
                                profile?.let {
                                    sessionVm.saveSettings(it.displayName, newLang, darkMode) {}
                                }
                            },
                            onDarkModeChanged = { enabled ->
                                appVm.setDarkMode(enabled)
                                profile?.let {
                                    sessionVm.saveSettings(it.displayName, language, enabled) {}
                                }
                            },
                            onSaveProfile = { newName ->
                                sessionVm.saveSettings(newName, language, darkMode) {
                                    showMessage(strings.savedSuccessMsg)
                                    sessionVm.clearSettingsAction()
                                }
                            },
                            onUpgradeClick = { destination = AppDestination.PRICING },
                            onSignOut = {
                                signOutUser(credentialManager, scope) {
                                    destination = AppDestination.LANDING
                                }
                            }
                        )
                    }
                }
            }
        }

        previewPayload?.let { payload ->
            ClipPreviewDialog(
                payload = payload,
                strings = strings,
                isRtl = language.isRtl,
                onDismiss = { previewPayload = null },
                onDownloadExternalUrl = { url -> openDownloadUrl(url) },
                onShowMessage = showMessage,
                onSourceVideoAttached = { uri ->
                    previewOnSourceAttached(uri)
                    previewPayload = previewPayload?.copy(sourceVideoUri = uri)
                }
            )
        }
    }
}

@Composable
private fun ClipMindShell(
    strings: AppStrings,
    language: AppLanguage,
    darkMode: Boolean,
    isSignedIn: Boolean,
    destination: AppDestination,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (AppDestination) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleDarkMode: () -> Unit,
    onLogoClick: () -> Unit,
    onAuthClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val navEntries = if (isSignedIn) {
        listOf(
            NavEntry(
                AppDestination.WORKSPACE,
                strings.navWorkspace,
                Icons.Rounded.MovieCreation,
                Icons.Outlined.MovieCreation,
                "nav_workspace"
            ),
            NavEntry(
                AppDestination.PROJECTS,
                strings.navProjects,
                Icons.Rounded.VideoLibrary,
                Icons.Outlined.VideoLibrary,
                "nav_projects"
            ),
            NavEntry(
                AppDestination.DEMO,
                strings.navDemo,
                Icons.Rounded.AutoAwesome,
                Icons.Outlined.AutoAwesome,
                "nav_demo"
            ),
            NavEntry(
                AppDestination.PRICING,
                strings.navPricing,
                Icons.Rounded.WorkspacePremium,
                Icons.Outlined.WorkspacePremium,
                "nav_pricing"
            ),
            NavEntry(
                AppDestination.SETTINGS,
                strings.navSettings,
                Icons.Rounded.Settings,
                Icons.Outlined.Settings,
                "nav_settings"
            )
        )
    } else {
        listOf(
            NavEntry(
                AppDestination.LANDING,
                strings.navHome,
                Icons.Rounded.Home,
                Icons.Outlined.Home,
                "nav_home"
            ),
            NavEntry(
                AppDestination.DEMO,
                strings.navDemo,
                Icons.Rounded.AutoAwesome,
                Icons.Outlined.AutoAwesome,
                "nav_demo"
            ),
            NavEntry(
                AppDestination.PRICING,
                strings.navPricing,
                Icons.Rounded.WorkspacePremium,
                Icons.Outlined.WorkspacePremium,
                "nav_pricing"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            topBar = {
                ClipMindTopBar(
                    strings = strings,
                    currentLanguage = language,
                    darkMode = darkMode,
                    isSignedIn = isSignedIn,
                    onLanguageSelected = onLanguageSelected,
                    onToggleDarkMode = onToggleDarkMode,
                    onLogoClick = onLogoClick,
                    onAuthClick = onAuthClick
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navEntries.forEach { entry ->
                            val selected = destination == entry.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectDestination(entry.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = entry.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(entry.tag)
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navEntries.forEach { entry ->
                            val selected = destination == entry.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectDestination(entry.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = entry.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(entry.tag)
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    content()
                }
            }
        }
    }
}
