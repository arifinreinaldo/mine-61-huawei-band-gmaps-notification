# Band Relay: Google Maps route steps on a Huawei Band 7

Other watches can show a route. My Huawei Band 7 could not, so I made this app.

Band Relay reads the Google Maps navigation notification on your Android phone. For each new step, it posts a short notification, and Huawei Health sends it to the band. It shows text, not a map.

The Band 7 cannot install third-party apps, so this app runs on the phone only. You cannot change the band screen or its icon.

## Supported bands

The Huawei Band 7 is the only band tested. Newer bands may also work, because Huawei Health forwards the notifications, but nobody has tested them.

## What works

- Walk steps of a public transport route show on the band.
- The notification goes away when you exit navigation.

## Not verified or not done

- A full bus and train trip. The "get off" alert looks for English text from Maps, and no real trip confirmed it.
- MRT (Singapore train) disruption alerts. They need a free [LTA DataMall](https://datamall.lta.gov.sg) key, and they do not start on a POCO phone.
- Turn arrows for walking and driving.

## Help wanted

I would love your help: test a full trip or a newer band, or solve one of these. Please open an issue or a pull request.

- **Custom icon.** The band shows a generic message icon. It ignores the app icon.
- **Custom layout.** The band shows a title, a body and a delete button in a fixed layout. Colours, fonts and images cannot change.
- **Turn arrows.** Maps gives the direction only as a picture, so the app must recognise it. The app already saves these pictures (`icon_*.png`).
- **Delivery.** The band sometimes misses a notification, and the app cannot know it.

What I checked: the Huawei Wear Engine SDK sends text and up to three buttons, with no icon or layout fields. I did not try it on a device. I also did not try [Gadgetbridge](https://gadgetbridge.org), which replaces Huawei Health.

## Build

There is no ready-made APK. To build one, you need JDK 17 and the Android SDK (platform 36). The app needs Android 8 or later.

```
./gradlew testDebugUnitTest assembleDebug
```

On Windows, use `gradlew.bat`. The APK is `app/build/outputs/apk/debug/app-debug.apk`.

For the MRT alerts, add `lta.key=YOUR_KEY` to `local.properties`. The build puts the key into the APK, so do not share that APK.

## Setup on the phone

1. Install the APK, open **Band Relay** and allow notifications.
2. Tap **Turn on notification access**. If Android blocks it, open App info, tap the menu, then **Allow restricted settings**.
3. In Huawei Health, open the notification settings of your band and turn on **Band Relay**.
4. Tap **Send test to band**.
5. Start a public transport route in Google Maps.

On Xiaomi and POCO phones, also do this for **Band Relay** and **Huawei Health**:

- Turn on **Autostart**.
- Set the battery saver to **No restrictions**.

Then turn notification access off and on again.

## Privacy

The app reads Google Maps navigation notifications only. It saves their text (`trip.jsonl`) and the direction pictures in `Android/data/app.bandrelay/files`. It never clears this log, which can contain your stop names, so check it before you share it. The app uses the network only for the LTA alerts.

## License

You are welcome to use, change and share this app under [GPL-3.0](LICENSE). If you share your version, please publish its source code under the same license, so that everyone can benefit from your improvements.

---

*This project (code and README) was generated with AI.*
