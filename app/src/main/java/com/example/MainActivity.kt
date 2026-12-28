package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.UserRole
import com.example.dispatch.DispatchRepository
import com.example.dispatch.LiveTripsScreen
import com.example.dispatch.createTripChannel
import com.example.firebase.AiAssistantRepository
import com.example.firebase.CloudRepository
import com.example.firebase.FtlRateRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutFirebase
import com.example.ui.MainViewModel
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AiCloudConnectCard
import com.example.ui.screens.AiHubScreen
import com.example.ui.screens.CustomerHelpScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.CustomerPaymentScreen
import com.example.ui.screens.CustomerProfileScreen
import com.example.ui.screens.CustomerTripsScreen
import com.example.ui.screens.DriverOtpVerificationScreen
import com.example.ui.screens.DriverRegistrationWizardScreen
import com.example.ui.screens.DriverStatusDashboardScreen
import com.example.ui.screens.DriverSubmissionSuccessScreen
import com.example.ui.screens.FirstAuthScreen
import com.example.ui.screens.LocationPickerScreen
import com.example.ui.screens.LoginSignupScreen
import com.example.ui.screens.RouteMapScreen
import com.example.ui.screens.RoutePriceExplorerScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WelcomeRoleScreen
import com.example.ui.screens.admin.SellerDashboardScreen
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTheme
import com.example.ui.theme.TimeboundWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object Routes {
    const val SPLASH = "splash"
    const val FIRST_AUTH = "first_auth"
    const val WELCOME = "welcome"
    const val LOGIN = "login/{role}"
    const val DRIVER_OTP = "driver_otp"
    const val DRIVER_REGISTER = "driver_register"
    const val DRIVER_SUCCESS = "driver_success/{refId}"
    const val DRIVER_STATUS = "driver_status"
    const val CUSTOMER_HOME = "customer_home"
    const val LOCATION_PICKER = "location_picker/{mode}"
    const val ROUTE_MAP = "route_map/{mode}"
    const val ROUTE_EXPLORER = "route_explorer?dest={dest}"
    const val CUSTOMER_TRIPS = "customer_trips"
    const val CUSTOMER_PAYMENT = "customer_payment"
    const val AI_HUB = "ai_hub"
    const val CUSTOMER_HELP = "customer_help"
    const val CUSTOMER_PROFILE = "customer_profile"
    const val ADMIN_PANEL = "admin_panel"
    const val SELLER_DASHBOARD = "seller_dashboard"
    const val LIVE_TRIPS = "live_trips"

    fun login(role: String) = "login/$role"
    fun locationPicker(isLoading: Boolean, isExtraStop: Boolean = false): String {
        val base = if (isLoading) "loading" else "unloading"
        return "location_picker/${if (isExtraStop) "extra_$base" else base}"
    }
    fun routeMap(isDriverMode: Boolean) = "route_map/${if (isDriverMode) "driver" else "customer"}"
    fun routeMapMode(mode: String) = "route_map/$mode"
    fun explorer(dest: String?) = if (dest.isNullOrBlank()) "route_explorer" else "route_explorer?dest=$dest"
    fun driverSuccess(refId: String) = "driver_success/$refId"
}

private data class CustomerNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val customerBottomItems = listOf(
    CustomerNavItem(Routes.CUSTOMER_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    CustomerNavItem(Routes.CUSTOMER_TRIPS, "My Trips", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    CustomerNavItem(Routes.CUSTOMER_PAYMENT, "Payments", Icons.Rounded.CurrencyRupee, Icons.Outlined.CurrencyRupee),
    CustomerNavItem(Routes.AI_HUB, "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    CustomerNavItem(Routes.CUSTOMER_HELP, "Help", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run immediately after super.onCreate before Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        createTripChannel(this)
        enableEdgeToEdge()
        val app = application as TimeboundApp
        setContent {
            TimeboundTheme {
                var firebaseUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        firebaseUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose {
                        Firebase.auth.removeAuthStateListener(listener)
                    }
                }

                LaunchedEffect(firebaseUser?.uid) {
                    val fbUser = firebaseUser ?: return@LaunchedEffect
                    app.cloudRepository.ensureCloudProfile(
                        displayName = fbUser.displayName ?: "TIME BOUND User",
                        role = UserRole.CUSTOMER
                    )
                    DispatchRepository.get(this@MainActivity).registerPushToken()
                }

                val vm: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(app.repository)
                )
                TimeboundRoot(
                    firebaseUser = firebaseUser,
                    viewModel = vm,
                    cloudRepository = app.cloudRepository,
                    ftlRateRepository = app.ftlRateRepository,
                    aiRepository = app.aiRepository,
                    onRefreshFirebaseUser = { firebaseUser = Firebase.auth.currentUser }
                )
            }
        }
    }
}

@Composable
private fun TimeboundRoot(
    firebaseUser: FirebaseUser?,
    viewModel: MainViewModel,
    cloudRepository: CloudRepository,
    ftlRateRepository: FtlRateRepository,
    aiRepository: AiAssistantRepository,
    onRefreshFirebaseUser: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val session by viewModel.session.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showCustomerBottomBar = currentRoute in setOf(
        Routes.CUSTOMER_HOME,
        Routes.ROUTE_EXPLORER,
        "route_explorer",
        Routes.CUSTOMER_TRIPS,
        Routes.AI_HUB,
        Routes.CUSTOMER_PAYMENT,
        Routes.CUSTOMER_HELP
    )

    val navigateByRole: (String) -> Unit = { role ->
        val dest = when (role) {
            UserRole.DRIVER -> Routes.DRIVER_STATUS
            UserRole.SELLER -> Routes.SELLER_DASHBOARD
            UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM, UserRole.OPERATIONS -> Routes.ADMIN_PANEL
            else -> Routes.CUSTOMER_HOME
        }
        navController.navigate(dest) {
            popUpTo(0) { inclusive = true }
        }
    }

    val performFullSignOut: () -> Unit = {
        viewModel.logout()
        scope.launch {
            DispatchRepository.get(context).removePushToken()
            signOutFirebase(credentialManager, scope) {
                onRefreshFirebaseUser()
            }
        }
        navController.navigate(Routes.FIRST_AUTH) {
            popUpTo(0) { inclusive = true }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showCustomerBottomBar) {
                NavigationBar(
                    containerColor = TimeboundWhite,
                    tonalElevation = 3.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    customerBottomItems.forEach { item ->
                        val isSelected = currentRoute == item.route ||
                            (item.route == Routes.CUSTOMER_HOME && (currentRoute == Routes.ROUTE_EXPLORER || currentRoute == "route_explorer"))
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(Routes.CUSTOMER_HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(24.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TimeboundInk,
                                selectedTextColor = TimeboundInk,
                                unselectedIconColor = TimeboundTextMuted,
                                unselectedTextColor = TimeboundTextMuted,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            val savedRole = session.role
                            if (savedRole != null && session.userId != null) {
                                navigateByRole(savedRole)
                            } else if (firebaseUser != null) {
                                navController.navigate(Routes.WELCOME) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            } else {
                                navController.navigate(Routes.FIRST_AUTH) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(Routes.FIRST_AUTH) {
                    FirstAuthScreen(
                        viewModel = viewModel,
                        onAuthenticated = navigateByRole,
                        onGoogleSignedIn = {
                            onRefreshFirebaseUser()
                            scope.launch {
                                val google = Firebase.auth.currentUser
                                val result = if (google != null && google.isEmailVerified) {
                                    viewModel.repository.signInWithGoogleIdentity(
                                        uid = google.uid,
                                        email = google.email.orEmpty(),
                                        displayName = google.displayName.orEmpty(),
                                        cloudRole = ftlRateRepository.resolveEffectiveRole(google.uid)
                                    )
                                } else {
                                    Result.failure(IllegalStateException("Google sign-in did not complete."))
                                }
                                result
                                    .onSuccess { navigateByRole(it.role) }
                                    .onFailure {
                                        navController.navigate(Routes.WELCOME) {
                                            popUpTo(Routes.FIRST_AUTH) { inclusive = true }
                                        }
                                    }
                            }
                        }
                    )
                }

                composable(Routes.WELCOME) {
                    WelcomeRoleScreen(
                        viewModel = viewModel,
                        onAuthenticated = navigateByRole,
                        onNavigateLogin = { role -> navController.navigate(Routes.login(role)) },
                        onNavigateDriverOtp = { navController.navigate(Routes.DRIVER_OTP) }
                    )
                }

                composable(
                    route = Routes.LOGIN,
                    arguments = listOf(navArgument("role") { type = NavType.StringType })
                ) { entry ->
                    val role = entry.arguments?.getString("role") ?: UserRole.CUSTOMER
                    LoginSignupScreen(
                        role = role,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onSuccess = navigateByRole
                    )
                }

                composable(Routes.DRIVER_OTP) {
                    DriverOtpVerificationScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onVerified = {
                            navController.navigate(Routes.DRIVER_REGISTER) {
                                popUpTo(Routes.DRIVER_OTP) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.DRIVER_REGISTER) {
                    DriverRegistrationWizardScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onSubmitted = { refId ->
                            navController.navigate(Routes.driverSuccess(refId)) {
                                popUpTo(Routes.DRIVER_REGISTER) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = Routes.DRIVER_SUCCESS,
                    arguments = listOf(navArgument("refId") { type = NavType.StringType })
                ) { entry ->
                    val refId = entry.arguments?.getString("refId") ?: "TB-DRV-000000"
                    DriverSubmissionSuccessScreen(
                        referenceId = refId,
                        onViewStatus = {
                            navController.navigate(Routes.DRIVER_STATUS) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.DRIVER_STATUS) {
                    DriverStatusDashboardScreen(
                        viewModel = viewModel,
                        onStartNewVehicle = { navController.navigate(Routes.DRIVER_REGISTER) },
                        onResubmit = { navController.navigate(Routes.DRIVER_REGISTER) },
                        onOpenDriverMap = { navController.navigate(Routes.routeMap(isDriverMode = true)) },
                        onOpenLiveTrips = { navController.navigate(Routes.LIVE_TRIPS) },
                        onLogout = performFullSignOut
                    )
                }

                composable(Routes.CUSTOMER_HOME) {
                    CustomerHomeScreen(
                        viewModel = viewModel,
                        onOpenRouteExplorer = { dest -> navController.navigate(Routes.explorer(dest)) },
                        onOpenLocationPicker = { isLoading ->
                            navController.navigate(Routes.locationPicker(isLoading))
                        },
                        onOpenExtraStopPicker = { isLoading ->
                            navController.navigate(Routes.locationPicker(isLoading, isExtraStop = true))
                        },
                        onOpenRouteMap = { navController.navigate(Routes.routeMap(isDriverMode = false)) },
                        onOpenProfile = { navController.navigate(Routes.CUSTOMER_PROFILE) },
                        onOpenCallSupport = { navController.navigate(Routes.CUSTOMER_HELP) },
                        onBookingCreated = { navController.navigate(Routes.CUSTOMER_TRIPS) },
                        cloudRepository = if (firebaseUser != null) cloudRepository else null,
                        ftlRateRepository = if (firebaseUser != null) ftlRateRepository else null
                    )
                }

                composable(
                    route = Routes.LOCATION_PICKER,
                    arguments = listOf(navArgument("mode") { type = NavType.StringType })
                ) { entry ->
                    val mode = entry.arguments?.getString("mode") ?: "loading"
                    val isExtraStop = mode.startsWith("extra_")
                    val isLoading = mode.endsWith("loading") && !mode.endsWith("unloading")
                    LocationPickerScreen(
                        isLoading = isLoading,
                        isExtraStop = isExtraStop,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenMapPicker = {
                            navController.navigate(
                                if (isExtraStop) Routes.routeMapMode(mode)
                                else Routes.routeMap(isDriverMode = false)
                            )
                        },
                        onLocationSelected = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.ROUTE_MAP,
                    arguments = listOf(navArgument("mode") { type = NavType.StringType })
                ) { entry ->
                    val mode = entry.arguments?.getString("mode") ?: "customer"
                    val isDriverMode = mode == "driver"
                    val isExtraStop = mode.startsWith("extra_")
                    val extraStopIsLoading = mode == "extra_loading"
                    RouteMapScreen(
                        isDriverMode = isDriverMode,
                        isExtraStop = isExtraStop,
                        extraStopIsLoading = extraStopIsLoading,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenLocationPicker = { isLoading ->
                            navController.navigate(
                                if (isExtraStop) Routes.locationPicker(extraStopIsLoading, isExtraStop = true)
                                else Routes.locationPicker(isLoading)
                            )
                        },
                        onConfirmRoute = {
                            if (isExtraStop) {
                                // Return past both RouteMapScreen and LocationPickerScreen to the booking screen
                                val poppedToHome = navController.popBackStack(Routes.CUSTOMER_HOME, inclusive = false)
                                if (!poppedToHome) navController.popBackStack()
                            } else {
                                val dest = viewModel.session.value.destCity.takeIf { it.isNotBlank() }
                                navController.navigate(Routes.explorer(dest)) {
                                    popUpTo(Routes.CUSTOMER_HOME)
                                }
                            }
                        }
                    )
                }

                composable(
                    route = Routes.ROUTE_EXPLORER,
                    arguments = listOf(navArgument("dest") { nullable = true; defaultValue = null; type = NavType.StringType })
                ) { entry ->
                    val dest = entry.arguments?.getString("dest")
                    RoutePriceExplorerScreen(
                        initialDestCity = dest,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenLocationPicker = { isLoading ->
                            navController.navigate(Routes.locationPicker(isLoading))
                        },
                        onBookingCreated = {
                            navController.navigate(Routes.CUSTOMER_TRIPS) {
                                popUpTo(Routes.CUSTOMER_HOME)
                            }
                        },
                        cloudRepository = if (firebaseUser != null) cloudRepository else null,
                        ftlRateRepository = if (firebaseUser != null) ftlRateRepository else null
                    )
                }

                composable(Routes.CUSTOMER_TRIPS) {
                    CustomerTripsScreen(
                        viewModel = viewModel,
                        onBookNew = { navController.navigate(Routes.explorer(null)) }
                    )
                }

                composable(Routes.AI_HUB) {
                    val fbUid = firebaseUser?.uid
                    if (fbUid != null) {
                        AiHubScreen(
                            userId = fbUid,
                            cloudRepository = cloudRepository,
                            aiRepository = aiRepository
                        )
                    } else {
                        AiCloudConnectCard(
                            onConnected = onRefreshFirebaseUser
                        )
                    }
                }

                composable(Routes.CUSTOMER_PAYMENT) {
                    CustomerPaymentScreen(viewModel = viewModel)
                }

                composable(Routes.CUSTOMER_HELP) {
                    CustomerHelpScreen()
                }

                composable(Routes.CUSTOMER_PROFILE) {
                    CustomerProfileScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenWallet = {
                            navController.navigate(Routes.CUSTOMER_PAYMENT) {
                                popUpTo(Routes.CUSTOMER_HOME)
                            }
                        },
                        onOpenHelp = {
                            navController.navigate(Routes.CUSTOMER_HELP) {
                                popUpTo(Routes.CUSTOMER_HOME)
                            }
                        },
                        onOpenLiveTrips = { navController.navigate(Routes.LIVE_TRIPS) },
                        onLogout = performFullSignOut
                    )
                }

                composable(Routes.ADMIN_PANEL) {
                    AdminPanelScreen(
                        viewModel = viewModel,
                        onLogout = performFullSignOut,
                        onOpenLiveTrips = { navController.navigate(Routes.LIVE_TRIPS) },
                        ftlRateRepository = if (firebaseUser != null) ftlRateRepository else null
                    )
                }

                composable(Routes.SELLER_DASHBOARD) {
                    SellerDashboardScreen(
                        viewModel = viewModel,
                        onOpenLiveTrips = { navController.navigate(Routes.LIVE_TRIPS) },
                        onLogout = performFullSignOut
                    )
                }

                composable(Routes.LIVE_TRIPS) {
                    LiveTripsScreen(
                        resolveRole = { uid -> ftlRateRepository.resolveEffectiveRole(uid) },
                        onBack = { navController.popBackStack() },
                        quotes = { com.example.dispatch.CloudQuotes(ftlRateRepository) }
                    )
                }
            }
        }
    }
}
