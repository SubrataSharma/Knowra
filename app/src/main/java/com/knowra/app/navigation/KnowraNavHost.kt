package com.knowra.app.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.knowra.core.firebase.auth.AuthUser
import com.knowra.feature.chat.presentation.AskKnowraScreen
import com.knowra.feature.home.presentation.HomeScreen
import com.knowra.feature.home.presentation.HomeViewModel
import com.knowra.feature.library.presentation.LibraryScreen
import com.knowra.feature.profile.presentation.ProfileScreen
import com.knowra.feature.profile.presentation.ProfileViewModel
import com.knowra.feature.research.presentation.ExploreScreen

private const val ASK_ABOUT_ROUTE = "ask_about"

@Composable
fun KnowraNavHost(
    navController: NavHostController,
    currentUser: AuthUser?,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    homeViewModel: HomeViewModel? = null,
    profileViewModel: ProfileViewModel? = null,
    startDestination: KnowraDestination = KnowraDestination.ASK_KNOWRA,
    modifier: Modifier = Modifier
) {
    // Opens a chat above the current screen, so Back returns to where the question came from.
    val askAbout: (String) -> Unit = { prompt -> navController.navigate("$ASK_ABOUT_ROUTE?prompt=${Uri.encode(prompt)}") }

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
            route = "$ASK_ABOUT_ROUTE?prompt={prompt}",
            arguments = listOf(navArgument("prompt") { type = NavType.StringType })
        ) { backStackEntry ->
            AskKnowraScreen(
                initialPrompt = backStackEntry.arguments?.getString("prompt"),
                userName = currentUser?.displayName
            )
        }

        composable(route = KnowraDestination.BRIEFING.route) {
            HomeScreen(onNavigateToAskKnowra = askAbout, viewModel = homeViewModel)
        }

        composable(route = KnowraDestination.EXPLORE.route) {
            ExploreScreen(onNavigateToAskKnowraWithTopic = askAbout)
        }

        composable(route = KnowraDestination.LIBRARY.route) {
            LibraryScreen(onNavigateToConversation = { convId -> askAbout("Continue conversation $convId") })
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
