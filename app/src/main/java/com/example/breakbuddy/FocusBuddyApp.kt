package com.example.breakbuddy

import android.app.Application
import com.example.breakbuddy.ai.MochiAi
import com.google.firebase.Firebase
import com.google.firebase.initialize

/**
 * Runs once when the app process starts (before any screen).
 * Sets up Firebase, App Check, and starts getting the on-device AI model ready.
 */
class FocusBuddyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        // Debug builds: debug provider (prints a token to Logcat). Release builds: Play Integrity.
        // The two versions of AppCheckSetup live in src/debug and src/release.
        AppCheckSetup.install()
        MochiAi.prepareOnDeviceModel()
    }
}
