package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Spa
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.TazkiyahRepository
import com.example.ui.components.EntryDetailSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BreathingSessionScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MuhasabahScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.TherapyScreen
import com.example.ui.theme.TazkiyatunNafsTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.TazkiyahViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TazkiyatunNafsTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: "Sahabat Tazkiyah"
        val userEmail = user.email

        key(uid) {
            val viewModel: TazkiyahViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        TazkiyahViewModel(
                            repository = TazkiyahRepository(db, Firebase.auth),
                            currentUserId = uid,
                            initialDisplayName = displayName
                        )
                    }
                }
            )

            TazkiyahAuthenticatedShell(
                viewModel = viewModel,
                displayName = displayName,
                userEmail = userEmail,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun TazkiyahAuthenticatedShell(
    viewModel: TazkiyahViewModel,
    displayName: String,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val activeProtocol by viewModel.activeBreathingProtocol.collectAsStateWithLifecycle()
    val detailEntry by viewModel.selectedDetailEntry.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val message = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    if (selectedTab != AppTab.HOME && activeProtocol == null && detailEntry == null) {
        BackHandler {
            viewModel.selectTab(AppTab.HOME)
        }
    }

    if (activeProtocol != null) {
        BreathingSessionScreen(
            protocol = activeProtocol!!,
            onClose = { viewModel.closeBreathingSession() },
            onComplete = { duration, cycles, pre, post ->
                viewModel.completeBreathingSession(
                    protocol = activeProtocol!!,
                    durationSeconds = duration,
                    cyclesCompleted = cycles,
                    preCalmScore = pre,
                    postCalmScore = post
                )
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        AppTab.HOME -> HomeScreen(
                            displayName = displayName,
                            profileState = profileState,
                            entriesState = entriesState,
                            todayHikmah = viewModel.todayHikmah,
                            onStartMuhasabah = { viewModel.startNewMuhasabah() },
                            onOpenTherapy = { viewModel.selectTab(AppTab.THERAPY) },
                            onEntryClick = { viewModel.openEntryDetail(it) }
                        )
                        AppTab.MUHASABAH -> MuhasabahScreen(
                            formState = formState,
                            onSelectWindow = viewModel::updateTimeWindow,
                            onSelectScore = viewModel::updateQalbScore,
                            onSelectAilment = viewModel::updateDetectedAilment,
                            onToggleHabit = viewModel::toggleHabit,
                            onTriggerChange = viewModel::updateTriggerNote,
                            onReframingChange = viewModel::updateReframingNote,
                            onGratitudeChange = viewModel::updateGratitudeNote,
                            onCancelEdit = { viewModel.startNewMuhasabah() },
                            onSave = viewModel::saveMuhasabah
                        )
                        AppTab.THERAPY -> TherapyScreen(
                            sessionsState = sessionsState,
                            onStartProtocol = viewModel::startBreathingSession
                        )
                        AppTab.PROGRESS -> ProgressScreen(
                            displayName = displayName,
                            userEmail = userEmail,
                            profileState = profileState,
                            entriesState = entriesState,
                            sessionsState = sessionsState,
                            onUpdateDailyGoal = viewModel::updateDailyGoal,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (detailEntry != null) {
        EntryDetailSheet(
            entry = detailEntry!!,
            onDismiss = { viewModel.closeEntryDetail() },
            onEdit = { viewModel.editEntry(detailEntry!!) },
            onDelete = { viewModel.deleteEntry(detailEntry!!) }
        )
    }
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.HOME -> stringResource(R.string.nav_home)
    AppTab.MUHASABAH -> stringResource(R.string.nav_muhasabah)
    AppTab.THERAPY -> stringResource(R.string.nav_therapy)
    AppTab.PROGRESS -> stringResource(R.string.nav_progress)
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.MUHASABAH -> if (selected) Icons.Rounded.EditNote else Icons.Outlined.EditNote
    AppTab.THERAPY -> if (selected) Icons.Rounded.Spa else Icons.Outlined.Spa
    AppTab.PROGRESS -> if (selected) Icons.Rounded.BarChart else Icons.Outlined.BarChart
}
