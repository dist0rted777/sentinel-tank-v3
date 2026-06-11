package com.sentinel.tank

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.sentinel.tank.ui.screens.LandingScreen
import com.sentinel.tank.ui.theme.SentinelTheme
import com.sentinel.tank.viewmodel.ConnectionViewModel

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sentinel.tank.ui.screens.DiagnosticsScreen
import com.sentinel.tank.ui.screens.TestWizardScreen
import com.sentinel.tank.ui.screens.ManualControlHUDScreen
import com.sentinel.tank.ui.screens.PathPlanningScreen

class MainActivity : ComponentActivity() {

    // Retrieve ViewModel using Activity's viewModels delegate
    private val connectionViewModel: ConnectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            SentinelTheme {
                val navController = rememberNavController()
                
                NavHost(
                    navController = navController,
                    startDestination = "landing_screen"
                ) {
                    composable("landing_screen") {
                        LandingScreen(viewModel = connectionViewModel, navController = navController)
                    }
                    composable("diagnostics_screen") {
                        DiagnosticsScreen(viewModel = connectionViewModel, navController = navController)
                    }
                    composable("test_wizard_screen") {
                        TestWizardScreen(viewModel = connectionViewModel, navController = navController)
                    }
                    composable("manual_control_hud_screen") {
                        ManualControlHUDScreen(viewModel = connectionViewModel, navController = navController)
                    }
                    composable("path_planning_screen") {
                        PathPlanningScreen(viewModel = connectionViewModel, navController = navController)
                    }
                }
            }
        }
    }
}
