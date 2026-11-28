# Focus Buddy – Blueprint

App name: **Focus Buddy** (renamed from Break Buddy). Mochi the red panda stays the mascot.
Rename the app name and title texts to "Focus Buddy" (code package names can stay as they are).

Android app (Kotlin + Jetpack Compose) for Google's BuildHybridAI hackathon (deadline Nov 30, 2 p.m. PT).
Mochi, a red panda, shares your energy: it drains while you focus, and breaks ("bamboo leaves") refill it. AI suggests personal break quests.
Design reference: images in /design (Stitch). Match them.

## Screens
- Onboarding (first launch only, 4 screens):
  1. "Hi! I'm Mochi 👋" – "Let's work smart on what you want to achieve today, without burning out."
  2. "Focus drains. Breaks refill." – animation made in code: Mochi + big battery draining, a leaf floats in, battery refills; 3 labels light up in turn (Focus · Energy drains · Break refills). Caption: small leaf = short break, big leaf = long break.
  3. "Your focus" – "What are you focusing on?" chips (Work, Study, Coding, Creative project, Something else; picking "Something else" shows a short text field, max 40 characters); "How long do you want to focus today?" (− hours +); live line "Mochi will plan X focus rounds and Y breaks for you 🎋".
  4. "What helps you recharge?" chips (Move my body, Fresh air, Snack & water, Calm & breathe, Tidy up, Family time, Pet time, + "+ Add your own" chip that opens a short text field and adds the typed item as a selected chip); "Let's start" + Skip.
- Home with 5 states: Ready → Focus (orange) → Break (mint) → Break finished → … → Day complete.
  - Ready: greeting, Mochi waving, bamboo track preview, "Today's goal: 4h", "Your next break 🍃" section, "Start focus".
  - "Your next break 🍃" section (Ready and Focus) = reusable BreakIdeaCards (ui/components/BreakIdeaCards.kt): helper line "Pick one when your timer ends · unlocks in MM:SS", a horizontal swipeable row of compact cards (icon + name) for the user's break ideas, and a small "Edit ✏️" link that opens Settings. In Ready/Focus the cards look soft with a small lock; tapping one shows "Available when your break starts". No switches.
  - Focus: orange ring timer around Mochi, battery icon, "Mochi's energy is draining…", thick bamboo track with leaf badges + Mochi marker, "2h 35m of 4h today", "Pause".
  - Break: mint background, quest card, mint ring countdown around sleeping Mochi, "Flip your phone to start", links "New quest · Skip".
  - Break finished: "Mochi is recharged! ⚡", "Start next focus".
  - Day complete: happy Mochi, "4h focused · 9 breaks · all bamboo eaten 🎋", kind message, "See my week".
- Stats: breaks today, day streak, weekly bar chart, one Mochi message.
- Settings: focus 25/45, short break 5/8, long break 15/20, long break every 2/3/4 blocks (default 3), daily goal, focus type (with the "Something else" text field), recharge chips (with "+ Add your own"). Lines: "Uses on-device AI when your phone supports it." / "Mochi's rhythm is a gentle guide, not a medical rule."
- Bottom bar: Home, Stats, Settings.

## Mochi animation
- Lottie file res/raw/buddy.json (180 frames, awake → asleep). In focus mode it is NOT played: progress = 1 - energy/100.
- Small battery icon next to Mochi (green ≥60, yellow ≥30, red <30). No text.

## Energy rules
- Focus block: energy drains linearly from its starting value to 0 at the end of the block.
- Short break: 1st in a cycle → 100, 2nd → 85, 3rd → 70 (100 - 15 × (n-1)).
- Long break after every N focus blocks (setting, default 3) → 100 and the cycle restarts.
- Skipped break: energy stays where it is.
- Day plan (bamboo track) calculated from daily goal, focus length and N. Day complete when focus time reaches the goal.

## Break mode
- Flip phone face down (accelerometer) starts the countdown; lifting pauses it.
- Sound + vibration when the break ends → Break finished → "Start next focus" (one tap, no auto-start).

## Timers
- Focus/break timers keep running in the background (foreground service with notification). "Time for a break" notification + sound when focus ends.

## AI (hackathon requirement)
- All AI through Firebase AI Logic hybrid inference: PREFER_ON_DEVICE (Gemini Nano), cloud Gemini fallback. Check current Firebase docs for exact libraries.
- Input: focus type (or the typed "Something else" text), recharge chips + the user's own added items, minutes focused, time of day, short or long break. Output: one quest, max 2 sentences, gentle, off-screen, no medical claims.
- Show where it ran: "AI: on device" / "AI: cloud" chip.
- If AI fails: built-in quest list matching the chips.
- Firebase App Check (debug provider in development).

## Storage
- DataStore for settings + onboarding done (including typed focus text and own recharge items). Room or DataStore for breaks per day (stats + streak).

## Build steps (one at a time)
1. Lottie test: add Lottie, buddy.json, a temporary slider that moves Mochi from awake to asleep. Run on phone.
2. Theme (colors/fonts from /design) + bottom bar with 3 empty tabs.
3. Settings screen + DataStore. Onboarding (4 screens) saving the same settings, shown once.
4. Session logic (state machine + energy rules + day plan) with unit tests. No UI changes.
5. Home Ready + Focus UI: ring timer, Mochi progress, battery icon, bamboo track. Remove the slider.
6. Background timer: foreground service, "Time for a break" notification + sound.
   - Auto-pause: the focus timer pauses when the screen turns off and continues when it turns back on.
   - Nudge: if the screen was off for 10+ minutes, show "Welcome back! Still working?" with Yes (continue) and No (stop the session).
6b. Mochi animations: breathing, blinking, smooth transitions between tired and recharged; plus the onboarding screen 2 drain-and-refill animation.
7. Break mode + flip detection + end sound + Break finished state.
   - Break screen shows the AI quest card with "🔄 New quest" and "Pick my own".
   - "Pick my own" uses the same BreakIdeaCards with pickable = true: tap a card → ✓, it becomes the quest, and the others lock until the next break.
   - To change the pick, tap it again (the others unlock). This works until the phone is flipped; then everything locks.
   - When the break ends, "Done ✓" shows a small celebration and that idea shows "done today ×N". The next break unlocks all ideas again.
8. Firebase setup + AI quests (hybrid) + fallback list + App Check + AI chip.
   - "Mochi talks": a speech bubble near Mochi on Home with short personal lines made by on-device AI (hybrid, cloud fallback), based on time of day, focus type, progress toward the goal, and state (starting, mid-focus, back from break, near goal). Max 1 short sentence. Built-in lines as fallback.
9. Stats screen + streak.
10. Day complete + polish + README (what it does, how hybrid AI works, how to run) + LICENSE (Apache-2.0).

Build order from now: 8 → 7 → 6 → 6b (animations) → 9 → 10. (Steps 6 and 7 are already built; after 8 we come back to them for fixes and phone testing.)

## Later (not for the hackathon build)
- Optional anonymous feedback about what users add (typed focus / own recharge items).
- App tracking: the user picks their work apps; focus time counts only while those apps are open (uses Usage access).
- Detect social media apps and auto-pause the focus timer while they're open.

## Polish later (notes only; don't build until asked)
- Settings: under each option, a short line explaining how it helps the user (e.g. "Long break every: more often = less tiredness").
- Onboarding: make the introduction clearer and more helpful, so new users understand what the app does and why breaks matter.
- Mochi animation on screens: now its own step, 6b.
- Bamboo track: nicer, more interactive leaves.
- Onboarding screen 1: subtitle "I'm your Focus Buddy!" under the title, with less empty space above Mochi. ✓ Done (commit c4f7376).

## Rules for the AI assistant
- Do ONLY the step I ask for. Don't add features that aren't in this blueprint.
- Before coding, list the files you'll create or change. Don't touch other files.
- Build the project after changes and fix errors before saying you're done.
- Tell me how to test it on my phone, and confirm earlier steps still work.
- After each working step, make a git commit.
- Explain in simple words; I'm still learning Android.
- No API keys or secrets in git. English UI.
- Before each step, explain simply what we're building and why. After coding, explain each changed file in 1–2 lines.
- After each step, update the progress page docs/learn/index.html: it has one tab per step (1–10). Fill in that step's tab: which app layers it touched (Screens, Brain, Storage, Counter, AI helper), a before/after picture of what changed on screen, and each changed file in 1–2 simple lines. Mark it done and mark the next step "Up next". Keep it short and colorful. Then commit, push, republish the online copy and send me the link.

## Saving tokens
- Keep replies short: file list, a few simple lines of explanation, then test steps.
- Progress page: edit only the current step's entry in the STEPS array, never rewrite the whole page.
- Design: use design/stitch_break_buddy_mobile_app/break_buddy_design_system.md and screen.png images. Never read the big code.html files whole (they hold embedded images); only grep small parts.
- Read only the files the step needs.
