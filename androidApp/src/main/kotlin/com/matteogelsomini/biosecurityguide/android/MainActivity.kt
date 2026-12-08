package com.matteogelsomini.biosecurityguide.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.matteogelsomini.biosecurityguide.App
import com.matteogelsomini.biosecurityguide.platform.Platform

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Platform.init(this)
        setContent { App() }
    }
}
