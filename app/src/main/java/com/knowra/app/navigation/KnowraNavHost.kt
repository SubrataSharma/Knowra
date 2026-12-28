package com.knowra.app.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.knowra.core.firebase.auth.AuthUser
import com.knowra.feature.chat.presentation.AskKnowraScreen
import com.knowra.feature.chat.presentation.AskStart
import com.knowra.feature.home.presentation.HomeScreen
import com.knowra.feature.home.presentation.HomeViewModel
import com.knowra.feature.library.presentation.LibraryScreen
import com.knowra.feature.library.presentation.LibraryViewModel
import com.knowra.feature.profile.presentation.ProfileScreen
import com.knowra.feature.profile.presentation.ProfileViewModel
import com.knowra.feature.research.presentation.ExploreScreen
import com.knowra.feature.research.presentation.ExploreViewModel

private const val ASK_ROUTE = "ask"

/** Opens Ask Knowra above the current screen, so Back returns to where the conversation started. */
fun NavController.openAskKnowra(start: AskStart) {
    val (action, value) = when (start) {
        AskStart.Listen -> "listen" to ""
        AskStart.PlayBriefing -> "briefing" to ""
        is AskStart.Ask -> "question" to start.question
        is AskStart.ReadSaved -> "saved" to start.answerId
        is AskStart.OpenChat -> "chat" to start.conversationId
    }
    navigate("$ASK_ROUTE/$action?value=${Uri.encode(value)}")
}

private fun askStart(action: String?, value: String): AskStart = when (action) {
    "briefing" -> AskStart.PlayBriefing
    "question" -> AskStart.Ask(value)
    "saved" -> AskStart.ReadSaved(value)
    "chat" -> AskStart.OpenChat(value)
    else -> AskStart.Listen
}

@Composable
fun KnowraNavHost(
    navController: NavHostController,
    currentUser: AuthUser?,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    homeViewModel: HomeViewModel? = null,
    exploreViewModel: ExploreViewModel? = null,
    libraryViewModel: LibraryViewModel? = null,
    profileViewModel: ProfileViewModel? = null,
    startDestination: KnowraDestination = KnowraDestination.ASK_KNOWRA,
    modifier: Modifier = Modifier
) {
    val ask: (String) -> Unit = { navController.openAskKnowra(AskStart.Ask(it)) }

    NavHost(
        navController = navController,
        startDestination = startDestination.route,
        enterTransition = { fadeIn(animationSpec = tween(250)) },
        exitTransition = { fadeOut(animationSpec = tween(250)) },
        popEnterTransition = { fadeIn(animationSpec = tween(250)) },
        popExitTransition = { fadeOut(animationSpec = tween(250)) },
        modifier = modifier
    ) {
        composable(route = KnowraDestination.ASK_KNOWRA.route) {
            AskKnowraScreen(userName = currentUser?.displayName)
        }

        composable(
            route = "$ASK_ROUTE/{action}?value={value}",
            arguments = listOf(navArgument("value") { type = NavType.StringType; defaultValue = "" })
        ) { backStackEntry ->
            val arguments = backStackEntry.arguments
            AskKnowraScreen(
                start = askStart(arguments?.getString("action"), arguments?.getString("value").orEmpty()),
                userName = currentUser?.displayName
            )
        }

        composable(route = KnowraDestination.BRIEFING.route) {
            HomeScreen(
                onPlayBriefing = { navController.openAskKnowra(AskStart.PlayBriefing) },
                onAsk = ask,
                onFindTopics = { navController.navigate(KnowraDestination.EXPLORE.route) { launchSingleTop = true } },
                viewModel = homeViewModel
            )
        }

        composable(route = KnowraDestination.EXPLORE.route) {
            ExploreScreen(onAsk = ask, viewModel = exploreViewModel)
        }

        composable(route = KnowraDestination.LIBRARY.route) {
            LibraryScreen(
                onListen = { navController.openAskKnowra(AskStart.ReadSaved(it)) },
                onOpenChat = { navController.openAskKnowra(AskStart.OpenChat(it)) },
                viewModel = libraryViewModel
            )
        }

        composable(route = KnowraDestination.PROFILE.route) {
            ProfileScreen(
                currentUser = currentUser,
                viewModel = profileViewModel,
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount
            )
        }
    }
}
