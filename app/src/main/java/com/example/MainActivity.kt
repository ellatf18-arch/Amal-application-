package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.QrCode2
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOutAmal
import com.example.core.AmalLocalization
import com.example.core.AppLanguage
import com.example.core.UserPreferencesRepository
import com.example.core.configureAppCheck
import com.example.data.model.AmalUiState
import com.example.data.repository.AmalAiRepository
import com.example.data.repository.AmalFirestoreRepository
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.MenuAndQrStudioScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.OperationsAndAdminScreen
import com.example.ui.screens.PublicLandingAndMenuScreen
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalTheme
import com.example.ui.viewmodel.AmalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_EXPLORE = "explore"
private const val ROUTE_OWNER = "owner"
private const val ROUTE_MENU_QR = "menu_qr"
private const val ROUTE_AI_STUDIO = "ai_studio"
private const val ROUTE_OPS_ADMIN = "ops_admin"

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AmalTheme(darkTheme = false) {
                AmalRootApp()
            }
        }
    }
}

@Composable
private fun AmalRootApp() {
    val context = LocalContext.current
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
    val localPrefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.core.LocalUserPrefs()
    )
    val scope = rememberCoroutineScope()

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
        AuthScreen(
            selectedLanguage = localPrefs.language,
            onSelectLanguage = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName ?: email.substringBefore("@").ifBlank { "AMAL Partner" }
        val isVerifiedAdmin = email.equals("ella.tf18@gmail.com", ignoreCase = true) && user.isEmailVerified

        key(uid) {
            val vm: AmalViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        AmalViewModel(
                            firestoreRepo = AmalFirestoreRepository(db),
                            aiRepo = AmalAiRepository(),
                            prefsRepo = UserPreferencesRepository(app),
                            currentUserId = uid,
                            currentUserEmail = email,
                            currentUserDisplayName = displayName,
                            isVerifiedPlatformAdmin = isVerifiedAdmin,
                        )
                    }
                },
            )
            AmalAuthenticatedShell(viewModel = vm)
        }
    }
}

@Composable
private fun AmalAuthenticatedShell(viewModel: AmalViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val copy = AmalLocalization.copy(localPrefs.language)

    val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
    val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val branchesState by viewModel.branchesState.collectAsStateWithLifecycle()
    val publicMenusState by viewModel.publicMenusState.collectAsStateWithLifecycle()
    val subRequestsState by viewModel.subscriptionRequestsState.collectAsStateWithLifecycle()
    val paymentVerificationsState by viewModel.paymentVerificationsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val dailyFreeQuota by viewModel.dailyFreeVerificationQuota.collectAsStateWithLifecycle()
    val adminBusinessesState by viewModel.adminBusinessesState.collectAsStateWithLifecycle()
    val adminRequestsState by viewModel.adminSubscriptionRequestsState.collectAsStateWithLifecycle()

    val chatRole by viewModel.selectedChatRole.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val menuAiState by viewModel.menuAiState.collectAsStateWithLifecycle()
    val searchAiState by viewModel.searchAiState.collectAsStateWithLifecycle()
    val deepThinkingState by viewModel.deepThinkingState.collectAsStateWithLifecycle()

    val banner by viewModel.actionBanner.collectAsStateWithLifecycle()
    var openWizardOnOwnerTab by remember { mutableStateOf(false) }

    LaunchedEffect(banner) {
        val msg = banner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val destinations = remember(copy) {
        listOf(
            NavDestination(ROUTE_EXPLORE, copy.navExplore, Icons.Default.Explore),
            NavDestination(ROUTE_OWNER, copy.navOwner, Icons.Default.Dashboard),
            NavDestination(ROUTE_MENU_QR, copy.navMenuQr, Icons.Default.QrCode2),
            NavDestination(ROUTE_AI_STUDIO, copy.navAiStudio, Icons.Default.AutoAwesome),
            NavDestination(ROUTE_OPS_ADMIN, copy.navOpsMore, Icons.Default.AdminPanelSettings),
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_EXPLORE

    val categories = (categoriesState as? AmalUiState.Success)?.data.orEmpty()
    val products = (productsState as? AmalUiState.Success)?.data.orEmpty()
    val branches = (branchesState as? AmalUiState.Success)?.data.orEmpty()
    val subRequests = (subRequestsState as? AmalUiState.Success)?.data.orEmpty()
    val paymentVerifications = (paymentVerificationsState as? AmalUiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? AmalUiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = AmalForest) {
                        destinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_EXPLORE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isExpanded) {
                    NavigationRail(containerColor = AmalForest) {
                        destinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(ROUTE_EXPLORE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_EXPLORE,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 900.dp),
                    ) {
                        composable(ROUTE_EXPLORE) {
                            PublicLandingAndMenuScreen(
                                copy = copy,
                                lowBandwidthMode = localPrefs.lowBandwidthMode,
                                publicMenusState = publicMenusState,
                                onGetBusinessOnline = {
                                    openWizardOnOwnerTab = true
                                    navController.navigate(ROUTE_OWNER) {
                                        launchSingleTop = true
                                    }
                                },
                                onViewPublicMenu = { snapshot ->
                                    if (snapshot.ownerId == viewModel.currentUserId) {
                                        viewModel.simulateOrRecordMenuTraffic(snapshot.businessId, false)
                                    }
                                },
                            )
                        }
                        composable(ROUTE_OWNER) {
                            OwnerDashboardScreen(
                                copy = copy,
                                businessesState = businessesState,
                                activeBusiness = activeBusiness,
                                categories = categories,
                                products = products,
                                branches = branches,
                                paymentVerifications = paymentVerifications,
                                auditLogs = auditLogs,
                                dailyFreeQuota = dailyFreeQuota,
                                showWizardInitially = openWizardOnOwnerTab,
                                onDismissInitialWizardFlag = { openWizardOnOwnerTab = false },
                                onSelectBusiness = viewModel::selectBusiness,
                                onRegisterBusiness = { name, slug, type, desc, city, addr, phone, methods, tb, cbe, branchesCount ->
                                    viewModel.registerBusiness(
                                        name = name,
                                        slug = slug,
                                        type = type,
                                        description = desc,
                                        city = city,
                                        address = addr,
                                        phone = phone,
                                        paymentMethods = methods,
                                        telebirrAccount = tb,
                                        cbeAccount = cbe,
                                        branchCount = branchesCount,
                                    )
                                },
                                onAddBranch = viewModel::addBranch,
                                onOpenMenuBuilder = { navController.navigate(ROUTE_MENU_QR) { launchSingleTop = true } },
                                onOpenSubscriptions = { navController.navigate(ROUTE_OPS_ADMIN) { launchSingleTop = true } },
                            )
                        }
                        composable(ROUTE_MENU_QR) {
                            MenuAndQrStudioScreen(
                                business = activeBusiness,
                                categories = categories,
                                products = products,
                                lowBandwidthMode = localPrefs.lowBandwidthMode,
                                menuAiState = menuAiState,
                                onGoToOwnerRegister = {
                                    openWizardOnOwnerTab = true
                                    navController.navigate(ROUTE_OWNER) { launchSingleTop = true }
                                },
                                onAddCategory = viewModel::addCategory,
                                onMoveCategory = { bizId, idx, up -> viewModel.moveCategory(bizId, categories, idx, up) },
                                onDeleteCategory = viewModel::deleteCategory,
                                onAddProduct = viewModel::addProduct,
                                onToggleProductAvailability = viewModel::toggleProductAvailability,
                                onMoveProduct = { bizId, idx, up -> viewModel.moveProduct(bizId, products, idx, up) },
                                onDeleteProduct = viewModel::deleteProduct,
                                onPublishMenu = { biz, pub -> viewModel.publishMenu(biz, categories, products, pub) },
                                onRegenerateQr = viewModel::regenerateQr,
                                onRecordPreviewMetric = viewModel::simulateOrRecordMenuTraffic,
                                onGenerateAiCopy = viewModel::generateMenuCopySuggestion,
                            )
                        }
                        composable(ROUTE_AI_STUDIO) {
                            AiStudioScreen(
                                activeBusiness = activeBusiness,
                                selectedRole = chatRole,
                                chatMessages = chatMessages,
                                chatStreamingText = chatStreamingText,
                                chatError = chatError,
                                searchState = searchAiState,
                                deepThinkingState = deepThinkingState,
                                onSelectChatRole = viewModel::selectChatRole,
                                onSendChatMessage = viewModel::sendChatMessage,
                                onClearChat = viewModel::clearChatHistory,
                                onRunMarketSearch = viewModel::runMarketSearch,
                                onRunDeepThinking = viewModel::runDeepStrategicThinking,
                            )
                        }
                        composable(ROUTE_OPS_ADMIN) {
                            OperationsAndAdminScreen(
                                activeBusiness = activeBusiness,
                                currentUserId = viewModel.currentUserId,
                                currentUserEmail = viewModel.currentUserEmail,
                                isVerifiedPlatformAdmin = viewModel.isVerifiedPlatformAdmin,
                                localPrefs = localPrefs,
                                subscriptionRequests = subRequests,
                                paymentVerifications = paymentVerifications,
                                dailyFreeQuota = dailyFreeQuota,
                                adminBusinessesState = adminBusinessesState,
                                adminRequestsState = adminRequestsState,
                                onSelectLanguage = viewModel::setLanguage,
                                onToggleLowBandwidth = viewModel::setLowBandwidthMode,
                                onSwitchRole = viewModel::switchRole,
                                onSubmitSubscriptionRequest = viewModel::submitSubscriptionUpgradeRequest,
                                onDowngradeToStandard = viewModel::downgradePlanToStandard,
                                onLogDirectCustomerPayment = { bizId, ch, ref, amt ->
                                    viewModel.logDirectCustomerPayment(bizId, ch, ref, amt, paymentVerifications)
                                },
                                onAdminUpdateApproval = viewModel::adminUpdateApproval,
                                onAdminReviewSubscription = viewModel::adminReviewSubscription,
                                onSignOut = {
                                    signOutAmal(credentialManager, scope)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
