package com.mediafetch.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.mediafetch.app.R

enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null,
    @DrawableRes val drawableRes: Int? = null
) {
    Home("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    Library("library", "Library", drawableRes = R.drawable.ic_download),
    Settings("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings);

    companion object {
        val items: List<BottomTab>
            get() = entries
    }
}
