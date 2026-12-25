package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.findActivity
import com.example.auth.signOut
import com.example.data.DeedRepository
import com.example.data.configureAppCheck
import com.example.ui.AuthScreen
import com.example.ui.AutoFillBrowserScreen
import com.example.ui.DeedEditorScreen
import com.example.ui.DeedViewModel
import com.example.ui.DeedsHomeScreen
import com.example.ui.PersistentBrowserState
import com.example.ui.TemplatesSettingsScreen
import com.example.ui.UiState
import com.example.ui.theme.DeedFillTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before Compose UI or ViewModels.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            DeedFillTheme {
                AppContent()
            }
        }
    }
}

private enum class AppTab(
    val routeTag: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DEEDS("tab_deeds", "Deeds", Icons.Filled.Description, Icons.Outlined.Description),
    AUTOFILL("tab_autofill", "Auto-Fill", Icons.Filled.AutoFixHigh, Icons.Outlined.AutoFixHigh),
    TEMPLATES("tab_templates", "Templates", Icons.Filled.Tune, Icons.Outlined.Tune)
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            DeedFillWorkspace(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty()
            )
        }
    }
}

@Composable
private fun DeedFillWorkspace(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DeedViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DeedViewModel(DeedRepository(db), currentUserId)
            }
        }
    )

    val deedsState by viewModel.deedsState.collectAsStateWithLifecycle()
    val templatesState by viewModel.templatesState.collectAsStateWithLifecycle()
    val extractionState by viewModel.extractionState.collectAsStateWithLifecycle()
    val editingDeed by viewModel.editingDeed.collectAsStateWithLifecycle()
    val selectedDeedForFill by viewModel.selectedDeedForFill.collectAsStateWithLifecycle()
    val targetUrl by viewModel.targetUrl.collectAsStateWithLifecycle()
    val lastAutoFillResult by viewModel.lastAutoFillResult.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(AppTab.DEEDS) }
    var showEditor by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Keep one live WebView per signed-in session so Back / tab switches / editor never close the filled website.
    val browserState = remember(currentUserId) {
        PersistentBrowserState(context, targetUrl)
    }
    DisposableEffect(browserState) {
        onDispose {
            browserState.destroy()
        }
    }

    // Intercept system Back so filled Bihar Bhumi page stays alive in memory (never exits/closes WebView)
    BackHandler(enabled = !showEditor) {
        when (activeTab) {
            AppTab.AUTOFILL -> activeTab = AppTab.DEEDS
            AppTab.TEMPLATES -> activeTab = AppTab.DEEDS
            AppTab.DEEDS -> context.findActivity()?.moveTaskToBack(true)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val deedsList = (deedsState as? UiState.Success)?.data.orEmpty()
    val templatesList = (templatesState as? UiState.Success)?.data.orEmpty()

    if (showEditor && editingDeed != null) {
        DeedEditorScreen(
            deed = editingDeed!!,
            isSaving = isSaving,
            onDeedChange = viewModel::updateEditingDeed,
            onBack = { showEditor = false },
            onSave = {
                viewModel.saveEditingDeed {
                    showEditor = false
                }
            },
            onSaveAndFill = { _, url ->
                viewModel.saveEditingDeed { saved ->
                    viewModel.selectDeedForFill(saved)
                    viewModel.setTargetUrl(url)
                    showEditor = false
                    activeTab = AppTab.AUTOFILL
                }
            },
            onDelete = {
                viewModel.deleteDeed(editingDeed!!.id) {
                    showEditor = false
                }
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.routeTag)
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
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.routeTag)
                            )
                        }
                    }
                }

                when (activeTab) {
                    AppTab.DEEDS -> DeedsHomeScreen(
                        deedsState = deedsState,
                        extractionState = extractionState,
                        onUploadPdfOrImage = { input, useOfflineOcr ->
                            viewModel.extractDeed(context, input, preferOfflineOcr = useOfflineOcr) {
                                showEditor = true
                            }
                        },
                        onRetryWithOfflineOcr = {
                            viewModel.retryLastInputWithOfflineOcr(context) {
                                showEditor = true
                            }
                        },
                        onDismissExtractionError = viewModel::dismissExtractionError,
                        onManualAdd = {
                            viewModel.startNewManualDeed()
                            showEditor = true
                        },
                        onEditDeed = { deed ->
                            viewModel.openDeedForEdit(deed)
                            showEditor = true
                        },
                        onAutoFillDeed = { deed, url ->
                            viewModel.selectDeedForFill(deed)
                            viewModel.setTargetUrl(url)
                            activeTab = AppTab.AUTOFILL
                        }
                    )

                    AppTab.AUTOFILL -> AutoFillBrowserScreen(
                        browserState = browserState,
                        deeds = deedsList,
                        selectedDeed = selectedDeedForFill,
                        targetUrl = targetUrl,
                        templates = templatesList,
                        lastResult = lastAutoFillResult,
                        onSelectDeed = viewModel::selectDeedForFill,
                        onNavigateUrl = viewModel::setTargetUrl,
                        onFillResult = viewModel::recordAutoFillResult,
                        onDismissResult = viewModel::clearAutoFillResult,
                        onGoUploadDeed = { activeTab = AppTab.DEEDS }
                    )

                    AppTab.TEMPLATES -> TemplatesSettingsScreen(
                        userEmail = userEmail,
                        userDisplayName = userDisplayName,
                        templatesState = templatesState,
                        onSaveTemplate = viewModel::saveTemplate,
                        onDeleteTemplate = viewModel::deleteTemplate,
                        onOpenUrl = { url ->
                            viewModel.setTargetUrl(url)
                            activeTab = AppTab.AUTOFILL
                        },
                        onSignOut = {
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }
}
