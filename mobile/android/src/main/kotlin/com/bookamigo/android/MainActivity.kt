package com.bookamigo.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.bookamigo.shared.platform.platformName
import com.bookamigo.shared.ui.BookAmigoApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BookAmigoApp(platform = platformName())
        }
    }
}
