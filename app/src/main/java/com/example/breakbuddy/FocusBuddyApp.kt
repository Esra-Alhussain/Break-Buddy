package com.example.breakbuddy

import android.app.Application
import android.content.pm.ApplicationInfo
import com.example.breakbuddy.ai.BuiltInText
import com.example.breakbuddy.ai.MochiAi
import com.example.breakbuddy.ai.MochiVoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
        MochiVoice.prepare(this)
        // Debug builds only: record missing natural-voice lines for the app's assets (see tools/pull_voice.sh).
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            CoroutineScope(Dispatchers.Main).launch { MochiVoice.recordMissing(this@FocusBuddyApp, BuiltInText.FIRST_RECORDINGS) }
        }
    }
}
