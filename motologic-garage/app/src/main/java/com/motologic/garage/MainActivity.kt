package com.motologic.garage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.motologic.garage.ui.navigation.GarageRootNavHost
import com.motologic.garage.ui.theme.MotoLogicGarageTheme
import com.motologic.garage.ui.viewmodel.AuthViewModel
import com.motologic.garage.ui.viewmodel.GarageViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MotoLogicGarageTheme {
                val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
                val garageViewModel: GarageViewModel = viewModel(
                    factory = GarageViewModel.provideFactory(applicationContext),
                )

                GarageRootNavHost(
                    authViewModel = authViewModel,
                    garageViewModel = garageViewModel,
                )
            }
        }
    }
}
