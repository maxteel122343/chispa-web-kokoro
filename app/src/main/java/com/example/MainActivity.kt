package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.ChispaApp
import com.example.ui.state.ChispaViewModel
import com.example.ui.theme.ChispaTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ChispaApplication
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val viewModel: ChispaViewModel = viewModel(factory = ChispaViewModel.Factory(app))
            ChispaTheme {
                ChispaApp(
                    viewModel = viewModel,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                )
            }
        }
    }
}
