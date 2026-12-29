# Publishing on Google Play

## 1. Signing key (once, keep it forever)

```
keytool -genkeypair -v -keystore ~/amparo-upload.jks -alias amparo -keyalg RSA -keysize 4096 -validity 10000
```

Create `keystore.properties` in the project root (already in `.gitignore`, never committed):

```
storeFile=/home/<user>/amparo-upload.jks
storePassword=...
keyAlias=amparo
keyPassword=...
```

Keep the `.jks` and the passwords off this computer as well (e.g. in a password manager). In Play Console, turn on **Play App Signing**: if this key is lost, Google can issue a new upload key instead of the app being lost.

## 2. Build the store bundle

```
JAVA_HOME=~/.jdks/corretto-21.0.12.1 ANDROID_HOME=~/Android/Sdk ./gradlew bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`. For every update, increase `versionCode` (and `versionName`) in `app/build.gradle`.

## 3. Play Console

- **New personal account:** before releasing to everyone, Google requires a **closed test with at least 12 testers for 14 consecutive days**.
- **Package name:** `io.github.scafer.amparo`. It cannot change after the first release.
- **Privacy policy:** https://scafer.github.io/amparo/privacy.html (also opened by the "Privacy policy" button in the app settings, as Play requires for sensitive permissions).
- **Terms of use:** https://scafer.github.io/amparo/terms.html (not required by Play; they carry the "not an emergency service" notice and the limitation of liability).
- **Website:** https://scafer.github.io/amparo/ (opened by the "Project website" button in the settings). Donations live on the website only: the app must not use the words "donate", "support" or "PayPal", because of the Play payments policy.
- **Target audience:** 18 and over (the family member installs and sets it up). No ads.
- **Data safety:** collects and shares no data; no encryption in transit because nothing is sent over the internet. SMS are sent at the user's request.
- **Foreground service (`specialUse`):** justify as "detects phone use (unlock, charger) to warn the family by SMS if the phone goes unused for many hours". A short video showing the feature is required.
- **Notification access:** explain that it only reads WhatsApp/Telegram call notifications in order to answer them.

## 4. The biggest risk: SMS and call log permissions

The app uses `SEND_SMS`, `RECEIVE_SMS` ("Status by SMS") and `READ_CALL_LOG`. Google only allows them for the default SMS or phone app, or for apps with an **approved exception** in the Permissions Declaration Form. Exceptions are decided case by case. Google lists emergency/safety SMS alerts among them, and that is where this app fits best:

- **`SEND_SMS`:** request the exception as a safety alert to family (phone unused, low battery). Attach a video of the setup and of the SMS arriving.
- **`READ_CALL_LOG`:** used to know who is calling (answer only chosen people) and to show the missed call. **This is the most likely to be refused.**

If Google refuses, there are three ways out:
1. Remove automatic answering of ordinary calls and the missed call card, keeping only `SEND_SMS`. WhatsApp and Telegram are still answered.
2. Make the app the default phone app. Much more work: it would have to provide the in-call screen.
3. Distribute outside the Play Store: the APK on the website.

References: [SMS and Call Log permissions](https://support.google.com/googleplay/android-developer/answer/10208820), [target API level](https://support.google.com/googleplay/android-developer/answer/11926878).

## 5. Store listing

- **Name:** Amparo Launcher
- **Store icon:** `store/icon-512.png` (512×512, square; Play rounds the corners).
- **Feature graphic (1024×500):** `store/feature-graphic-en.png` and `store/feature-graphic-pt.png`.
- **Screenshots (2:1 ratio):** `store/screenshots/en/` and `store/screenshots/pt/` (home screen, "Call Maria?", missed call, "All set ✓"). Taken on the emulator with sample people and avatars.
- **Listing texts in all 8 languages:** `store/listing.md`.
- **Answers to the Play Console forms** (app access, content rating, audience, data safety, foreground service, SMS and call log permissions): `store/play-console.md`.
- **Video for the declarations:** `store/permissions-demo.mp4` (not in git; upload it to YouTube as "Unlisted").
