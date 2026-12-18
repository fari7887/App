# Aiko Design System — Premium Overhaul (v2.1)

Source of truth: Han's 10 reference screenshots (2026-12-18) + BLUEPRINT.md safety/UX flows.
Synthesis, not copies: no reference brand, mascot, or artwork is reproduced; Aiko gets her own identity.

## What was extracted from each reference
| Reference | Extracted principle | Where used in Aiko |
|---|---|---|
| Curved arc activity picker | Soft pastel pills, selected state glows with tinted ring, airy whitespace | Suggestion chips, segmented control |
| Iconly upload card | Dashed drop-zone card, soft blue glow orb, floating bottom nav with raised center action, big pill CTA pair | Control hero card, floating nav + center mic, confirmation buttons |
| Pastel bento (ronasit) | Pastel bento cards, bold tight headlines, black pill bottom nav, 3D-feel accents | Control bento suggestions, light-mode pastel cards, nav |
| Wellness cards | Clean white cards on soft grey, black premium banner, floating glass nav | Setup/History/Settings cards, premium status banner |
| Dark glass bots (ScalpX) | Dark glass cards, glowing gradient orb faces with two eyes, gradient CTA, huge white headline | Aiko orb face (identity), dark mode, gradient primary CTA |
| moimoi | Playful blob characters, huge bold type, friendly onboarding | Onboarding headline scale, orb personality |
| Dark game detail | Hero surface, chips, gallery cards, white pill CTA | Action detail hero, history badges |
| LOOP | Dark playful UI, blob logo, rounded chat input with send | Typed-command bar, dark surfaces |
| Blob app icons | Cute rounded-square icon, simple face | Launcher icon |
| Plopp | Mascot with big eyes, saturated accent, rounded inputs | Orb eyes, accent usage restraint |

## Tokens
- Radii: card 28dp, inner card 20dp, input 18dp, pill 980dp, nav 32dp, sheet 32dp.
- Spacing: screen gutter 20dp, card padding 22dp, section gap 26dp, item gap 12dp.
- Light: bg #F4F4F8 (soft grey-lavender), card #FFFFFF, elevated #FFFFFF, text #14141A,
  secondary #6B6B76, hairline #E4E4EC. Pastels: lavender #E4DEFF, peach #FFE3C2,
  sky #D6EBFF, mint #D8F3DC, pink #FFDDE8.
- Dark: bg #060608, card #16161C (glass), elevated #1E1E26, text #F5F5F7,
  secondary #A1A1AA, hairline #2A2A33. Pastels become deep tints.
- Brand gradient (orb + primary CTA): #7C5CFF → #3B82F6 → #22D3EE, with pink glow #F472B6 accents.
  Primary CTA gradient: #FFD9A0 → #A5D8FF (warm-to-cool, from dark-glass reference), dark text on it.
  Destructive stays solid red with white text. Button contrast verified: dark text on gradient ≥ 7:1.
- Typography: Inter. Display 44/46 Bold -0.5 tracking; headline 32/36 Bold; title 21/26 SemiBold;
  body 17/25; secondary 15/22; caption 13/18; section label 12 SemiBold +1.2 tracking uppercase.
- Depth: soft shadows (24dp blur, 8% black light / glow in dark), 1dp inner hairline on cards,
  glass nav = surface at 88% alpha + hairline + shadow (no real blur dependency; reduce-effects safe).
- Motion: springs (damping 0.75–0.85), orb breathing idle, level-reactive listening rings,
  processing orbit dots, speaking pulse; press scale 0.97; nav selection pill slides.
- Haptics: light tick on nav/chips, medium on mic start/stop, confirm/cancel.

## Components
- `Orb(state)` — Aiko's face: gradient sphere, two white eyes (blink idle, widen listening,
  look-around processing, happy arc speaking), glow halo, state rings.
- `AikoCard` — 28dp radius, soft shadow, optional pastel tint / gradient border.
- `PrimaryPill` — gradient CTA; `SecondaryPill` — glass outline; `Chip` — pastel pill w/ ring.
- `FloatingNav` — floating glass pill nav, raised gradient center mic button.
- `PremiumBanner` — black gradient banner with orb mini + status (wellness reference).
- Inputs: 18dp radius, filled surface, accent focus ring.

## Rules kept from blueprint
Confirmation sheet, Stop (overlay + notification), setup/restricted-settings, settings,
send-whitelist, privacy disclosure — flows unchanged, only restyled. English only.
No fake buttons: every visual element either works or is pure decoration inside a working control.

## Voice animation + status capsule (v2.1 addendum)
- Orb states: IDLE breathing+blink, LISTENING level-reactive rings + widened eyes,
  THINKING orbit dots + eye look-around, ACTING smile arc, SPEAKING pulse + arc.
- `VoiceWaveform`: listening bars = real SpeechRecognizer RMS history; speaking bars
  animate only while UtteranceProgressListener reports playback; thinking = travelling
  wave; idle = flat (no fake activity).
- State capsule overlay (Capsular-inspired behavior, original code): compact top pill
  with live bars + state label for Listening/Thinking/Acting/Speaking/Confirming,
  tap expands to Stop, drag to move, removed on idle/stop. FGS notification with
  Stop remains the guaranteed fallback while acting. No system status-bar fakery.
- Performance: Canvas-only, 20fps capsule tick only while visible, Compose infinite
  transitions only on visible orb/waveform, no extra services.
