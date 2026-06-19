package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.example.ui.AppViewModel
import com.example.ui.DashboardScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    
    val appViewModel = AppViewModel(application)

    lifecycleScope.launch {
      appViewModel.isHardwareKioskLocked.collectLatest { isLocked ->
        try {
          if (isLocked) {
            startLockTask()
            Log.d("MainActivity", "Aegis Sentinel hardware lockTask initiated.")
          } else {
            stopLockTask()
            Log.d("MainActivity", "Aegis Sentinel hardware lockTask released.")
          }
        } catch (e: Exception) {
          Log.e("MainActivity", "Error with LockTask: ${e.message}")
        }
      }
    }

    setContent {
      MyApplicationTheme {
        DashboardScreen(viewModel = appViewModel)
      }
    }
  }
}

