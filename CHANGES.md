# Changes in this pass

Fixed
- Build break: Inter font files (res/font) were never committed, so R.font.inter_* failed. Now uses the system sans-serif until the .ttf files are added.
- Returning users could briefly see onboarding before settings loaded. The UI now waits for settings.
- History rows could duplicate when several action results were saved at once (race). Writes are now serialised.
- Stopping/cancelling a command could be reported as "Failed". Cancellation is no longer swallowed.
- Retry / Run again were logged as source "type". They are now "retry".
- Mic-permission error told users to "type your command".

Removed
- Typed-command text box and send button on the Control screen.

Added
- Login on every launch until signed in: email + password (create account, sign in, forgot password) and Google, via Firebase Auth.
- Account card and Sign out in Settings.

To turn sign-in on
1. Create a Firebase project, add Android app com.kuki.agent (add your debug SHA-1).
2. Authentication > Sign-in method: enable Email/Password and Google.
3. Download google-services.json into app/ and rebuild.
Without that file the app still builds; the login screen shows a setup note.

Not done
- Joyride visual restyle (needs screenshots of the Joyride app).
- Not compiled here (no Android SDK/network in this sandbox). Run `gradle :app:assembleDebug`.
