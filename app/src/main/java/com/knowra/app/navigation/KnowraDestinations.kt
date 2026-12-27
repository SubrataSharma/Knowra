package com.knowra.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector

/** The main screens, in menu order. The first one opens when the app starts. */
enum class KnowraDestination(val route: String, val label: String, val icon: ImageVector) {
    ASK_KNOWRA(route = "ask_knowra", label = "Ask Knowra", icon = Icons.Outlined.AutoAwesome),
    BRIEFING(route = "briefing", label = "Daily Briefing", icon = Icons.Outlined.Newspaper),
    EXPLORE(route = "explore", label = "Explore", icon = Icons.Outlined.Explore),
    LIBRARY(route = "library", label = "Library", icon = Icons.Outlined.Bookmarks),
    PROFILE(route = "profile", label = "Profile", icon = Icons.Outlined.Person)
}
