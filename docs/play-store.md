# Play Store release

## Decide before the first upload

You cannot change `applicationId` after the first upload. It is `app.bandrelay` now, in `app/build.gradle.kts`. The app name is in `app/src/main/res/values/strings.xml`. The name also appears in `IntroActivity.kt`, `MainActivity.kt`, `docs/privacy.md` and this file.

Do not put "Huawei" or "Google" in the app name or the icon. Play can reject the app for use of another company's trademark.

## Build on the Mac

1. Install JDK 17 and the Android SDK (platform 36).
2. Create `local.properties` with `sdk.dir=/Users/YOU/Library/Android/sdk`.
3. Create an upload key. Keep a backup of the file and the password outside the repository:
   `keytool -genkeypair -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`
4. Add these lines to `local.properties`: `store.file=upload.jks`, `store.password=...`, `key.alias=upload`, `key.password=...`
5. Run `./gradlew testDebugUnitTest bundleRelease`. Upload `app/build/outputs/bundle/release/app-release.aab`.

## Test the release build

Run `./gradlew assembleRelease` and install `app/build/outputs/apk/release/app-release.apk` on the phone that has the band. Uninstall the debug app first, because the signatures differ. Do a real trip.

## Play Console

- Personal account created after 13 November 2023: 12 testers must stay opted in to a closed test for 14 days.
- Privacy policy URL: https://github.com/arifinreinaldo/mine-61-huawei-band-gmaps-notification/blob/main/docs/privacy.md
- Data safety: no data collected, no data shared. Check this answer against the current form, because Huawei Health receives the notification on the phone.
- Ads: none. Category: Maps & Navigation.
- Graphics: `docs/store/icon-512.png`, `docs/store/feature-graphic.png`.
- Screenshots: take at least 2 on a phone or emulator (intro pages and the main screen).

## Listing text

Short description (80 characters maximum):

> Google Maps transit steps on your Huawei Band. Alerts you when to get off.

Full description:

> Keep your phone in your pocket. This app reads the Google Maps navigation notification and sends each new step to your band through Huawei Health. When it is time to get off, the app sends the alert three times.
>
> You need: Google Maps in English, Huawei Health and a paired band. Only the Huawei Band 7 is tested.
>
> The app reads Google Maps navigation notifications only. The store version has no internet access.
>
> A notification can be late or missed, so keep an eye on your stop.
>
> This is an independent app. It is not made or endorsed by Huawei or Google.

Confirm the get-off alerts on a real trip before you publish. Open the new build and tap **I agree** first, or the app sends nothing to the band.
