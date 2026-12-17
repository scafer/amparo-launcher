# Amparo Launcher: setup guide

A simpler phone for people who need less complication: older people, people with low vision or little practice with smartphones (tested on a Samsung Galaxy A18). Everything runs on the phone:

1. **Simple home screen** (replaces Samsung's), in light mode, without the status bar: large time and date, battery, up to 6 big buttons with photo and name, and the **Contacts** button.
2. **Calls with confirmation:** tapping a name asks "Call X?" and shows big buttons (phone call, WhatsApp video, WhatsApp voice, Telegram), chosen per contact. Nothing calls with a single tap.
3. **Answers on its own** ordinary, WhatsApp and Telegram calls from the chosen people after 10 s (configurable, 0–20), and switches to the speaker.
4. **Contacts:** a list of every contact on the phone and a **+ New contact** button (name and number only).
   **Apps:** a button with up to 6 apps chosen by the family member (e.g. Camera, Gallery, WhatsApp). With no apps chosen, the button is hidden. The home button always returns to the home screen.
5. **Missed call** (ordinary or WhatsApp) appears as a red card on the home screen; tapping it calls back.
6. **SMS to the family:**
   - if the phone is not used for X hours (12 by default), not counting sleep hours;
   - when the battery runs low (once per discharge);
   - every Sunday (12:00–20:00): "all working", with the battery level and the last use. If it stops arriving, something has stopped.
7. **Ringer volume:** if it is turned down, set to silent/vibrate or to Do not disturb, it goes back to full after 30–45 min (not at night, during sleep hours).

**Languages:** English, Portuguese, Spanish, French, German, Italian, Dutch and Polish. The app follows the phone language (or the one chosen for the app in Android settings); any other language falls back to English. The texts are in `app/src/main/res/values*/strings.xml`.

It does not use the internet, has no ads, and does not read messages or location. It only reads WhatsApp/Telegram call notifications.

## Build

With Android Studio (File > Open this folder, Run) or from the command line, with JDK 17–21:

```
JAVA_HOME=/path/to/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug build is signed with `~/.android/debug.keystore`. Keep a copy of that key: without it, updates no longer install over the existing app (it would have to be uninstalled and set up again).

## Install and set up on the A18

1. If Samsung blocks the installation, temporarily turn off "Auto Blocker" (Settings > Security and privacy).
2. If the SMS or call log permissions are greyed out: Settings > Apps > Amparo Launcher > three-dot menu > **Allow restricted settings**.
3. Open the app (from its icon). At the top it shows **"N steps left"**: tap **Do it** on each one until it shows **"All set ✓"** (PIN, permissions, unrestricted battery, WhatsApp/Telegram notifications, home screen, Do not disturb).
4. Fill in the three lists with **+ Add person** (from contacts or a new contact):
   - **Home screen buttons** (up to 6; for each person, **Photo** picks a photo from the gallery and **Options** picks the ways to call);
   - **Answer automatically** (up to 20);
   - **Who gets the warnings** (up to 5), then **Send a test SMS**. **With nobody here, no warning is ever sent.**

   Under **Apps**, "Choose apps" selects the apps for the Apps button (up to 6). Hours unused, sleep hours and seconds before answering are under **More options**. Everything saves on its own.
5. Samsung settings: Battery > Background usage limits > "Never sleeping apps" (add Amparo Launcher); Display > Screen timeout 2 min; font size at maximum; remove aeroplane mode, Wi-Fi and mobile data from the quick settings.
6. Save contacts with the country code (e.g. +351): that way the photo shows and WhatsApp opens the call directly.

To get back to the settings: **hold the clock for 5 seconds** on the home screen (it asks for the PIN). Back does nothing on the home screen. The screen does not rotate.

## Tests (before handing the phone over)

- [ ] Ordinary call from an approved number: answered after 10 s, on speaker
- [ ] Ordinary call from a number NOT approved: rings as usual
- [ ] WhatsApp (voice and video) from an approved name, with the screen off for a while: answered, on speaker
- [ ] A missed WhatsApp call appears on the home screen
- [ ] The test SMS reaches the family
- [ ] Every home screen button: every way to call
- [ ] Holding the clock asks for the PIN; so does the app icon
- [ ] Real warning: set "Hours unused" to 1, leave the phone idle, confirm the SMS, then set it back to 12
- [ ] Restart the phone and repeat the tests
- [ ] Repeat after Android or WhatsApp updates

## Limits you should know

- **WhatsApp and Telegram:** depends on the notification's "Answer" button and its "Missed voice call" text. An update of those apps can break this. Names must match the phone's contacts exactly.
- **Speaker on WhatsApp:** requested from the system after answering; check it in the tests.
- **Camera:** on a video call answered automatically, the camera and microphone turn on without the person tapping anything. They must know and agree.
- **Phone off or without signal:** no SMS is sent. This is not an emergency system.
- **The notification shade** is still reachable (with two swipes). Locking everything down would need kiosk mode (factory reset).
- **A new contact** created by the person stays on the phone only (it does not go to the Google account).
