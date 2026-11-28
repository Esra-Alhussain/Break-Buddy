package com.example.breakbuddy

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * DEBUG builds only (this file lives in src/debug).
 * App Check proves to Firebase that AI requests come from this app.
 * The debug provider prints a secret token to Logcat ("DebugAppCheckProvider");
 * add it in Firebase console → App Check → Apps → ⋮ → Manage debug tokens.
 * Never commit that token.
 */
object AppCheckSetup {
    fun install() {
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
