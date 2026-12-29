# Cluck Horizon: Special Delivery

An arcade shooter for Android. You are a courier with one parcel, a soup-powered ship and eight
sectors of badly behaved poultry between you and the address on the label.

- 8 sectors, each with 5 named formations and a commander: 48 encounters
- 4 kitchen-grade weapons, missiles, crates and rations to catch
- Progress is saved at the start of every encounter; opened sectors can be replayed from the title
- Android 7.0 (API 24) or newer, landscape, phones and tablets
- Offline. No ads, no accounts, no tracking. The only permission is vibration.

**Download:** the signed APK is on the [latest release](https://github.com/VeigaPunk/cluck-horizon/releases/latest).
Open it on your phone and allow installing from that source when Android asks.

![Title screen](docs/title.jpg)

| | |
|---|---|
| ![Storm Front](docs/sector-storm-front.jpg) | ![Rooster Regent](docs/commander-rooster-regent.jpg) |
| ![Convoy Queen](docs/commander-convoy-queen.jpg) | ![Choose a route](docs/sectors.jpg) |

## Controls

| | Move | Fire | Missile | Pause |
|---|---|---|---|---|
| Drag (default) | drag anywhere; the ship copies the movement | automatic, or while touching (setting) | round button | top right |
| Stick | floating stick under the steering thumb | FIRE button | round button | top right |
| Keyboard | arrows or WASD | Space or Z | X or Shift | Esc or P |
| Gamepad | left stick or D-pad | A | B or X | Start |

Settings: music and sound volume, drag or stick, automatic fire, vibration, less motion, and the side
the buttons sit on. Menus work with touch, keyboard and gamepad.

## iPhone and iPad

The same game runs on iOS 16 and newer from `ios/`. `ios/web/build.sh` compiles the Android app's own Kotlin to
JavaScript, with a small stand-in for the parts of Android it uses, and a small Swift app shows the result.
It is not on the App Store. Install the `.ipa` with [SideStore](https://sidestore.io), AltStore or Sideloadly, which
sign it with your own Apple ID. With a free Apple ID the signature lasts 7 days, and SideStore and AltStore renew it.

The `iOS` workflow builds the `.ipa` on a GitHub Mac (artifact `cluck-horizon-ipa`), checks it and plays the game in an iPhone
simulator. It has not been tried on a physical iPhone yet.

## Build

You need JDK 17 or newer and the Android SDK (platform 36). Point `ANDROID_HOME` at the SDK, then:

```
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk
```

Release builds are signed with the key named in `keystore.properties` (`storeFile`, `storePassword`,
`keyAlias`, `keyPassword`), which is never committed. Without that file the build uses the debug key.

## How it is put together

| Package | What it does |
|---|---|
| `sim` | The rules. Pure Kotlin, no Android, fixed 120 Hz steps, seeded and deterministic. Balance numbers live in `Tuning.kt`, sectors in `Content.kt`. |
| `render` | Draws the simulation on a `Canvas`. Art is drawn by code once per window size and cached as bitmaps. |
| `audio` | Synthesizes every effect and tune; plays effects with `SoundPool` and music through a streaming `AudioTrack`. |
| `ui` | The view and frame loop, screens, touch, keys, gamepad, saved data. |

## Verification

```
./gradlew assembleDebug testDebugUnitTest assembleRelease lintRelease
./gradlew testDebugUnitTest -Dcluck.shots=/some/folder    # also keeps pictures, sounds and logs
```

No device is needed. The tests cover:

- **Rules**: an autopilot that uses only the player's controls finishes the full campaign on several
  seeds; a clumsy one still clears every sector; doing nothing loses in sector 1. Checkpoints, damaged
  saves, caps, respawn, commander warnings, pause and determinism have their own tests.
- **Sound**: every effect and tune is audible, finite and free of clipping.
- **Pictures**: every screen, sector and commander is rendered through the real game code at several
  window sizes, with a camera cutout, in both control modes and left-handed.
- **App**: the real activity runs through its lifecycle on four Android versions with dispatched touch
  and key events, resizes, focus loss and a relaunch.

These run on Robolectric. They do not replace playing on a real phone, where frame rate, touch feel and
sound should be judged.

## Originality

The setting, characters, text, art, sound, music and formations are original to this project. All art is
drawn by code and all audio is synthesized by code in this repository. No assets were downloaded, and
the app ships no library besides the Kotlin standard library.

Original game design: ds4cc / VeigaPunk. Android edition built with Claude.
