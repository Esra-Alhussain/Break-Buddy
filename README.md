# Focus Buddy 🐾

**Focus Buddy** is an Android app (Kotlin + Jetpack Compose) that helps you work on what matters
without burning out. Your buddy **Mochi the red panda** shares your energy: it drains while you
focus, and breaks ("bamboo leaves") refill it. A hybrid AI, running on your phone first and in
the cloud as a backup, suggests personal break quests and lets Mochi talk to you.

Built for Google's **BuildHybridAI** hackathon.

## What it does

- **Plans your day.** Pick what you focus on and how long, and Mochi turns it into focus rounds
  and breaks on a bamboo track. After a few short breaks comes a long one.
- **Shares its energy with you.** During focus, Mochi gets sleepier and the battery drains. Short
  breaks refill it to 100 → 85 → 70%, and a long break fills it back to 100%. Skipping a break
  leaves the energy where it is.
- **Flip to rest.** A break starts when you lay the phone face down (motion + proximity sensors)
  and pauses when you lift it. Sound and vibration tell you when it's over.
- **Break ideas.** At break time Mochi announces the break, and you mark what you do: your own
  recharge ideas, or "Just rest". Every kind of break counts.
- **AI break quests.** One short, gentle, screen-free suggestion based on your focus, your
  recharge ideas, the time of day and how long you've worked.
- **Mochi talks.** It reacts to app open, Start, Pause (with your progress), Resume, the last 5
  minutes, break start and end, your picks and day complete. Lines appear in a speech bubble with
  a voice, and Mochi's mouth moves with it. It also breathes, blinks, hops and gets sparkly near
  your goal.
- **Keeps counting in the background.** A foreground service with a notification. The focus timer
  pauses when the screen turns off, and after 10+ minutes away Mochi asks "Still working?".
- **Stats.** Breaks today, your day streak, a weekly chart and what you did on breaks.
- **Day complete.** A happy summary: "4h focused · 9 breaks · all bamboo eaten 🎋".

## How the hybrid AI works

All AI goes through **Firebase AI Logic** with hybrid inference
(`firebase-ai` + `firebase-ai-ondevice`), see `ai/MochiAi.kt`:

```
InferenceMode.PREFER_ON_DEVICE
   ├─ Gemini Nano on the phone   (private, works offline, free)  → chip "AI: on device"
   └─ cloud Gemini (fallback)     (when the phone can't run it)   → chip "AI: cloud"
            └─ if both fail → built-in texts (ai/BuiltInText.kt)  → chip "Built-in idea"
```

- **Break quests:** the input is your focus type (or your own typed text), your recharge ideas,
  minutes focused, time of day and short/long break. The output is one or two short sentences,
  gentle, off-screen, with no medical claims.
- **Mochi's lines:** the event plus your progress ("halfway there"), at most 60 characters. Mochi
  avoids repeating its last 6 lines.
- **Where it ran** is shown on the quest card (`AI: on device` / `AI: cloud` / `Built-in idea`).
- At app start, if the phone supports Gemini Nano but hasn't downloaded it, the download starts.
- **Firebase App Check** protects the AI calls: the debug provider in debug builds, Play Integrity
  in release builds.
- **Voice:** built-in lines play natural recordings shipped in `app/src/main/assets/voice/`. All
  other lines use the phone's text-to-speech with the best Google voice installed.

## How to run

1. Install **Android Studio** (recent version) and clone this repository.
2. **Firebase** (needed for AI; without it the app still works with built-in texts):
   1. Create a Firebase project and add an Android app with package `com.example.breakbuddy`.
   2. Download `google-services.json` into `app/`. It is in `.gitignore`, so never commit it.
   3. In the console, enable **Firebase AI Logic** (Gemini Developer API).
   4. Enable **App Check**. Run the debug build once, copy the debug token from Logcat
      (`DebugAppCheckProvider`), and add it under *App Check → Apps → Manage debug tokens*.
3. Connect an Android phone (Android 8.0+, USB or wireless debugging) and press **Run**, or:
   ```
   ./gradlew :app:installDebug
   ```
4. Run the unit tests (session rules, energy, day plan, break log, AI text cleanup):
   ```
   ./gradlew :app:testDebugUnitTest
   ```

**Testing tip (debug builds only):** long-press the timer to jump to its last 5 seconds.

## Project layout

```
app/src/main/java/com/example/breakbuddy/
├─ session/   the brain: day plan, energy rules, session states (unit tested)
├─ timer/     background service, notifications, flip detection, shared session controller
├─ ai/        hybrid AI (MochiAi), Mochi's reactions (MochiTalk), voice, built-in texts
├─ data/      settings + break log (DataStore)
└─ ui/        Compose screens: onboarding, home (ready/focus/break/day complete), stats, settings
```

Mochi's animation is a Lottie file (`res/raw/buddy.json`, awake → asleep). The app never plays it:
it picks the frame that matches Mochi's energy and adds breathing, blinking and the mouth moves in code.

*Mochi's rhythm is a gentle guide, not a medical rule.*

## License

Apache License 2.0. See [LICENSE](LICENSE).
