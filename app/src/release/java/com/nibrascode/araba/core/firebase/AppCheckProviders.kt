package com.nibrascode.araba.core.firebase

import android.content.Context
import android.content.Intent
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** Release builds attest with Play Integrity (requires the app to be installed from Google Play). */
@Suppress("UNUSED_PARAMETER")
internal fun appCheckProviderFactory(context: Context, intent: Intent?): AppCheckProviderFactory =
  PlayIntegrityAppCheckProviderFactory.getInstance()
