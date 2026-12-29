package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable

@Composable
expect fun PlatformIntroVideoOverlay(
    videoUri: String,
    onFinished: () -> Unit,
)
