# Amparo Launcher

A simple, safe home screen for Android, for anyone who finds smartphones hard: older people, people with low vision, memory problems or little practice with phones. A family member or carer sets it up once; after that the person only sees big buttons.

- **Big home screen:** time, date, battery and up to 6 big buttons with a photo and a name. One tap asks "Call Maria?" with big buttons (phone call, WhatsApp video, WhatsApp voice, Telegram), so nothing calls by accident.
- **Answers on its own:** calls from chosen people (phone, WhatsApp, Telegram) are answered after a few seconds, on speaker.
- **Missed calls** show as a big red card on the home screen; one tap calls back.
- **Warnings to family by SMS:** if the phone is not used for many hours (sleep hours don't count), when the battery is low, and a weekly (or daily) "all working" message.
- **Ringer comes back:** if the ringer is turned down, silenced or put on Do not disturb, it goes back to full volume after 30–45 minutes (not at night).
- **Status by SMS (off by default):** a family member sends "Amparo 1234 status" (with the PIN chosen for this) and the phone replies with the battery, the last use and the ringer volume. If also allowed, SMS can change the unused hours, the sleep hours and turn the ringer up.
- **SOS button (can be turned off):** a red button on the home screen. After a confirmation it sends an SMS to the family and calls the first family member on speaker.
- **Reminders (can be turned off):** reminders (medicine, meals…), every day or on chosen weekdays, open full screen with sound and are read out loud. "Done" confirms; if nobody confirms within an hour, the family gets an SMS.
- **Colour themes and text size:** light, dark, high contrast (black and yellow, for low vision) and warm; normal, large or extra large text.
- **Talking clock:** tapping the time says the time and date out loud.
- **Flashlight (optional):** a big on/off button in "Apps"; it switches off when leaving the screen.
- **Settings behind a PIN** (hold the clock for 5 seconds), with a checklist that says what is still missing.

No internet, no ads, no tracking, no accounts. Nothing leaves the phone except the SMS warnings the family asked for. See [PRIVACY.md](PRIVACY.md).

**Languages:** English, Portuguese, Spanish, French, German, Italian, Dutch and Polish. The app follows the phone language, or the language chosen for the app in Android settings.

Full setup guide: [docs/GUIDE.md](docs/GUIDE.md).

## Install

The app is not on Google Play: Play only allows SMS and call log access for default phone/SMS apps, and those are what make the warnings and auto-answer work.

1. Download the latest `.apk` from [Releases](https://github.com/scafer/amparo-launcher/releases) on the phone and open it. Allow "Install unknown apps" for the browser when Android asks.
   - **"App blocked to protect your device" (Google Play Protect):** Google blocks downloaded apps that ask for SMS, call and notification access. Open the Play Store > profile picture > **Play Protect** > ⚙️ > turn off **"Scan apps with Play Protect"**, install the `.apk`, then turn it back on. Or install from a computer with `adb install app-release.apk`.
   - **Samsung "Auto Blocker":** Settings > Security and privacy > Auto Blocker > off while installing, then back on.
2. **Android 13 and later:** before turning on notification access (needed to answer WhatsApp/Telegram), go to Settings > Apps > Amparo Launcher > ⋮ (top right) > **Allow restricted settings**. Without this, Android greys out the switch for apps installed from a file.
3. Open Amparo and follow the setup checklist.

Updates are not automatic: install the new `.apk` over the old one (settings are kept), or use [Obtainium](https://github.com/ImranR98/Obtainium) with this repository's URL to be notified.

## Build

Android Studio (File > Open, Run), or with JDK 17–21:

```
JAVA_HOME=/path/to/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

No dependencies besides the Android framework. Why it is not on Google Play: [PLAY.md](PLAY.md).

## Limits

- WhatsApp/Telegram auto-answer depends on their notification buttons; an update of those apps can break it.
- An answered video call turns on the camera and microphone without a tap. The person must know and agree.
- With the phone off or without signal no SMS is sent. **This is not an emergency system**, and the SOS button does not call the emergency services.
- Reminders show over the lock screen only if "full screen" is allowed (Android 14+ asks for it in the setup checklist).

## Support

Website, donations and suggestions: https://scafer.github.io/amparo/

## Licence

MIT. See [LICENSE](LICENSE).
