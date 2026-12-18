package com.knowra.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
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
import com.knowra.feature.library.presentation.LibraryScreen
import com.knowra.feature.profile.presentation.ProfileScreen
import com.knowra.feature.research.presentation.ExploreScreen

@Composable
fun KnowraNavHost(
    navController: NavHostController,
    currentUser: AuthUser? = null,
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = KnowraDestination.HOME.route,
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(220)) },
        popEnterTransition = { fadeIn(animationSpec = tween(220)) },
        popExitTransition = { fadeOut(animationSpec = tween(220)) },
        modifier = modifier.fillMaxSize()
    ) {
        composable(route = KnowraDestination.HOME.route) {
            HomeScreen(
                onNavigateToAskKnowra = { prompt ->
                    if (prompt != null) {
                        navController.navigate("${KnowraDestination.ASK_KNOWRA.route}?initialPrompt=$prompt")
                    } else {
                        navController.navigate(KnowraDestination.ASK_KNOWRA.route)
                    }
                },
                onNavigateToTopic = { topicId ->
                    navController.navigate("${KnowraDestination.ASK_KNOWRA.route}?initialPrompt=Explain topic $topicId")
                }
            )
        }

        composable(route = KnowraDestination.EXPLORE.route) {
            ExploreScreen(
                onNavigateToAskKnowraWithTopic = { topicName ->
                    navController.navigate("${KnowraDestination.ASK_KNOWRA.route}?initialPrompt=Research on $topicName")
                }
            )
        }

        composable(
            route = "${KnowraDestination.ASK_KNOWRA.route}?initialPrompt={initialPrompt}",
            arguments = listOf(
                navArgument("initialPrompt") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val prompt = backStackEntry.arguments?.getString("initialPrompt")
            AskKnowraScreen(initialPrompt = prompt)
        }

        composable(route = KnowraDestination.LIBRARY.route) {
            LibraryScreen(
                onNavigateToConversation = { convId ->
                    navController.navigate("${KnowraDestination.ASK_KNOWRA.route}?initialPrompt=Continue conversation $convId")
                }
            )
        }

        composable(route = KnowraDestination.PROFILE.route) {
            ProfileScreen(
                currentUser = currentUser,
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount
            )
        }
    }
}
