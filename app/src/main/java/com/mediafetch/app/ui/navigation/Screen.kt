package com.mediafetch.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : BottomTab("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home)
    data object Library : BottomTab("library", "Library", Icons.Rounded.Download, Icons.Outlined.Download)
    data object Settings : BottomTab("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)

    companion object {
        val items = listOf(Home, Library, Settings)
    }
}
