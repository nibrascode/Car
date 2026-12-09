package com.nibrascode.araba

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import com.nibrascode.araba.core.firebase.configureAppCheck
import com.nibrascode.araba.ui.CarCareApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

  private val launchRouteState = mutableStateOf<String?>(null)
  private val launchRouteTriggerState = mutableLongStateOf(0L)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    consumeLaunchIntent(intent)
    setContent {
      CarCareApp(
        launchRoute = launchRouteState.value,
        launchRouteTrigger = launchRouteTriggerState.longValue,
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeLaunchIntent(intent)
  }

  private fun consumeLaunchIntent(intent: Intent?) {
    val route = intent?.getStringExtra("open_route")
    if (!route.isNullOrBlank()) {
      launchRouteState.value = route
      launchRouteTriggerState.longValue = System.nanoTime()
    }
  }
}
