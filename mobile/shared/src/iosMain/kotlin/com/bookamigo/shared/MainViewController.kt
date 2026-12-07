package com.bookamigo.shared

import androidx.compose.ui.window.ComposeUIViewController
import com.bookamigo.shared.platform.platformName
import com.bookamigo.shared.ui.BookAmigoApp

fun MainViewController() = ComposeUIViewController {
    BookAmigoApp(platform = platformName())
}
