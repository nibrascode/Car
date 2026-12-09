package com.nibrascode.araba.core.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reports whether this build contains a Firebase configuration (google-services.json).
 * Without it, sign-in, cloud sync, shared garages and AI are shown as "not configured"
 * while all local features keep working.
 */
@Singleton
class FirebaseAvailability @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  val isConfigured: Boolean by lazy { isFirebaseConfigured(context) }
}

fun isFirebaseConfigured(context: Context): Boolean = try {
  FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
} catch (e: Exception) {
  Log.w("Firebase", "Firebase is not configured: ${e.message}")
  false
}

/** Thrown when a cloud/AI feature is used in a build without Firebase configuration. */
class FirebaseNotConfiguredException(message: String) : IllegalStateException(message)
