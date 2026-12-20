package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.ChispaApp
import com.example.ui.theme.ChispaTheme
import com.example.ui.viewmodel.ChispaViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ChispaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChispaTheme {
                ChispaApp(viewModel = viewModel)
            }
        }
    }
}
