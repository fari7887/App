# Aiko — Kuki's own voice phone-control app

Joyride/Skydive-style voice control for Android, but the brain is **Kuki's own
API** — no OpenAI, no third-party assistant branding anywhere. UI follows the
apple.com design language (scraped 18 Dec 2026): centered hero, tight huge
headlines in #1d1d1f, gray subheads #6e6e73, blue "›" links #0066cc, pill
CTAs #0071e3, alternating white/#f5f5f7 sections, rounded tiles, translucent
glass nav with hairline. No Apple logos/trademarks, no affiliation claim.
English UI throughout. No ads.

## Install (Redmi 13)
1. Install `kuki-agent.apk` (allow install from this source if Android asks).
2. Open Aiko → **Setup** → "Open Accessibility settings" →
   Accessibility → Installed apps → **Aiko Controls** → On.
3. Aiko → **Settings** → paste your API key → Save.
   Endpoint is preset to `https://anime-world-api-ten.vercel.app`.
4. **Control** → "Tap and speak" (allow microphone) or type a command.
   Try: "Open WhatsApp", "Scroll down", "Go back", "Go home".

While Aiko acts, a dark pill overlay shows "● Aiko is working" with a **Stop**
button. Nothing runs until you give a command.

## Brain contract (`/api/agent` shape, served today by `/api/chat`)
Request: `POST {endpoint}/api/chat`, header `x-api-key: <your key>`
```json
{ "message": "<instruction wrapping command + screen context>",
  "session_id": "kuki-phone-agent",
  "context": { "source": "kuki-agent-android", "command": "Open WhatsApp" } }
```
The instruction asks the brain to reply naturally and, when phone actions are
needed, end with a fenced JSON block:
```json
{"actions":[{"type":"open_app","app":"WhatsApp"},
            {"type":"tap_text","text":"Send"},
            {"type":"type","text":"hello"},
            {"type":"scroll","direction":"down"},
            {"type":"back"}]}
```
Action types: `open_app{app}`, `tap_text{text}`, `tap{x,y}`, `type{text}`,
`scroll{direction:down|up}`, `back`, `home`, `recents`, `notifications`,
`wait{ms}`. A top-level `"actions"` array in the JSON response is also
accepted, so a future dedicated `/api/agent` endpoint can return plans
directly.

**Honest limit:** his current character API returns a character `reply`, not
a guaranteed action plan. The app therefore (a) prompts for the JSON block
and parses it if present, and (b) falls back to local intents — open app by
name, tap by label, type, scroll, back, home — so those commands work today
even if the brain just chats. Multi-step planning quality depends on the
brain; adding a dedicated `/api/agent` route to his API is the next upgrade.

## Credits / licenses
- Accessibility-control approach inspired by **Joyride**
  (github.com/fundotinc/joyride, MIT). Note: the cloned repo was flagged by
  this VM's execution-risk check, so no Joyride code was copied or built;
  the accessibility service here is original code using standard Android
  APIs, following the same model (named Controls service, overlay + Stop,
  acts only on explicit commands).
- Interface design language: apple.com (tokens above). Not affiliated
  with Apple or OpenAI.

## Build
Pure Java, no Gradle/AndroidX (same toolchain as Focus Pet):
`bash android/build.sh` → `~/workspace/your_files/kuki-agent.apk`
(JDK 17 + Android SDK 34 in `~/workspace/tools/`.)
Package `com.kuki.agent`, minSdk 26, targetSdk 34.
Permissions: INTERNET, RECORD_AUDIO, QUERY_ALL_PACKAGES (open apps by name),
FOREGROUND_SERVICE. Accessibility service: Aiko Controls.
