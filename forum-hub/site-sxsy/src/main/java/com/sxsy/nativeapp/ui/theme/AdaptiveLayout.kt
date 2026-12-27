package com.sxsy.nativeapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class AdaptiveWindowInfo(
    val widthDp: Int,
    val heightDp: Int,
    val isExpanded: Boolean,
    val isUltraWide: Boolean,
    val feedColumns: Int,
    val boardColumns: Int,
    val horizontalPadding: Dp,
    val gridSpacing: Dp
)

@Composable
fun rememberAdaptiveWindowInfo(): AdaptiveWindowInfo {
    val config = LocalConfiguration.current
    val w = config.screenWidthDp
    val h = config.screenHeightDp
    return remember(w, h) {
        val expanded = w >= 600
        val ultra = w >= 960
        AdaptiveWindowInfo(
            widthDp = w,
            heightDp = h,
            isExpanded = expanded,
            isUltraWide = ultra,
            feedColumns = when {
                ultra -> 3
                expanded -> 2
                else -> 1
            },
            boardColumns = when {
                ultra -> 4
                expanded -> 3
                else -> 2
            },
            horizontalPadding = if (expanded) 12.dp else 10.dp,
            gridSpacing = if (expanded) 10.dp else 8.dp
        )
    }
}
