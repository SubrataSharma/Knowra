package com.knowra.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.knowra.core.designsystem.theme.KnowraAccentBrush

/** Menu on the left, the Knowra name or the screen's title in the middle, the profile on the right. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowraMainTopBar(
    currentDestination: KnowraDestination,
    onOpenMenu: () -> Unit,
    onOpenProfile: () -> Unit
) {
    CenterAlignedTopAppBar(
        title = {
            if (currentDestination == KnowraDestination.ASK_KNOWRA) KnowraName()
            else Text(currentDestination.label, style = MaterialTheme.typography.titleLarge)
        },
        navigationIcon = {
            IconButton(onClick = onOpenMenu) {
                Icon(Icons.Default.Menu, contentDescription = "Open menu")
            }
        },
        actions = {
            val isOnProfile = currentDestination == KnowraDestination.PROFILE
            IconButton(onClick = onOpenProfile) {
                Icon(
                    imageVector = KnowraDestination.PROFILE.icon,
                    contentDescription = KnowraDestination.PROFILE.label,
                    tint = if (isOnProfile) Color.White else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .then(
                            if (isOnProfile) Modifier.background(KnowraAccentBrush, CircleShape)
                            else Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                        )
                        .padding(7.dp)
                        .size(20.dp)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun KnowraMenu(
    currentDestination: KnowraDestination,
    onNavigateToDestination: (KnowraDestination) -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.width(290.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        KnowraName(Modifier.padding(horizontal = 28.dp, vertical = 24.dp))
        // The profile has its own button in the top bar.
        (KnowraDestination.entries - KnowraDestination.PROFILE).forEach { destination ->
            NavigationDrawerItem(
                label = { Text(destination.label, style = MaterialTheme.typography.bodyLarge) },
                icon = { Icon(destination.icon, contentDescription = null) },
                selected = destination == currentDestination,
                onClick = { onNavigateToDestination(destination) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedContainerColor = Color.Transparent
                ),
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun KnowraName(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Knowra", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}
