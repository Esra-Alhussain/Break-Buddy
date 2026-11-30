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

## Care Wheel update (Nov 30) — designs in design/care-wheel/ (match them)
Steps 1–10 are done. CW1–CW8 built Nov 30 (CW1 14:30 · CW2 14:34 · CW3 14:38 · CW4 14:40 · CW5+CW6 15:26 · CW7 15:45 · CW8 15:47), waiting for phone tests.
Stop new work at 6 p.m.
MUST:
- CW1 Care areas data: Me (yellow, always on), My people (coral), My home (sky blue), My pets (lavender). Missions: area, name, icon, minutes, optional repeat ("every 1 h"); 4 suggestions per area (as in setup_2 design) + user-added. Saved on the phone.
- CW2 Setup after onboarding: "Your focus" → "Who do you care for today?" (Me locked on) → "Fill your Care Wheel" (flower on top, petals fill as missions are picked, 4 tiles per chosen area, "＋ Add your own" sorted into an area by AI with keyword fallback, "Don't forget yourself 💛" if Me is empty) → "✨ Mochi, plan my day". Replaces "What helps you recharge?" in onboarding and Settings.
- CW3 AI day plan: breaks = goal ÷ focus length (long break every N). Missions + break slots → Firebase AI Logic (hybrid), structured answer assigning missions to breaks: a Me mission at least every 2 breaks, repeats spread out, long missions on long breaks. Deterministic fallback. "AI: on device / cloud" chip.
- CW4 Today (Home): Care Wheel with Mochi on top, "4h focus · 9 breaks · 2 long", timeline (focus bars + break cards by petal color, drag ≡ to reorder, next break glowing, done ✓), "Start focus". Focus mode: compact "Next: 🐾 Feed the cat · in 12 min" card under the ring.
- CW5 Break: planned mission card with "Done ✓" and "Swap". Keep flip-to-rest.
- CW6 Mission done: petal fills (animation), confetti, Mochi area affirmation (bubble + voice): "Your body thanks you 🌿", "You took care of someone you love 💛", "Your home feels lighter ✨", "Your pet is happy 🐾".
NICE (only if time is left):
- CW7 Onboarding = 3 screens: 25:00 ring + draining battery; bamboo path 5/5/15 with refilling battery; Care Wheel petals filling. Real settings values.
- CW8 Day complete: fully bloomed wheel + per-area counts. Stats: week's wheels + care moments per area. Settings: timers, goal, care areas and missions, voice. No duplicated content between tabs.
Keep everything else working (timer, Mochi talks + voice, flip, background timer).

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
