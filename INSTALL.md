# Installing the CT200h home screen

The file to install is `dist/CT200h-1.0.apk`.

## Before install day

1. Turn on your phone's hotspot and connect the screen to it.
2. On the screen, open the Play Store and install Spotify, YouTube Music and Google Maps if they are not there already. Sign in to each one.

## Install

1. Copy `CT200h-1.0.apk` to a USB stick.
2. Plug the stick into the screen's USB cable.
3. Open the screen's file manager, find the file on the stick and tap it.
4. If the screen asks, allow installing from this source, then tap Install.
5. Open CT200h and follow the setup steps. Every step can be skipped and changed later in settings (the bottom icon on the left).

## Making it the home screen

The first setup step opens the screen's home app setting. Choose CT200h there.

If that setting did not open, or the screen never asks which home app to use:

1. Open Android settings, then Apps, then Default apps, then Home app, and choose CT200h.
2. If your screen has no such setting, connect it to the Mac by USB, turn on USB debugging in the screen's developer options, and run this in Terminal:

   ```bash
   adb shell cmd package set-home-activity com.ct200h.launcher/.MainActivity
   ```

3. If that also fails, keep the stock home screen and open CT200h from its icon. Everything still works.

## If the music card stays empty

The music card needs "notification access". Setup opens that setting for you. If your screen has no such setting, connect the Mac as above and run:

```bash
adb shell cmd notification allow_listener com.ct200h.launcher/com.ct200h.launcher.media.MediaListenerService
```

## What needs internet

The map and the outside temperature need the hotspot. Without it the screen still works: the clock, music controls, apps and one tap navigation buttons stay available, and the map area says "Map needs internet".

## Updating

Install a newer APK the same way. Your settings are kept.

## Keep this safe

The signing key is at `~/keys/ct200h.keystore`, with its password in `~/keys/ct200h-keystore.properties`. Updates must be signed with the same key. If the key is lost, a new version has to be installed fresh and set up again.
