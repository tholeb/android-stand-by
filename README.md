# StandBy for Android

Apple's StandBy mode, on Android. Place the phone on its side on a charger, locked, and it becomes
a clock, a photo frame or a dashboard. Designed for the Galaxy S26 (One UI 9, Android 17); works from Android 14.
The app is in English and French.

| | |
|---|---|
| ![Widgets](docs/screenshots/widgets.png) | ![Night mode](docs/screenshots/night.png) |
| ![Digital clock](docs/screenshots/clock-digital.png) | ![Analog clock](docs/screenshots/clock-analog.png) |
| ![Solar](docs/screenshots/clock-solar.png) | ![Float](docs/screenshots/clock-float.png) |
| ![World](docs/screenshots/clock-world.png) | ![Photos](docs/screenshots/photo.png) |
| ![Weather](docs/screenshots/weather.png) | ![Alarm and calendar](docs/screenshots/widgets-alarm-agenda.png) |
| ![Battery and music](docs/screenshots/widgets-battery-media.png) | |
| ![Custom color](docs/screenshots/settings-color.png) | ![Settings](docs/screenshots/settings.png) |
| ![Every sky](docs/screenshots/weather-skies.png) | ![Sunrise](docs/screenshots/sunrise.png) |

## Usage

- **Before it shows**, StandBy tells you with a silent notification: "Show" opens it right away,
  "In 10 min" puts it off. If you do nothing, it opens after 10 seconds.
- **Everything moves by itself**: widgets, weather, photos, clock. Choose in the settings which pages
  to show, and for how long each stays. Touching the screen keeps the current one 30 seconds longer.
- **Brightness follows the light of the room**, from the minimum in the dark to full in bright daylight, whatever the phone's own setting.
  A slider in the settings makes it up to three times brighter or dimmer.
  In a dim room, touching the screen brings back the phone's setting for 10 seconds, except in night mode.
- **Swipe left or right**: widgets, weather, photos, clocks.
- **Weather**: the background is the sky of the moment, by day or by night.
  The clocks announce rain, snow or storms up to 12 hours ahead.
- **Sunrise** (off until you turn it on): during the 15 minutes before the alarm, the screen brightens like a sunrise.
  Touch it to end it. StandBy must be on screen.
- **Google Home**: choose a Google Home widget in the settings. Its page opens by itself after the morning alarm
  (between 4:00 and noon), whether you snooze or stop it, and stays until you swipe away, for two hours at most.
- **Swipe up or down**: change the widget (each stack moves on its own) or the clock style.
- **Long press on a clock**: change the color. In the settings you can also make your own, draw one at random,
  or get a new one each time StandBy appears.
- **Timers** running in the phone's clock app show in the corner of every page, once notifications are allowed.
- **Notification**: touch once to read it, again to close it. While the phone is locked, only the app's name is shown.
- **In the dark**: everything turns red and the brightness drops.

StandBy waits for the phone to lock, so closing it leads to the lock screen. If it takes long to appear, shorten
**Settings › Lock screen › Secure lock settings › Lock automatically when screen turns off**.

StandBy closes when you unplug the phone or stand it up. If you leave it yourself, it only comes back after
you unplug the phone, stand it up or unlock it.

The app follows the phone's language. To choose another: Android settings › Apps › StandBy › Language.

## Installing on the Galaxy S26

1. Turn off **Auto Blocker**: Settings › Security and privacy › Auto Blocker.
2. Install the APK, open StandBy and turn on **Show automatically**.
3. Allow **Appear on top** and **Unrestricted battery use**.
4. If Android refuses an access ("restricted setting"): App info › ⋮ › **Allow restricted settings**.
5. Later, the settings tell you when a new version is out. **Download** gets it through your browser; open the file to install it.

Weather, calendar, notifications, music and timers are optional. Once allowed, the weather
sends your location, rounded to about 10 km, to [Open-Meteo](https://open-meteo.com/) (data under CC BY 4.0). Opening the settings asks GitHub
for the latest version. Nothing else uses the Internet.

## Development

```bash
./gradlew :app:assembleRelease        # APK
./gradlew test verifyRoborazziDebug   # tests and screenshot comparison
./gradlew recordRoborazziDebug        # updates docs/screenshots
./gradlew :core:pitest                # mutation tests
```

Texts live in `app/src/main/res/values` (English) and `values-fr` (French). Lint fails if one is missing.

### Publishing a version

Pull requests run the tests and lint. Publishing a GitHub release `vX.Y.Z` builds the signed APK and attaches it to the release.
To do once, to create the signing key and hand it to GitHub:

```bash
keytool -genkeypair -storetype PKCS12 -keystore standby.p12 -alias standby -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=StandBy"
base64 < standby.p12 | gh secret set KEYSTORE_BASE64 --repo tholeb/android-stand-by
gh secret set KEYSTORE_PASSWORD --repo tholeb/android-stand-by
```

Keep `standby.p12` and its password somewhere safe: without them, the app cannot be updated without uninstalling it.

`core` holds the rules, in pure Kotlin; `app` holds Android and Compose.

| Term | Meaning |
|---|---|
| Session | What the phone senses (charging, orientation, use) and the phase that follows from it |
| Phase | `Waiting`, `Announced`, `Snoozed` (put off for 10 min), `Shown`, `Dismissed` (left by the user) |
| Watcher | Service that feeds the session and opens StandBy |
| In use | Not locked yet, or screen on if the phone has no screen lock: StandBy never interrupts |
| Notice | Notification shown full screen |
| Accent | Color chosen for the clocks and widgets |

Nunito font, [OFL](licenses/Nunito-OFL.txt) license.
