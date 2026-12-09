package com.nibrascode.araba.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck

private const val TAG = "AppCheckInit"

/**
 * Installs the Firebase App Check provider (debug provider in debug builds, Play Integrity in
 * release builds). Does nothing when the build has no Firebase configuration.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
  if (!isFirebaseConfigured(context)) {
    Log.i(TAG, "Firebase not configured (no google-services.json); cloud and AI features disabled.")
    return
  }
  try {
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory(context, intent))
  } catch (e: Exception) {
    Log.e(TAG, "Failed to initialize Firebase App Check", e)
  }
}
