package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.DriveAuthResult
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.firebase.WorkspaceRepository
import com.example.ui.KinsfolkViewModel
import com.example.ui.components.isTelevisionDevice
import com.example.ui.screens.AdaptiveAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SetupGuideDialog
import com.example.ui.screens.WorkspaceOnboardingScreen
import com.example.ui.theme.KinsfolkTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as KinsfolkApp
            val themeMode by app.preferencesStore.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            val setizenConfig by app.preferencesStore.setizenConfig.collectAsStateWithLifecycle(
                com.example.data.model.SetizenConfig()
            )
            KinsfolkTheme(themeMode = themeMode, setizenConfig = setizenConfig) {
                KinsfolkRoot(app = app, themeMode = themeMode)
            }
        }
    }
}

@Composable
private fun KinsfolkRoot(
    app: KinsfolkApp,
    themeMode: ThemeMode,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isOnline by app.isOnline.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authChecked by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showAuthSetupGuide by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        GoogleDriveAuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                authChecked = true
            },
            onUnauthenticated = {
                authChecked = true
            },
        )
    }

    val cycleTheme: () -> Unit = {
        val next = when (themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SETIZEN
            ThemeMode.SETIZEN -> ThemeMode.SYSTEM
        }
        scope.launch { app.preferencesStore.setThemeMode(next) }
    }

    if (!authChecked) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isSigningIn = isSigningIn,
            errorMessage = authError,
            themeMode = themeMode,
            onSignInClicked = {
                isSigningIn = true
                authError = null
                GoogleDriveAuthManager.onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onAuthSuccess = {
                        isSigningIn = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onAuthError = { msg ->
                        isSigningIn = false
                        authError = msg
                    },
                    onAuthCancelled = {
                        isSigningIn = false
                    },
                )
            },
            onOpenSetupGuide = { showAuthSetupGuide = true },
            onCycleTheme = cycleTheme,
        )
        if (showAuthSetupGuide) {
            SetupGuideDialog(
                onNotify = {},
                onDismiss = { showAuthSetupGuide = false },
            )
        }
        return
    }

    // Strict per-user keyed ViewModel & named Firestore database instance
    key(user.uid) {
        val vm: KinsfolkViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    val repo = WorkspaceRepository(db = db, auth = Firebase.auth)
                    KinsfolkViewModel(
                        appContext = app.applicationContext,
                        workspaceRepo = repo,
                        driveClient = app.driveClient,
                        preferencesStore = app.preferencesStore,
                        currentUserId = user.uid,
                        userEmail = user.email.orEmpty(),
                        userDisplayName = user.displayName ?: user.email?.substringBefore('@') ?: "Family Member",
                        driveIndexCache = app.driveIndexCache,
                        onReadCacheBytes = { app.getTempCacheSizeBytes() },
                        onClearCaches = { app.clearTempCaches() },
                    )
                }
            },
        )

        val state by vm.uiState.collectAsStateWithLifecycle()

        val isTv = remember(context) { context.isTelevisionDevice() }

        val driveAuthLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                when (val authRes = GoogleDriveAuthManager.handleAuthorizationActivityResult(context, result.data)) {
                    is DriveAuthResult.Success -> vm.onDriveTokenObtained()
                    is DriveAuthResult.Failure -> vm.onDriveAuthFailed(authRes.message, isTv = isTv)
                    is DriveAuthResult.NeedsResolution -> vm.onDriveAuthFailed("Additional Drive permission required.", isTv = isTv)
                }
            } else {
                vm.onDriveAuthFailed("Read-only Google Drive access was cancelled.", isTv = isTv)
            }
        }

        val triggerDriveAuth: (Boolean) -> Unit = { forceDirectOnTv ->
            scope.launch {
                when (val res = GoogleDriveAuthManager.requestReadOnlyDriveToken(context)) {
                    is DriveAuthResult.Success -> vm.onDriveTokenObtained()
                    is DriveAuthResult.NeedsResolution -> {
                        if (isTv && !forceDirectOnTv) {
                            vm.openTvPairingDialog()
                        } else {
                            val req = IntentSenderRequest.Builder(res.pendingIntent).build()
                            driveAuthLauncher.launch(req)
                        }
                    }
                    is DriveAuthResult.Failure -> vm.onDriveAuthFailed(res.message, isTv = isTv)
                }
            }
        }

        LaunchedEffect(vm) {
            vm.requestDriveAuth.collect { forceDirectOnTv ->
                triggerDriveAuth(forceDirectOnTv)
            }
        }

        val doSignOut: () -> Unit = {
            scope.launch { app.clearTempCaches() }
            GoogleDriveAuthManager.signOut(
                credentialManager = credentialManager,
                scope = scope,
                onSignOutComplete = { currentUser = null },
            )
        }

        when {
            state.isLoadingWorkspace -> {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            state.activeWorkspace == null -> {
                WorkspaceOnboardingScreen(
                    userEmail = vm.userEmail,
                    isBusy = state.workspaceBusy,
                    errorMessage = state.workspaceError,
                    onCreateWorkspace = { name, pin -> vm.createWorkspace(name, pin) },
                    onJoinWorkspace = { code -> vm.joinWorkspace(code) },
                    onClearError = { vm.clearWorkspaceError() },
                    onSignOut = doSignOut,
                )
            }
            else -> {
                AdaptiveAppShell(
                    viewModel = vm,
                    state = state,
                    isOnline = isOnline,
                    onSignOut = doSignOut,
                )
            }
        }
    }
}
