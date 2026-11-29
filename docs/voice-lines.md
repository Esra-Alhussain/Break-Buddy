# Mochi's built-in lines and natural-voice recordings

Built-in lines play a natural recording from `app/src/main/assets/voice/` when one exists
(made once with Gemini's voice "Leda"). Every other line uses the phone's Google voice.
`assets/voice/lines.txt` lists what is recorded.

**How to add recordings** (Gemini free plan = 10 per day, resets around 11:00 Saudi time):
1. Install the debug build and open the app once while online. It records the missing lines
   from `BuiltInText.FIRST_RECORDINGS` (stops at the daily limit).
2. With the phone connected: `bash tools/pull_voice.sh` → copies them into the assets.
3. Rebuild, then commit the new `.wav` files and `lines.txt`.

## Status (⭐ = in the first 10 to record)

| Event | Line | Recorded |
|---|---|---|
| App open | ⭐ Hi again! I missed you. | – |
| App open | Hello! Ready for a cozy day? | – |
| App open | ⭐ Yay, you're here! | – |
| Focus chosen | Ooh, good choice! | – |
| Focus chosen | I love that. Let's do it together! | – |
| Focus chosen | Got it! I'll plan around that. | – |
| Start | ⭐ Here we go! I'm right beside you. | – |
| Start | Let's start gently. | – |
| Start | ⭐ One round at a time. Go! | – |
| Pause | ⭐ Take your time. We're halfway there. | – |
| Pause | Pausing. We're {progress}! (6 progress phrases) | – |
| Pause | Take your time. We're {progress}. (other 5 phrases) | – |
| Pause | Little pause. {Progress}, nice! (6 progress phrases) | – |
| Resume | Welcome back! Let's keep going. | – |
| Resume | And we're off again! | – |
| Resume | Back to it, together. | – |
| Last 5 min | Just 5 more minutes! | – |
| Last 5 min | Almost break time. Finish strong! | – |
| Last 5 min | 5 minutes left, you've got this. | – |
| Break start | ⭐ Break time! Pick what you'd like to do 🍃 | – |
| Break start | ⭐ You earned this! What will you do on your break? | – |
| Break start | Bamboo time! Choose something nice below. | – |
| Idea picked | Great pick! Enjoy it. | – |
| Idea picked | Ooh, I love that one! | – |
| Idea picked | Perfect choice. Have fun! | – |
| Break end | ⭐ I'm all recharged! Thank you. | – |
| Break end | That felt great. Ready when you are! | – |
| Break end | ⭐ Full energy again! | – |
| Day complete | ⭐ We did it! Goal reached! | – |
| Day complete | All bamboo eaten. So proud of you! | – |
| Day complete | What a day! Rest well tonight. | – |

Progress phrases: just getting started · a good part of the way · halfway there · more than halfway ·
almost at today's goal · at today's goal.
