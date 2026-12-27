# VoiceAgent (Personal AI Call Reminder for Galaxy S24 Ultra)

A native Kotlin + Jetpack Compose Android app that wakes your lock screen with an incoming-call style alert, reads reminders out loud, and lets you talk back to snooze, complete, or chat via the Gemini API.

## Open & Run in Android Studio
1. Extract this zip folder.
2. Open **Android Studio** -> **Open** -> select the `VoiceAgent` folder.
3. Let Gradle sync (requires JDK 17 and Android SDK 34/35).
4. Enable **Developer Options** and **USB Debugging** on your S24 Ultra, connect via USB, and click **Run**.

## Important S24 Ultra (One UI) Setup
After installing the app, toggle these so Samsung's power management never silences reminders:
- **Settings -> Apps -> VoiceAgent -> Battery -> Unrestricted**
- **Settings -> Apps -> VoiceAgent -> Notifications -> Allow** (also enable **Appear on top** if prompted)
- **Settings -> Apps -> Special access -> Alarms & reminders -> Allow VoiceAgent**
- Open VoiceAgent -> tap **Settings** icon -> paste your free **Gemini API key** from Google AI Studio if you want AI conversational replies when you answer a call (without a key, local voice commands like "snooze 10 minutes" and "done" still work!).

## Test It Fast
Tap **Test Call in 10s** on the home screen, lock your phone, and watch it wake the screen, ring, and speak out loud.
