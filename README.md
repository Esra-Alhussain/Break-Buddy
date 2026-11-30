# Focus Buddy 🐾

**Focus Buddy** is an Android app (Kotlin + Jetpack Compose) that helps you work on what matters
without burning out. Your buddy **Mochi the red panda** shares your energy: it drains while you
focus, and breaks ("bamboo leaves") refill it. A hybrid AI, running on your phone first and in
the cloud as a backup, plans your breaks as small care moments on your **Care Wheel** (for you,
your people, your home and your pets) and lets Mochi talk to you.

Built for Google's **BuildHybridAI** hackathon.

## What it does

- **Care Wheel.** Breaks become small care moments. Your wheel has four petals: **Me** (always
  on, because you matter too), **My people**, **My home** and **My pets**. Pick missions for each
  area (4 suggestions each, such as Drink water · 1 min, Call family · 10 min, Fresh water ·
  1 min · every 1 h) or add your own. Mochi's AI sorts what you type into the right area.
- **Mochi plans your day.** Your goal ÷ focus length = your breaks (a long break every N rounds).
  The AI places one mission in each break: a Me mission at least every 2 breaks, repeating missions
  spread out, and long missions on long breaks.
- **Today.** Your Care Wheel, "4h focus · 9 breaks · 3 long" and a timeline of focus bars and break
  cards in petal colors. Drag ≡ to reorder; the next break glows, and done breaks get a ✓. While you
  focus, a small card says what's next: "Next: Feed · in 12 min".
- **Shares its energy with you.** During focus, Mochi gets sleepier and the battery drains. Short
  breaks refill it to 100 → 85 → 70%, and a long break fills it back to 100%. Skipping a break
  leaves the energy where it is.
- **Flip to rest.** The break shows its mission with **Done ✓** and **Swap**. The countdown starts
  when you lay the phone face down and pauses when you lift it.
- **Mission done.** The petal fills, confetti falls, and Mochi says (out loud) "Your body thanks
  you 🌿", "You took care of someone you love 💛", "Your home feels lighter ✨" or "Your pet is
  happy 🐾".
- **Mochi talks.** It reacts to Start, Pause (with your progress), the last 5 minutes, break start
  and end, and day complete. Lines appear in a speech bubble with a voice, and Mochi breathes,
  blinks and gets sleepy with you.
- **Keeps counting in the background.** A foreground service with a notification. The focus timer
  pauses when the screen turns off, and after 10+ minutes away Mochi asks "Still working?".
- **Stats and Day complete.** Day streak, breaks per day, this week's Care Wheels and care moments
  per area. At the end of the day the wheel is fully bloomed.

## How the hybrid AI works

All AI goes through **Firebase AI Logic** with hybrid inference
(`firebase-ai` + `firebase-ai-ondevice`), see `ai/MochiAi.kt`:

```
InferenceMode.PREFER_ON_DEVICE
   ├─ Gemini Nano on the phone   (private, works offline, free)  → chip "AI: on device"
   └─ cloud Gemini (fallback)     (when the phone can't run it)   → chip "AI: cloud"
            └─ if both fail → built-in rules and texts             → chip "Built-in idea"
```

The AI does three jobs:

1. **Plans the day** (`MochiAi.planDay`). It sends your missions and the day's break slots and
   asks for a tiny structured answer, `B1=M2, B2=M5, …`. That small format fits the on-device model's
   short output limit. The app then **checks the answer against the rules** (`session/CarePlan.kt`):
   a mission too long for its break, two breaks in a row without a Me mission, or an unknown id is
   fixed by the built-in planner. If the AI fails completely, the built-in planner makes the whole plan.
   *The AI suggests, the code verifies.*
2. **Sorts your own missions** (`MochiAi.sortMission`). "Walk the dog" → My pets, with a keyword
   fallback (`CareSorter`).
3. **Mochi's lines**, made for the moment and your progress, with no repeats of the last 6 lines.

- **Where it ran** is shown as a chip (`AI: on device` / `AI: cloud` / `Built-in idea`).
- At app start, if the phone supports Gemini Nano but hasn't downloaded it, the download starts.
- **Firebase App Check** protects the AI calls: the debug provider in debug builds, Play Integrity
  in release builds.
- **Voice:** built-in lines play natural recordings shipped in `app/src/main/assets/voice/`. All
  other lines use the phone's text-to-speech.

## Try it

Download the APK from the [latest release](https://github.com/Esra-Alhussain/Break-Buddy/releases/latest)
and install it on an Android 8.0+ phone (allow "install unknown apps"). No setup is needed: without
Gemini Nano the app uses cloud Gemini, and without any AI it still works with built-in rules.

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
4. Run the unit tests (session rules, energy, day plan, Care Wheel planner, break log, AI text cleanup):
   ```
   ./gradlew :app:testDebugUnitTest
   ```

**Testing tip (debug builds only):** long-press the timer to jump to its last 5 seconds.

## Project layout

```
app/src/main/java/com/example/breakbuddy/
├─ session/   the brain: day plan, energy rules, session states, Care Wheel planner (unit tested)
├─ timer/     background service, notifications, flip detection, shared session controller
├─ ai/        hybrid AI (MochiAi), Mochi's reactions (MochiTalk), voice, built-in texts
├─ data/      settings, care areas + missions, today's plan, break log (DataStore)
└─ ui/        Compose screens: onboarding + Care Wheel setup, Today, focus, break, mission done, day complete, stats, settings
```

Mochi's animation is a Lottie file (`res/raw/buddy.json`, awake → asleep). The app never plays it:
it picks the frame that matches Mochi's energy and adds breathing, blinking and the mouth moves in code.

*Mochi's rhythm is a gentle guide, not a medical rule.*

## License

Apache License 2.0. See [LICENSE](LICENSE).
