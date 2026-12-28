package com.knowra.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.knowra.app.navigation.KnowraDestination
import com.knowra.app.navigation.KnowraMainTopBar
import com.knowra.app.navigation.KnowraMenu
import com.knowra.app.navigation.KnowraNavHost
import com.knowra.app.navigation.openAskKnowra
import com.knowra.app.reminder.BriefingReminder
import com.knowra.core.common.auth.AuthState
import com.knowra.core.common.auth.AuthUser
import com.knowra.core.designsystem.components.KnowraMicButton
import com.knowra.core.designsystem.theme.KnowraAccentBrush
import com.knowra.core.designsystem.theme.KnowraBackgroundBrush
import com.knowra.core.designsystem.theme.KnowraTheme
import com.knowra.feature.auth.presentation.AuthViewModel
import com.knowra.feature.auth.presentation.LoginScreen
import com.knowra.feature.auth.presentation.RegistrationScreen
import com.knowra.feature.chat.presentation.AskStart
import com.knowra.feature.home.presentation.HomeViewModel
import com.knowra.feature.library.presentation.LibraryViewModel
import com.knowra.feature.profile.presentation.ProfileViewModel
import com.knowra.feature.research.presentation.ExploreViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** What to do first, if a notification opened the app. */
    private val firstAction = MutableStateFlow<AskStart?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After a rotation the intent is still the old one.
        if (savedInstanceState == null) readIntent(intent)
        // Knowra is always dark, so the status and navigation bar icons are always light.
        val barStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)

        setContent {
            KnowraTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(KnowraBackgroundBrush),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    val authViewModel: AuthViewModel = hiltViewModel()
                    val authState by authViewModel.authState.collectAsStateWithLifecycle()

                    when (val state = authState) {
                        is AuthState.Initializing -> {
                            AuthLoadingSplash()
                        }
                        is AuthState.Unauthenticated -> {
                            AuthNavHost(viewModel = authViewModel)
                        }
                        is AuthState.Authenticating -> {
                            AuthLoadingSplash()
                        }
                        is AuthState.Authenticated -> SignedInApp(state.user, authViewModel)
                        is AuthState.Anonymous -> SignedInApp(state.user, authViewModel)
                        is AuthState.AuthenticationError -> {
                            AuthNavHost(viewModel = authViewModel)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent) {
        if (intent.getBooleanExtra(BriefingReminder.EXTRA_PLAY_BRIEFING, false)) firstAction.value = AskStart.PlayBriefing
    }

    @Composable
    private fun SignedInApp(user: AuthUser, authViewModel: AuthViewModel) {
        KnowraMainApp(
            currentUser = user,
            homeViewModel = hiltViewModel(),
            exploreViewModel = hiltViewModel(),
            libraryViewModel = hiltViewModel(),
            profileViewModel = hiltViewModel(),
            firstAction = firstAction.collectAsStateWithLifecycle().value,
            onFirstActionDone = { firstAction.value = null },
            onSignOut = { authViewModel.signOut() },
            onDeleteAccount = { deleteAccount(authViewModel) }
        )
    }

    private fun deleteAccount(authViewModel: AuthViewModel) {
        Toast.makeText(this, "Deleting your account and data...", Toast.LENGTH_SHORT).show()
        authViewModel.deleteAccount(
            onSuccess = { Toast.makeText(applicationContext, "Account deleted", Toast.LENGTH_SHORT).show() },
            onError = { message -> Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show() }
        )
    }
}

@Composable
fun AuthLoadingSplash() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(KnowraAccentBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Knowra",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun AuthNavHost(
    viewModel: AuthViewModel,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = "login"
    ) {
        composable("login") {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { navController.navigate("register") },
                onLoginSuccess = {}
            )
        }
        composable("register") {
            RegistrationScreen(
                viewModel = viewModel,
                onNavigateToLogin = { navController.popBackStack() },
                onRegistrationSuccess = {}
            )
        }
    }
}

@Composable
fun KnowraMainApp(
    currentUser: AuthUser,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    homeViewModel: HomeViewModel? = null,
    exploreViewModel: ExploreViewModel? = null,
    libraryViewModel: LibraryViewModel? = null,
    profileViewModel: ProfileViewModel? = null,
    firstAction: AskStart? = null,
    onFirstActionDone: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
    startDestination: KnowraDestination = KnowraDestination.ASK_KNOWRA
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // A chat opened from another screen has its own route and also counts as Ask Knowra.
    val currentDestination = when (currentRoute) {
        null -> startDestination
        else -> KnowraDestination.entries.find { it.route == currentRoute } ?: KnowraDestination.ASK_KNOWRA
    }

    LaunchedEffect(firstAction) {
        if (firstAction != null) {
            navController.openAskKnowra(firstAction)
            onFirstActionDone()
        }
    }
    if (profileViewModel != null) AskForNotifications(profileViewModel)

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val navigateTo: (KnowraDestination) -> Unit = { destination ->
        scope.launch { drawerState.close() }
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id)
            launchSingleTop = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = { KnowraMenu(currentDestination, onNavigateToDestination = navigateTo) }
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                KnowraMainTopBar(
                    currentDestination = currentDestination,
                    onOpenMenu = {
                        focusManager.clearFocus()
                        scope.launch { drawerState.open() }
                    },
                    onOpenProfile = { navigateTo(KnowraDestination.PROFILE) }
                )
            },
            // Ask Knowra has its own microphone. Everywhere else, this one starts a spoken conversation.
            floatingActionButton = {
                if (currentDestination != KnowraDestination.ASK_KNOWRA) KnowraMicButton(
                    icon = Icons.Default.Mic,
                    description = "Talk to Knowra",
                    isActive = false,
                    onClick = { navController.openAskKnowra(AskStart.Listen) }
                )
            },
            floatingActionButtonPosition = FabPosition.Center
        ) { innerPadding ->
            KnowraNavHost(
                navController = navController,
                currentUser = currentUser,
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount,
                homeViewModel = homeViewModel,
                exploreViewModel = exploreViewModel,
                libraryViewModel = libraryViewModel,
                profileViewModel = profileViewModel,
                startDestination = startDestination,
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            )
        }
    }
    // Declared after the screens, so Back closes an open menu first.
    CloseMenuOnBack(drawerState)
}

/** Kept apart so that opening the menu doesn't rebuild the whole screen behind it. */
@Composable
private fun CloseMenuOnBack(drawerState: DrawerState) {
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
}

/** The reminder can be turned on by voice as well, so the permission is asked for here and not in the profile. */
@Composable
private fun AskForNotifications(profileViewModel: ProfileViewModel) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val settings by profileViewModel.settings.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (!isAllowed) {
            profileViewModel.setBriefingReminder(false)
            Toast.makeText(context, "Knowra can't remind you. Allow notifications for it in your phone's settings.", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(settings.isBriefingReminderOn) {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val isAllowed = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        if (settings.isBriefingReminderOn && !isAllowed) launcher.launch(permission)
    }
}
