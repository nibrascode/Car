package com.nibrascode.araba.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

/**
 * Debug builds use the App Check debug provider. Register the debug token printed in logcat
 * (or pass one with `adb shell am start ... --es FIREBASE_APPCHECK_DEBUG_TOKEN <token>`) in the
 * Firebase console under App Check > Manage debug tokens.
 */
internal fun appCheckProviderFactory(context: Context, intent: Intent?): AppCheckProviderFactory {
  val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
  if (!debugToken.isNullOrEmpty()) {
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    context.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
      .edit()
      .putString(DEBUG_SECRET_KEY, debugToken)
      .apply()
    Log.d("AppCheckInit", "App Check debug secret configured from intent.")
  }
  return DebugAppCheckProviderFactory.getInstance()
}
