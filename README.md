![CT200h launcher: home screen, 3D car and energy flow](docs/media/ct200h-launcher-demo.gif)

# CT200h launcher

An Android home screen for the head unit of a Lexus CT200h. It replaces the stock launcher with a dark, glanceable layout: a map, the music that is playing, one-tap places, every installed app, and a car screen that shows the hybrid system as a 3D model with live readings from the car. It is an independent project and is not affiliated with Toyota or Lexus.

## Features

- **Home screen.** A map centred on the car, a now-playing card for whatever app is playing, Home and Work buttons that start navigation, and a bottom bar with media controls, the current speed and a volume slider.
- **Car screen.** A 3D model of the car that you can drag to look around. It shows where the energy is going in four modes: electric drive, engine drive, recovering energy and charging the battery.
- **Live readings.** Hybrid battery, fuel, coolant temperature and speed over an ELM327 OBD plug on classic Bluetooth. Anything the car does not report shows as `--`.
- **Trips and range.** A trip card with distance, time and the share of the trip driven without the petrol engine, a trip history, and a range estimate worked out from the tank level and the fuel use of earlier trips.
- **Notices.** A warning when the 12 V battery reads low, "Ice possible" at 3 degrees or colder, the current weather, and reminders for service, inspection and insurance dates.
- **Driving helpers.** Music volume that steps up at set speeds and back down as you slow, an optional posted speed limit, drive time to Home and Work, and a dimmed screen after dark or a black screen with only the clock for night driving.
- **Apps and settings.** A searchable app list, assignable shortcuts for the rail buttons, a Wi-Fi picker, and a first-run setup flow in which every step can be skipped.
- **Stays out of the way.** It can hide Android's own bars and draw a small Home and Back control over other apps, and it reopens itself if its process ends while it was on screen. It never takes over from an app that is open in front of it.

![Home screen](docs/media/home-screen.jpg)

![The four energy-flow modes on the car screen](docs/media/car-modes.jpg)

![The map expanded to fill the screen](docs/media/map-fullscreen.jpg)

## Stack

- Kotlin 2.2 and Jetpack Compose with Material 3
- [Filament](https://github.com/google/filament) and glTF for the 3D car
- [MapLibre Native](https://github.com/maplibre/maplibre-native) with OpenFreeMap vector tiles for the map
- AndroidX DataStore for settings, kotlinx.serialization, and coroutines
- Weather from Open-Meteo, geocoding from Nominatim and Photon, routes from OSRM, speed limits from OpenStreetMap through Overpass
- Gradle with a version catalog; minSdk 26, targetSdk 35; JUnit unit tests

## How it's built

- `ui/` holds the Compose screens: home, car, apps, settings and setup, plus the rail, bottom bar and quick panel. `ui/car/` draws the 3D car with Filament and steps the render quality down on units whose graphics chip cannot keep up.
- `car/` is the vehicle side. `ObdLink` talks to the plug and `Obd` parses the standard readings (engine speed, road speed, coolant, fuel level, hybrid battery, air flow, fuel rate). `CarRepository` keeps the live values and trip totals. The energy-flow mode is worked out from engine speed and road speed, so it is an estimate.
- `status/` covers weather, daylight, connectivity, Wi-Fi, speed limit, drive time and speed-linked volume. `media/` reads the active player through a notification listener. `launch/` starts apps, remembers recent ones and revives the home screen.
- The car model and its shaders live in `app/src/main/assets/car3d/`. `tools/car3d/` has the Blender script that builds the model from its source mesh, and the shader sources are in `app/src/main/materials/`.
- The parsing, trip, range, reminder, volume and layout rules are plain functions with unit tests in `app/src/test/`.

## Run locally

You need JDK 17 and the Android SDK with platform 35. Open the project in Android Studio, or from a terminal:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/`. Install it with `adb install`. A debug build also includes a test activity that makes the car screen replay a made-up drive, so the 3D car can be tried without an OBD plug.

For a signed release build, put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in a `keystore.properties` file in the project root (it is git-ignored) and run `./gradlew assembleRelease`. `INSTALL.md` covers installing on the head unit, pairing the OBD plug and the optional device-owner mode.

## Licence

Copyright © 2026 Redjon Mezani. All rights reserved. The source is published so it can be read and evaluated; no licence to use, copy, modify or distribute it is granted. See [LICENSE](LICENSE).
