package com.aethertune.optimizer.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aethertune.optimizer.ui.theme.AetherTuneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }
        setContent {
            val vm: OptimizerViewModel = viewModel()
            LaunchedEffect(Unit) { vm.ensureService() }
            AetherTuneTheme {
                AetherTuneNav(vm)
            }
        }
    }
}
