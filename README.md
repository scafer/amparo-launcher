# Amparo Launcher

A simple, safe home screen for Android, for anyone who finds smartphones hard: older people, people with low vision, memory problems or little practice with phones. A family member or carer sets it up once; after that the person only sees big buttons.

- **Big home screen:** time, date, battery and up to 6 big buttons with a photo and a name. One tap asks "Call Maria?" with big buttons (phone call, WhatsApp video, WhatsApp voice, Telegram), so nothing calls by accident.
- **Answers on its own:** calls from chosen people (phone, WhatsApp, Telegram) are answered after a few seconds, on speaker.
- **Missed calls** show as a big red card on the home screen; one tap calls back.
- **Warnings to family by SMS:** if the phone is not used for many hours (sleep hours don't count), when the battery is low, and a weekly "all working" message.
- **Ringer comes back:** if the ringer is turned down, silenced or put on Do not disturb, it goes back to full volume after 30–45 minutes (not at night).
- **Settings behind a PIN** (hold the clock for 5 seconds), with a checklist that says what is still missing.

No internet, no ads, no tracking, no accounts. Nothing leaves the phone except the SMS warnings the family asked for. See [PRIVACY.md](PRIVACY.md).

**Languages:** English, Portuguese, Spanish, French, German, Italian, Dutch and Polish. The app follows the phone language, or the language chosen for the app in Android settings.

Full setup guide: [docs/GUIDE.md](docs/GUIDE.md).

## Build

Android Studio (File > Open, Run), or with JDK 17–21:

```
JAVA_HOME=/path/to/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

No dependencies besides the Android framework. Publishing to Google Play: [PLAY.md](PLAY.md).

## Limits

- WhatsApp/Telegram auto-answer depends on their notification buttons; an update of those apps can break it.
- An answered video call turns on the camera and microphone without a tap. The person must know and agree.
- With the phone off or without signal no SMS is sent. **This is not an emergency system.**

## Support

Website, donations and suggestions: https://scafer.github.io/amparo/
