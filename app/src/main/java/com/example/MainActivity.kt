package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.LocalPreferences
import com.example.data.LoyaltyRepository
import com.example.ui.LoyaltyViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.StickerCardScreen
import com.example.ui.theme.StempelKuTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_SCAN = "scan"
const val ROUTE_KARTU = "kartu"
const val ROUTE_ADMIN = "admin"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(
        route = ROUTE_SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_scan"
    ),
    NavDestinationItem(
        route = ROUTE_KARTU,
        labelRes = R.string.nav_card,
        selectedIcon = Icons.Rounded.CreditCard,
        unselectedIcon = Icons.Outlined.CreditCard,
        testTag = "nav_kartu"
    ),
    NavDestinationItem(
        route = ROUTE_ADMIN,
        labelRes = R.string.nav_admin,
        selectedIcon = Icons.Rounded.AdminPanelSettings,
        unselectedIcon = Icons.Outlined.AdminPanelSettings,
        testTag = "nav_admin"
    )
)

class MainActivity : ComponentActivity() {
    private var initialDeepLinkRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialDeepLinkRoute = parseDeepLinkRoute(intent)
        setContent {
            StempelKuTheme {
                AppContent(
                    deepLinkRoute = initialDeepLinkRoute,
                    onConsumeDeepLink = { initialDeepLinkRoute = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        initialDeepLinkRoute = parseDeepLinkRoute(intent)
    }

    private fun parseDeepLinkRoute(intent: Intent?): String? {
        val data = intent?.data ?: return null
        return when (data.host) {
            "kartu" -> ROUTE_KARTU
            "scan" -> ROUTE_SCAN
            else -> null
        }
    }
}

@Composable
fun AppContent(
    deepLinkRoute: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        androidx.compose.runtime.key(user.uid) {
            MainFeatureShell(
                currentUserId = user.uid,
                deepLinkRoute = deepLinkRoute,
                onConsumeDeepLink = onConsumeDeepLink
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainFeatureShell(
    currentUserId: String,
    deepLinkRoute: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LoyaltyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LoyaltyViewModel(
                    repository = LoyaltyRepository(db),
                    localPrefs = LocalPreferences(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val lastWhatsapp by viewModel.lastWhatsapp.collectAsStateWithLifecycle()
    val lastCustomerName by viewModel.lastCustomerName.collectAsStateWithLifecycle()
    val activeCustomer by viewModel.activeCustomer.collectAsStateWithLifecycle()
    val customerCardsState by viewModel.customerCardsState.collectAsStateWithLifecycle()
    val customerRequestsState by viewModel.customerRequestsState.collectAsStateWithLifecycle()
    val customerLogsState by viewModel.customerLogsState.collectAsStateWithLifecycle()

    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val isFirestoreAdmin by viewModel.isFirestoreAdmin.collectAsStateWithLifecycle()
    val pendingRequestsState by viewModel.adminPendingRequests.collectAsStateWithLifecycle()
    val allCustomersState by viewModel.adminAllCustomers.collectAsStateWithLifecycle()
    val allLogsState by viewModel.adminAllLogs.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    LaunchedEffect(deepLinkRoute) {
        val target = deepLinkRoute ?: return@LaunchedEffect
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        onConsumeDeepLink()
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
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
                if (useNavRail) {
                    NavigationRail {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SCAN,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SCAN) {
                        ScanScreen(
                            storeSettings = storeSettings,
                            lastWhatsapp = lastWhatsapp,
                            lastCustomerName = lastCustomerName,
                            activeCustomer = activeCustomer,
                            customerCardsState = customerCardsState,
                            customerRequestsState = customerRequestsState,
                            isSubmitting = isSubmitting,
                            onSubmitNewRegister = { name, wa ->
                                viewModel.submitNewCustomerRegistration(name, wa)
                            },
                            onSubmitAddStamp = { customer ->
                                viewModel.submitAddStamp(customer)
                            },
                            onSwitchProfile = { viewModel.switchCustomerProfile() },
                            onOpenStickerCard = { navigateToTab(ROUTE_KARTU) }
                        )
                    }

                    composable(ROUTE_KARTU) {
                        StickerCardScreen(
                            customer = activeCustomer,
                            storeSettings = storeSettings,
                            customerLogsState = customerLogsState,
                            onShowMessage = { msg -> viewModel.postMessage(msg) },
                            onNavigateToScan = { navigateToTab(ROUTE_SCAN) }
                        )
                    }

                    composable(ROUTE_ADMIN) {
                        AdminScreen(
                            isAdminUnlocked = isAdminUnlocked,
                            isFirestoreAdmin = isFirestoreAdmin,
                            storeSettings = storeSettings,
                            pendingRequestsState = pendingRequestsState,
                            allCustomersState = allCustomersState,
                            allLogsState = allLogsState,
                            latestReceipt = latestReceipt,
                            isSubmitting = isSubmitting,
                            onUnlockWithPin = { pin -> viewModel.unlockAdminWithPin(pin) },
                            onLockAdmin = { viewModel.lockAdmin() },
                            onUpdatePin = { newPin -> viewModel.updateSellerPin(newPin) },
                            onApproveRequest = { req -> viewModel.approveRequest(req) },
                            onRejectRequest = { req -> viewModel.rejectRequest(req) },
                            onClaimReward = { customer -> viewModel.claimReward(customer) },
                            onSaveStoreSettings = { shop, reward, wa, url ->
                                viewModel.saveStoreSettings(shop, reward, wa, url)
                            },
                            onDismissReceipt = { viewModel.clearLatestReceipt() },
                            onShowMessage = { msg -> viewModel.postMessage(msg) }
                        )
                    }
                }
            }
        }
    }
}
