package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
actual fun PlatformIntroVideoOverlay(
    videoUri: String,
    onFinished: () -> Unit,
) {
    // On iOS, native ContentView.swift plays bookamigo_intro.mp4 via AVPlayer before ComposeView.
    LaunchedEffect(Unit) {
        onFinished()
    }
}
