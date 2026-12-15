package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.Machine
import com.example.data.PachiRepository
import com.example.data.UiState
import com.example.data.catalog.CatalogDatabase
import com.example.data.catalog.CatalogRepository
import com.example.ui.PachiViewModel
import com.example.ui.components.MachineSettingDialog
import com.example.ui.components.TutorialDialog
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MachineListScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PachiBorderTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val PREFS_NAME = "pachi_border_prefs"
private const val KEY_TUTORIAL_SEEN = "tutorial_seen_v1"
private const val KEY_QUICK_GUIDE_DISMISSED = "quick_guide_dismissed_v1"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )
        setContent {
            PachiBorderTheme {
                AppContent()
            }
        }
    }
}

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    COUNTER("counter", R.string.nav_counter, Icons.Filled.Speed, Icons.Outlined.Speed),
    SIMULATOR("simulator", R.string.nav_simulator, Icons.Filled.Calculate, Icons.Outlined.Calculate),
    CATALOG("catalog", R.string.nav_catalog, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    MACHINES(
        "machines",
        R.string.nav_machines,
        Icons.AutoMirrored.Filled.ViewList,
        Icons.AutoMirrored.Outlined.ViewList
    ),
    HISTORY("history", R.string.nav_history, Icons.Filled.BarChart, Icons.Outlined.BarChart)
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        key(user.uid) {
            AuthenticatedMainShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email ?: ""
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedMainShell(
    currentUserId: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    val viewModel: PachiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val catalogDao = CatalogDatabase.getInstance(app).catalogMachineDao()
                PachiViewModel(
                    repository = PachiRepository(db),
                    catalogRepository = CatalogRepository(catalogDao),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val catalogMachines by viewModel.catalogMachines.collectAsStateWithLifecycle()
    val selectedMachineId by viewModel.selectedMachineId.collectAsStateWithLifecycle()

    val registeredMachineNames = remember(machinesState) {
        (machinesState as? UiState.Success)?.data?.map { it.name }?.toSet().orEmpty()
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.COUNTER) }
    var showMachineDialog by remember { mutableStateOf(false) }
    var editingMachine by remember { mutableStateOf<Machine?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by rememberSaveable {
        mutableStateOf(!prefs.getBoolean(KEY_TUTORIAL_SEEN, false))
    }
    var showQuickGuide by rememberSaveable {
        mutableStateOf(!prefs.getBoolean(KEY_QUICK_GUIDE_DISMISSED, false))
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != AppTab.COUNTER) {
        currentTab = AppTab.COUNTER
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.app_icon_pachinko_1796652043301),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when (currentTab) {
                                    AppTab.COUNTER -> stringResource(R.string.app_name)
                                    AppTab.SIMULATOR -> "期待収支・時給計算"
                                    AppTab.CATALOG -> "デジパチ ボーダーDB"
                                    AppTab.MACHINES -> "マイ機種一覧"
                                    AppTab.HISTORY -> "収支・稼働分析"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showTutorialDialog = true },
                            modifier = Modifier.testTag("tutorial_help_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = stringResource(R.string.open_tutorial),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.COUNTER -> CounterScreen(
                            machinesState = machinesState,
                            selectedMachineId = selectedMachineId,
                            catalogCount = catalogMachines.size,
                            showQuickGuide = showQuickGuide,
                            onDismissQuickGuide = {
                                showQuickGuide = false
                                prefs.edit().putBoolean(KEY_QUICK_GUIDE_DISMISSED, true).apply()
                            },
                            onOpenTutorial = { showTutorialDialog = true },
                            onOpenCatalog = { currentTab = AppTab.CATALOG },
                            onSelectMachine = viewModel::selectMachine,
                            onOpenRegisterDialog = {
                                editingMachine = null
                                showMachineDialog = true
                            },
                            onEditMachineSettings = { machine ->
                                editingMachine = machine
                                showMachineDialog = true
                            },
                            onSaveStartSpins = viewModel::saveStartSpins,
                            onApplyNextSpin = viewModel::applyNextSpin,
                            onRecordJackpot = viewModel::recordJackpot,
                            onRemoveLastJackpot = viewModel::removeLastJackpot,
                            onAdjustCash = viewModel::adjustCashInvestment,
                            onAdjustHeldBalls = viewModel::adjustHeldBalls,
                            onAdjustOutputBalls = viewModel::adjustOutputBalls,
                            onAdjustYuTimeRemaining = viewModel::adjustYuTimeRemaining,
                            onUpdateCounterDirect = { machine, start, curr, accSpins, yen, balls, output, rem, memo ->
                                viewModel.updateCounter(
                                    machine = machine,
                                    startSpins = start,
                                    currentSpins = curr,
                                    investedYen = yen,
                                    investedBalls = balls,
                                    outputBalls = output,
                                    yuTimeRemaining = rem,
                                    memo = memo,
                                    accumulatedNormalSpins = accSpins
                                )
                            },
                            onResetCounter = viewModel::resetCounter,
                            onSaveSession = viewModel::saveSession
                        )

                        AppTab.SIMULATOR -> SimulatorScreen(
                            myMachines = (machinesState as? UiState.Success)?.data.orEmpty()
                        )

                        AppTab.CATALOG -> CatalogScreen(
                            catalogMachines = catalogMachines,
                            registeredMachineNames = registeredMachineNames,
                            onStartWithCatalogMachine = { item, rate ->
                                viewModel.importFromCatalog(
                                    item = item,
                                    exchangeRate = rate,
                                    selectAfterImport = true,
                                    onReady = { currentTab = AppTab.COUNTER }
                                )
                            },
                            onAddCatalogMachineOnly = { item, rate ->
                                viewModel.importFromCatalog(
                                    item = item,
                                    exchangeRate = rate,
                                    selectAfterImport = false
                                )
                            }
                        )

                        AppTab.MACHINES -> MachineListScreen(
                            machinesState = machinesState,
                            selectedMachineId = selectedMachineId,
                            onSelectAndOpenCounter = { machine ->
                                viewModel.selectMachine(machine.id)
                                currentTab = AppTab.COUNTER
                            },
                            onOpenCatalogClick = { currentTab = AppTab.CATALOG },
                            onAddMachineClick = {
                                editingMachine = null
                                showMachineDialog = true
                            },
                            onEditMachineClick = { machine ->
                                editingMachine = machine
                                showMachineDialog = true
                            },
                            onDeleteMachine = viewModel::deleteMachine
                        )

                        AppTab.HISTORY -> HistoryScreen(
                            sessionsState = sessionsState,
                            onDeleteSession = viewModel::deleteSession,
                            onUpdateSessionMemo = viewModel::updateSessionMemo
                        )
                    }
                }
            }
        }
    }

    if (showTutorialDialog) {
        TutorialDialog(
            onDismiss = {
                showTutorialDialog = false
                prefs.edit().putBoolean(KEY_TUTORIAL_SEEN, true).apply()
            },
            onOpenCatalog = {
                currentTab = AppTab.CATALOG
            }
        )
    }

    if (showMachineDialog) {
        MachineSettingDialog(
            machine = editingMachine,
            onDismiss = {
                showMachineDialog = false
                editingMachine = null
            },
            onSave = { name, border, rate, hasYuTime, ceiling ->
                val target = editingMachine
                if (target == null) {
                    viewModel.addMachine(name, border, rate, hasYuTime, ceiling)
                } else {
                    viewModel.updateMachineSettings(target, name, border, rate, hasYuTime, ceiling)
                }
                showMachineDialog = false
                editingMachine = null
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.sign_out_confirm_title)) },
            text = {
                val accountLine = if (userDisplayName.isNotBlank()) {
                    "ログイン中: $userDisplayName\n\n"
                } else {
                    ""
                }
                Text(accountLine + stringResource(R.string.sign_out_confirm_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
