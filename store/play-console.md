# Play Console: form answers

Suggested answers for each "App content" section. Check every answer before submitting: the declarations are your responsibility.

## Create the app

- **App name:** Amparo Launcher
- **Default language:** English (United Kingdom) – en-GB
- **App or game:** App
- **Free or paid:** Free
- Accept the Developer Program Policies and the US export laws.

## App access

Choose **"All or some functionality is restricted"** and give these instructions (the settings ask for a PIN, which is created on first launch):

> On first launch the app opens its settings without a PIN. Choose any 4-digit PIN (for example 1234) in "Family PIN". To return to the settings later, long-press the clock on the home screen for 5 seconds, or open the app icon, and enter that PIN.

## Ads

- **Does your app contain ads?** No

## Content rating (IARC questionnaire)

- **Category:** All other app types (Utility, Productivity, Communication or other)
- Violence, sexuality, language, controlled substances, gambling: **No** to everything.
- **Does the app allow users to interact or exchange content?** No. The SMS are automatic warnings to numbers chosen by the family; there is no conversation between users inside the app.
- **Does the app share the user's current physical location?** No
- **Does the app allow users to purchase digital goods?** No
- Expected result: the lowest rating (PEGI 3 / Everyone).

## Target audience and content

- **Target age groups:** 18 and over. The person who installs and sets it up is an adult (the family member); the app is not aimed at children.
- **Could the app unintentionally appeal to children?** No

## News apps / COVID-19 / Government / Financial features

- Not a news app, not COVID-19 related, not a government app, no financial features.

## Health apps

- **Does your app have health features?** No. The app does not measure, diagnose or treat anything health related; it only sends phone-usage warnings.

## Data safety

- **Does your app collect or share any of the required user data types?** No
- **Is all of the user data collected by your app encrypted in transit?** (not shown when answering No)
- **Do you provide a way for users to request that their data is deleted?** (not shown when answering No)

Why "No": the app has no servers and the developer receives nothing. Data stays on the phone. The warning SMS are sent by the phone itself, over the carrier network, only to the numbers the family chose in the settings, and Google's definition excludes transfers the user initiated and expects. If the review disagrees, the alternative is to declare **"Personal info > Name"** and **"App activity > Other actions"** as **shared**, for **"App functionality"**, shared at the user's initiative.

## Foreground service

- **Type:** Special use
- **Description (paste):**

> Amparo Launcher is a home screen for older people. A foreground service watches for screen unlocks and charger connections, which are only delivered to running apps. With them the app knows when the phone was last used, so that the family members chosen by the user are warned by SMS if the phone stays unused for many hours (for example after a fall). Without a persistent service these events are lost when the system stops the app, and the warning would be missed. The service shows a permanent notification and does not use the network.

- **User impact if deferred or interrupted:** The family is not warned when the phone stays unused for many hours.
- **Video:** `store/permissions-demo.mp4` (upload it to YouTube as "Unlisted" and paste the link).

## Restricted permissions: SMS and call log

**"Permissions declaration"** form under App content > Sensitive permissions. **This is where the risk of rejection is highest.**

### SEND_SMS

- **Core functionality:** Safety alerts to family / emergency notification. If the list does not have this option, choose the closest exception and explain under "Other".
- **Description (paste):**

> Amparo Launcher is a simple home screen for older people. Its core safety feature sends automatic SMS alerts to up to 5 family members chosen by the user: when the phone has not been used for many hours (possible fall or illness), when the battery is low, and a weekly "all working" check. SMS is used because it works without internet and the family members may not use any messaging app. The messages are sent only to numbers the user added in the PIN-protected settings, and the app never reads SMS.

- **Video:** the same `permissions-demo.mp4`; it shows the "Send a test SMS" button.

### READ_CALL_LOG

- **Core functionality:** Answer calls from approved contacts / caller identification for an accessibility launcher.
- **Description (paste):**

> Older users often cannot answer the phone in time. Amparo Launcher answers incoming calls automatically, on speaker, but only from people the family approved. Since Android 9 the incoming caller's number is only available to apps with READ_CALL_LOG, so the app needs it to check the caller against the approved list. It also shows the last missed call as a large card on the home screen with a one-tap call back. The call log is read only on the device and never stored or sent anywhere.

- **Video:** the same `permissions-demo.mp4`; it shows a call from Maria answered automatically.

If Google refuses `READ_CALL_LOG`, see the options in `PLAY.md`, section 4.

## Store listing

Texts, images and category in `store/listing.md`.
