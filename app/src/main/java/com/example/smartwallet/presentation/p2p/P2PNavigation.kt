package com.example.smartwallet.presentation.p2p

import androidx.compose.runtime.Composable

@Composable
fun P2PNavigation(onBack: () -> Unit, initialTab: Int = 0) {
    P2PHomeScreen(onBack = onBack, initialTab = initialTab)
}
