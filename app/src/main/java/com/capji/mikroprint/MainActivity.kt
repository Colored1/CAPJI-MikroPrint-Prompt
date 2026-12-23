package com.capji.mikroprint

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.capji.mikroprint.presentation.dashboard.DashboardScreen
import com.capji.mikroprint.presentation.dashboard.DashboardViewModel
import com.capji.mikroprint.presentation.theme.MikroPrintTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DashboardViewModel by viewModels {
        DashboardViewModel.factory((application as MikroPrintApp).routerRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MikroPrintTheme {
                DashboardScreen(viewModel)
            }
        }
    }
}
