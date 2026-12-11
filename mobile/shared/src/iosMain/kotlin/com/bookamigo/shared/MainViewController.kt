package com.bookamigo.shared

import platform.Foundation.NSBundle
import androidx.compose.ui.window.ComposeUIViewController
import com.bookamigo.shared.platform.platformName
import com.bookamigo.shared.ui.BookAmigoApp

fun MainViewController() = ComposeUIViewController {
    val info = NSBundle.mainBundle.infoDictionary
    val apiBaseUrl = info?.get("BOOKAMIGO_API_BASE_URL") as? String
        ?: "https://api.bookamigo.in"
    val marketplaceBaseUrl = (info?.get("BOOKAMIGO_MARKETPLACE_BASE_URL") as? String)
        ?.takeIf { it.startsWith("https://") }
    BookAmigoApp(
        platform = platformName(),
        apiBaseUrl = apiBaseUrl,
        marketplaceBaseUrl = marketplaceBaseUrl,
    )
}
