package com.example.animelog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.animelog.ui.App

/** The only activity. No lifecycle callbacks are overridden: screens use LifecycleResumeEffect. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App((application as MainApplication).graph) }
    }
}
