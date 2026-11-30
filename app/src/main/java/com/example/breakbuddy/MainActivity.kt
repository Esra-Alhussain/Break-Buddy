package com.example.breakbuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.example.breakbuddy.ai.MochiTalk
import com.example.breakbuddy.data.SettingsRepository
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.ui.BreakBuddyApp
import com.example.breakbuddy.ui.onboarding.OnboardingScreen
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = SettingsRepository(this)
        setContent {
            BreakBuddyTheme {
                val scope = rememberCoroutineScope()
                // null = still reading the saved settings (takes a split second)
                val settings by repository.settings.collectAsState(initial = null)
                val save: (UserSettings) -> Unit = { scope.launch { repository.save(it) } }

                val current = settings
                when {
                    current == null ->
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    !current.onboardingDone -> OnboardingScreen(start = current, onFinish = {
                        MochiTalk.markFirstOpen() // Mochi introduces itself on Home
                        save(it)
                    })
                    // Already onboarded before the Care Wheel existed: show just the setup once.
                    !current.careSetupDone -> OnboardingScreen(start = current, setupOnly = true, onFinish = save)
                    else -> BreakBuddyApp(settings = current, onSettingsChange = save)
                }
            }
        }
    }
}
