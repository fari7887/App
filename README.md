# Aiko — Kuki's own voice phone-control app

Aiko is a Joyride/Skydive-style voice phone-control assistant for Android,
built on infrastructure Kuki owns: the brain is **his own API**
(`https://anime-world-api-ten.vercel.app`, `POST /api/agent`), not a
third-party assistant. No OpenAI/Gemini branding, no ads, no analytics.
Sign in with email or Google (Firebase Auth). English UI throughout.

Built per **Blueprint v2.1** (`BLUEPRINT.md` — read it first; it is the spec).

## What it does

- Voice commands (on-device speech recognition first) and typed commands
- Brain client with `command_id`, risk classification
  (safe / external / destructive) and a confirmation sheet that executes
  the exact reviewed plan — never re-generated
- Sending a message always asks first, unless that exact app+contact is
  on your send whitelist (empty by default, managed in Settings)
- Accessibility service **"Aiko Controls"**: open app, tap by label,
  type, scroll, back/home/recents/notifications — with fresh-screen
  verification, active-app checks, locked/secure-screen refusal, and
  screen-payload API-key screening
- Stop while acting: overlay pill **and** an always-present acting
  notification with a Stop action
- Local-intent fallback when the brain is unreachable
- Command history (Room) with per-action journal; screen payload is
  never logged
- API key encrypted at rest (DataStore + Tink AEAD, Keystore-wrapped),
  excluded from cloud backup and device transfer
- Quick Settings tile + home-screen widget
- Apple.com-grade design language (tokens in Blueprint §6), Inter font,
  light/dark themes

## Install (Redmi 13)

1. Install `kuki-agent.apk` (allow install from this source if asked).
2. Open Aiko → finish onboarding → **Setup**.
3. Enable **Aiko Controls**: Settings → Additional settings →
   Accessibility → Installed apps → Aiko Controls → On.
   If the toggle is greyed out ("Restricted setting"), first do:
   Settings → Apps → Manage apps → Aiko → ⋮ → **Allow restricted
   settings**, then enable Aiko Controls.
4. Allow microphone, overlay, and notifications in Setup.
5. **Settings** → paste your API key → Save → Test connection.
   Endpoint is preset to `https://anime-world-api-ten.vercel.app`.
6. **Control** → tap the mic and say "Open WhatsApp", or type a command.

Try the 20-command test in Blueprint §8.1 on the phone.

## Brain contract

`POST {endpoint}/api/agent`, header `x-api-key: <your key>`

```json
{ "command_id": "<uuid>", "message": "type Assalamualaikum and send",
  "session_id": "kuki-phone",
  "screen": { "app": "WhatsApp", "package": "com.whatsapp",
              "elements": [ { "text": "Send", "desc": "Send message",
                              "clickable": true, "editable": false,
                              "bounds": {"left":900,"top":2100,"right":1040,"bottom":2250} } ] } }
```

Response: `{ ok, reply, risk, actions[], confirmation{token,expires_at,summary}, provider }`.
Action allowlist: `open_app{name}`, `tap_text{text}`, `tap{x,y}`,
`type{text}`, `scroll{direction}`, `back`, `home`, `recents`,
`notifications`, `wait{ms}` — max 6 per plan. External/destructive plans
require on-screen Confirm; the confirmed plan executes locally with no
second brain call, then a fire-and-forget `POST /api/agent/confirm` logs
the outcome.

## Build

Kotlin + Jetpack Compose + Material 3, single module, minSdk 26,
compileSdk/targetSdk **35** (Blueprint target was 36; the VM's AGP 8.7.3
cannot build against SDK 36, so 35 is the reported fallback — the design
and permission handling are Android-16-correct). JDK 17, Gradle 8.9.

```
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

Debug-signed for personal sideloading (Blueprint §11 decision).

## Honest limitations

- HyperOS may kill the accessibility service to save battery; Setup has
  autostart/battery guidance, but the one-time settings taps are yours.
- Speech recognition is English-first; Roman Urdu option is in Settings.
- Multi-step plan quality depends on your brain's model chain.
- Not Play-Store-safe (`QUERY_ALL_PACKAGES` + accessibility control);
  personal sideload only.

## Credits / licenses

- Accessibility-control approach inspired by **Joyride**
  (github.com/fundotinc/joyride, MIT) — no code copied.
- Design language inspired by apple.com — not affiliated with Apple.
- Font: Inter (SIL Open Font License).
