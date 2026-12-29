# Amparo Launcher: setup guide

A simpler phone for people who need less complication: older people, people with low vision or little practice with smartphones (tested on a Samsung Galaxy A18). Everything runs on the phone:

1. **Simple home screen** (replaces Samsung's), in light mode, without the status bar: large time and date, battery, up to 6 big buttons with photo and name, and the **Contacts** button.
2. **Calls with confirmation:** tapping a name asks "Call X?" (with the person's photo, if there is one) and shows big buttons (phone call, WhatsApp video, WhatsApp voice, Telegram), chosen per contact. Nothing calls with a single tap.
3. **Answers on its own** ordinary, WhatsApp and Telegram calls from the chosen people after 10 s (configurable, 0–20), and switches to the speaker.
4. **Contacts:** a list of every contact on the phone and a **+ New contact** button (name and number only).
   **Apps:** a button with up to 6 apps chosen by the family member (e.g. Camera, Gallery, WhatsApp). With no apps chosen, the button is hidden. The home button always returns to the home screen.
5. **Missed call** (ordinary or WhatsApp) appears as a red card on the home screen; tapping it calls back.
6. **SMS to the family:**
   - if the phone is not used for X hours (12 by default). The count stops during sleep hours and starts again from 0 when they end, so the limit is at most the waking hours minus 1 (13 with sleep from 22 to 8). Unlocking, the charger, touching an Amparo screen and answering a call count as use; missed calls do not. A call Amparo answered by itself counts only if it lasts 1 minute (the same for any WhatsApp and Telegram call, Android 12+);
     The warning says when the phone was last used and its battery level. When the person uses the phone again (the charger alone is not enough), another SMS says so;
   - when the battery runs low (once per discharge);
   - every Sunday, or every day if turned on in More options (12:00–20:00): "all working", with the battery level and the last use. If it stops arriving, something has stopped.
   - in reply to **"Amparo 1234 status"**, if **Status by SMS** is on (More options; off by default): battery, last use and ringer volume. Only for people in "Who gets the warnings" and with the PIN chosen there; after 3 wrong PINs it ignores requests for 1 hour. It must be sent as SMS, not RCS chat.
     With **Also allow changes by SMS** on too (off by default), the same people can send "Amparo 1234 **hours 6**" (hours unused before warning), "**sleep 22 8**" (sleep hours) and "**sound**" (ringer to maximum). Everyone in the list gets an SMS about each change. Contacts, lists and PINs can never be changed by SMS;
   An SMS that cannot leave the phone (no signal, airplane mode) is tried again about every 15 minutes, for up to a day.
7. **SOS button** (on by default, can be turned off): red, at the bottom of the home screen. It asks "Ask the family for help?"; the big red button sends an SMS to everyone in "Who gets the warnings" and calls the first one on speaker. Hidden while that list is empty.
8. **Reminders** (on by default, can be turned off; none until the family adds them): at the chosen time (every day, or only on the weekdays ticked when adding it) the phone shows the reminder full screen (also when locked), plays a sound and reads it out loud every 30 s for up to 10 minutes. **Done** confirms; **Later** leaves an orange card on the home screen. Not confirmed within an hour: one SMS to the family.
9. **Appearance:** colours (light, dark, high contrast black and yellow, warm) and text size (normal, large, extra large) for the person's screens.
10. **Talking clock:** a short tap on the time or date says them out loud.
11. **Flashlight** (off by default): a big button in "Apps". It goes off when leaving that screen, and the screen stays on while it is lit.
12. **Ringer volume:** if it is turned down, set to silent/vibrate or to Do not disturb, it goes back to full after 30–45 min (not at night, during sleep hours).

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

   Under **SOS button** and **Reminders**, the switches turn each feature on or off; **+ Add reminder** asks for the time and then the text. Under **Appearance**, choose the colours and the text size.

   Under **Apps**, "Choose apps" selects the apps for the Apps button (up to 6). Hours unused, sleep hours and seconds before answering are under **More options**. Everything saves on its own.
5. Samsung settings: Battery > Background usage limits > "Never sleeping apps" (add Amparo Launcher); Display > Screen timeout 2 min; font size at maximum; remove aeroplane mode, Wi-Fi and mobile data from the quick settings.
6. Save contacts with the country code (e.g. +351): that way the photo shows and WhatsApp opens the call directly.

Under **Phone**, **Change home screen** goes back to the phone's original home screen (Amparo stays installed and can be chosen again) and **Open phone settings** opens Android's settings. Both are behind the PIN.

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
- [ ] Status by SMS (if turned on): "Amparo PIN status" gets a reply; with a wrong PIN it does not; with changes on, "Amparo PIN hours 12" reaches everyone in the list
- [ ] SOS: the family gets the SMS and the first one is called
- [ ] A reminder 2 minutes ahead, with the screen off: it turns the screen on, rings and speaks; "Done" removes it
- [ ] Restart the phone and repeat the tests
- [ ] Repeat after Android or WhatsApp updates

## Limits you should know

- **WhatsApp and Telegram:** depends on the notification's "Answer" button and its "Missed voice call" text. An update of those apps can break this. Names must match the phone's contacts exactly.
- **Speaker on WhatsApp:** requested from the system after answering; check it in the tests.
- **Camera:** on a video call answered automatically, the camera and microphone turn on without the person tapping anything. They must know and agree.
- **Phone off or without signal:** no SMS is sent. This is not an emergency system.
- **The notification shade** is still reachable (with two swipes). Locking everything down would need kiosk mode (factory reset).
- **A new contact** created by the person stays on the phone only (it does not go to the Google account).
