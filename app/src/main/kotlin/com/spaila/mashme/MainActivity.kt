package com.spaila.mashme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spaila.mashme.core.util.PermissionHelper
import com.spaila.mashme.presentation.navigation.MashmeNavHost
import com.spaila.mashme.presentation.theme.MashmeTheme
import com.spaila.mashme.presentation.viewmodel.MashmeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as MashmeApplication

        setContent {
            val viewModel: MashmeViewModel = viewModel(
                factory = MashmeViewModel.Factory(
                    transport = app.transport,
                    repository = app.repository,
                    identityProvider = app.identityProvider
                )
            )

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.updatePermissionState(PermissionHelper.hasAllNearbyPermissions(this))
            }

            LaunchedEffect(Unit) {
                viewModel.updatePermissionState(PermissionHelper.hasAllNearbyPermissions(this@MainActivity))
            }

            MashmeTheme {
                MashmeNavHost(
                    viewModel = viewModel,
                    onRequestPermissions = {
                        val missing = PermissionHelper.missingNearbyPermissions(this@MainActivity)
                        if (missing.isNotEmpty()) {
                            permissionLauncher.launch(missing.toTypedArray())
                        } else {
                            viewModel.updatePermissionState(true)
                        }
                    }
                )
            }
        }
    }
}
