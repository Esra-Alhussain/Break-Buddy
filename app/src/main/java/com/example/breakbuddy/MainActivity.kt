package com.example.breakbuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.breakbuddy.data.SettingsRepository
import com.example.breakbuddy.data.UserSettings
import com.example.breakbuddy.ui.BreakBuddyApp
import com.example.breakbuddy.ui.onboarding.OnboardingScreen
import kotlinx.coroutines.launch
import com.example.breakbuddy.ui.theme.AccentOrange
import com.example.breakbuddy.ui.theme.BreakBuddyTheme
import com.example.breakbuddy.ui.theme.PeachSoft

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
                    !current.onboardingDone -> OnboardingScreen(onFinish = save)
                    else -> BreakBuddyApp(settings = current, onSettingsChange = save)
                }
            }
        }
    }
}

/**
 * TEMPORARY test screen (build step 1).
 * The slider sets Mochi's energy (100 = awake, 0 = asleep).
 * The animation is not played: we jump to a frame with progress = 1 - energy / 100.
 * This screen will be replaced by the real Home screen in step 5.
 */
@Composable
fun MochiLottieTest(modifier: Modifier = Modifier) {
    var energy by remember { mutableFloatStateOf(100f) }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.buddy))

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LottieAnimation(
            composition = composition,
            progress = { 1f - energy / 100f },
            modifier = Modifier.size(280.dp)
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Mochi's energy: ${energy.toInt()}%",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(12.dp))
        Slider(
            value = energy,
            onValueChange = { energy = it },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = AccentOrange,
                activeTrackColor = AccentOrange,
                inactiveTrackColor = PeachSoft
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MochiLottieTestPreview() {
    BreakBuddyTheme {
        MochiLottieTest()
    }
}
