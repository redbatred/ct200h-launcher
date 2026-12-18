# Installing the CT200h home screen

The file to install is the signed release APK from `./gradlew assembleRelease`. This guide calls it `CT200h-1.0.apk`.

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

## Connecting the OBD plug

1. Plug it into the socket under the dashboard, near your left knee, and switch the car on.
2. On the screen, open Android settings, then Bluetooth, and pair with the plug. If it asks for a code, try 1234 or 0000.
3. In CT200h, open settings (bottom icon on the left), tap OBD plug, allow Bluetooth if asked, and choose the plug.
4. Open the Car icon. It says "Looking for the car" for a few seconds, then shows the battery, fuel and energy flow.

Whatever your car does not report shows as "--". The energy flow is worked out from engine speed and road speed, so it is an estimate.

With the plug connected the Car screen also shows how far the fuel should take you, worked out from the tank level and what your own earlier trips used, and the 12 V battery's voltage. With the car switched on that should read about 13.5 to 14.5 V. If it drops below 11.8 V the screen says "12 V battery low": have it checked, since a weak one is the usual reason a CT200h will not start.

The trip card also shows "Electric": the share of the trip driven with the petrol engine off. It appears once the car has reported half a kilometre. The trip's time only runs while the car is on or moving, so a parked car no longer collects hours.

When it is 3 degrees or colder outside, "Ice possible" shows beside the date on every screen. That needs only the hotspot, not the plug.

When rain, snow, fog or a storm is reported where the car is, the word shows before the temperature, as in "Snow, -5° outside".

"Turn the music up at speed" in settings, under Driving, adds one volume step at 50, 90 and 120 km/h and takes them back as you slow down. It is off until you switch it on, and a level you set by hand is kept.

## What needs internet

The map and the outside temperature need the hotspot. Without it the screen still works: the clock, music controls, apps and one tap navigation buttons stay available, and the map area says "Map needs internet".

## Updating

Install a newer APK the same way. Your settings are kept.

If the home screen ever ends by itself while it is showing (a fault, or the unit running short of memory), it opens again within about a second, without the launch animation. It never pushes in front of another app you have open.

## Keep this safe

Updates must be signed with the same key as the first install, so keep the keystore and its `keystore.properties` file somewhere safe and out of the repository. If the key is lost, a new version has to be installed fresh and set up again.

## Keeping Android's own bars away (recommended)

Out of the box, swiping from the top or bottom edge shows Android's own bars over the
home screen (on recent Android, a strip of app icons along the bottom). To keep them
away, make this home screen the unit's owner and switch on its own Home and Back control.
Do this **before signing in to any Google account on the unit**, with the unit connected
to the Mac by USB. Run these three commands in order:

```bash
adb shell dpm set-device-owner com.ct200h.launcher/.AdminReceiver
```

```bash
adb shell settings put secure enabled_accessibility_services com.ct200h.launcher/com.ct200h.launcher.ShellService
```

```bash
adb shell settings put secure accessibility_enabled 1
```

To make Android's own screens (Settings and the like) dark, to sit closer to this home screen:

```bash
adb shell cmd uimode night yes
```

Then press Home once, or restart the unit.

What changes:

- Nothing of Android's shows: no pull-down, no icon strip, on this home screen or in other apps.
- On recent Android (12L and later) the unit's original home app is hidden, because it is
  what draws the icon strip. It is hidden, not removed.
- In other apps, a small Home and Back control from this home screen sits at the bottom left.
- Tap or drag down from the top of this home screen to open its own panel: notifications,
  recent apps, brightness, volume, Wi-Fi and Bluetooth on and off, sound, display.
- Every installed app still opens as usual.

**Check before driving:** open any app and confirm the Home and Back control is there and
Home brings this screen back. If it is not there, do not rely on this mode: run the undo below.

To undo everything, open the panel and choose "Android bars". That hands the bars back to
Android and un-hides the original home app. If the screen cannot be reached, this does the
same from the Mac:

```bash
adb shell dpm remove-active-admin com.ct200h.launcher/.AdminReceiver
```

If Android refuses the first command with a message about existing accounts, remove the
accounts in the unit's settings, run the command, then sign in again.

## Google Maps inside the home screen (optional)

With this switched on, "Where to?" and the Home and Work buttons show Google Maps inside
this home screen, in place of its own map, with the music and places cards still beside it. Run once
over USB, then restart the unit:

```bash
adb shell settings put global enable_freeform_support 1
```

```bash
adb shell settings put global force_resizable_activities 1
```

So that Maps appears and disappears instantly, without Android's own window animation, also run:

```bash
adb shell settings put global window_animation_scale 0
```

```bash
adb shell settings put global transition_animation_scale 0
```

Tap anything on the rail to put Maps away; it keeps running, so directions carry on.
If the unit ignores this, Maps simply opens full screen as before. To switch it off, run
the same two commands with 0 in place of 1.

To make Maps dark to match: in Google Maps tap your profile picture, then Settings, Theme,
and choose "Always in dark theme". This is a setting inside Maps and has to be done there.

### The map looks after itself

While Home is showing, the launcher keeps an eye on the map:

- If Maps is closed underneath or crashes, it is opened again within a few seconds.
- If the map's window ever ends up out of its frame (moved or resized), it is closed and opened afresh in
  the right place. This needs the owner step above, takes a second or two, and ends any route in progress.
- Tapping Home or Work sends the route into the map that is already showing, instead of a second window.
- Switches asked for in quick succession are done in turn, so you always end on the last screen you tapped.

- Only apps that can show a place on a map are offered as the navigation app, because whatever is chosen
  is shown in the map's frame.
- If any other app ever opens as a small floating window (Android does this to apps started from inside
  the map, and then remembers it), it is closed and opened again full screen. This also needs the owner step.

- When you open another app or one of Android's own screens (from the panel, a notification, the rail or
  the Apps screen), the map stands down until you come back, so nothing of the home screen is left lying
  over what you opened.

To tell where the map's window is, the "CT200h Home and Back" accessibility service looks at the list of
windows on screen. It does not read what any app is showing.

### Window buttons on the map

Android 14 draws small minimise, maximise and close buttons along the top of any app shown in a window.
The launcher hides them by making the Maps window slightly taller and covering the extra strip with its
own picture. Units on an older Android may draw a different bar that is not hidden; if you see one over
the map, tell me which Android version the unit reports.

## Making it as fast as the unit allows (recommended)

Android normally works out the fast version of an app slowly, over days of use. This command does it
all at once. Run it after installing, and again after every update:

```
adb shell cmd package compile -m speed -f com.ct200h.launcher
```

It takes under a minute and changes nothing else on the unit.

## Wi-Fi networks

With the owner step above done, "Networks" in the pull-down panel opens the launcher's own list. A saved
or open network joins on a touch; one that needs a password asks for it under its name. Without the
owner step the same button opens Android's Wi-Fi screen instead.

## Screen off

"Screen off" in the pull-down panel turns the screen black with only the time, dimmed, and lowers the
backlight as far as the unit allows. Music and navigation carry on. Touch the screen anywhere to bring it
back.

The 3D car also looks after itself: if the unit's graphics chip cannot keep it smooth, it is drawn a
little softer rather than left to stutter. Nothing needs setting.

## Drive times to Home and Work (optional)

In settings, under Places, "Show drive times to Home and Work" puts the time each drive would take from
where the car is on the Home screen's places card, such as "18 min". It is worked out without traffic,
so treat it as a guide.

It is off until you switch it on, because it sends your two addresses (once each) and the car's position
rounded to about a hundred metres to OpenStreetMap's public address and routing services. It needs the
hotspot.

Once it is on, settings shows under the switch which place on the map each address was matched to, for
example "Home is measured to: ...". Check both. A street address ("Rruga Shembull 1, Tirana") is
matched exactly. A name ("Central Library") is searched for near the car and can land on the wrong
branch or even the wrong town; if it does, type the street address instead.

## Reminders

In settings, under Reminders, you can set the month your next service, inspection and insurance fall due.
Type a month and a year, such as "03 2027". From thirty days before, a line appears beside the date
("Service due in March"); during the month it says "due this month", and after it "overdue". Save an empty
field to clear one.

Only one line shows beside the date at a time: a problem with the car comes first, then a date that is due
or overdue, then "No internet", then ice, then a date that is only coming up.

"No internet" appears once the unit has been without a connection for fifteen seconds. Touch it to open
the list of Wi-Fi networks and join the hotspot.

When that line says "Low fuel", touching it shows the fuel stations near you on the map.

## Mute

Touch the volume level in the bottom bar to silence the music; touch it again to bring it back at the
same level. The level turns grey while it is silenced.

## Touch sound

Buttons answer a touch with one short, soft click, as fitted car screens do. It follows the music volume a
little so it can be heard over it, and never gets loud. To turn it off: settings, Driving, "Click when a
button is touched". On a unit that can vibrate (most cannot), the lightest tick goes with the click and
is switched off with it. If it is too loud or too quiet on the unit, tell me and it can be retuned.
