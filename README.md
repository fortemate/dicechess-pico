# Dice Chess for PICO

Roll three dice, move the matching pieces and capture the king. A pawn can open a line for a queen **on the same turn**. The order of the moves matters.

This is Fortemate’s Kotlin prototype for the PICO Space Program. You can play White against a bot or watch two bots play. The classic set pairs maple and walnut squares with original turned pieces and a felt dice tray.

![Classic chess set at the starting position with a flat, symmetrical walnut frame](docs/classic.png)

## Learn to play

Choose **Learn to play** on the welcome screen or main menu. Thinkle guides you through six short lessons on the actual board. Tap a die or **Roll dice** to start. Practice rolls are fixed. In a real match the dice use physics.

Lessons open with the board and dice tray both tilted 60° toward you and the teaching panel upright. The tray stays level in table view and in every real match. **Switch to table view** uses your saved Tabletop setup with a raised teaching panel. **Switch to front view** brings the lesson back up. Both keep your current roll and selection. Leaving the lesson restores your usual game layout.

Choose any highlighted piece and tap a mint dot or a coral capture ring. The panel offers one example at a time if the board is hard to reach. Use **Back** to undo a selection. The lessons cover spending three dice, blocked pieces, opening a path, passing, capturing a pawn and taking the king. **Play white** starts a fresh game after the last lesson. **Main menu** leaves the tutorial at any time.

## Play

Testing on a PICO headset? Follow the [10–15 minute playtest](docs/headset-playtest.md) and send us your observations.

Read the [board coordinates](docs/coordinates.png) from White’s side. Files run from a to h left to right, and ranks run from 1 to 8 from near to far. Both pairs of opposite edges show the same labels.

Open **How to play** for a two-page guide. Select **Play white**, then tap any die in the tray or press **Roll dice**. Match the dots on a die to the number on a card. The large symbol shows which piece it controls. Ready cards have a mint border, selected cards turn gold, blocked cards dim, and used cards also shrink. Tap a ready die in the tray or on the panel to highlight its playable pieces. You can also select a highlighted piece directly. It lifts, and the matching die turns gold. Mint dots show open destinations and coral circles show captures. Tap anywhere on the destination square to move or **Back** to clear the selection. The side panel offers the same choices.

Hover over a piece to highlight it. Tap the piece anywhere from its base to its top, or tap the exposed part of its square. A blue outline marks the square being pressed. An unavailable square keeps the current selection and briefly shows its coordinates on the panel. Castling moves the king and rook together and uses both dice.

Dark dice are spent. Grey dice are blocked for now. Check them again after moving a piece, as a newly opened line can make another die playable.

The engine offers moves that lead to a legal turn. Use as many dice as possible unless you capture the king first. A blocked roll passes automatically. Choose **Exit game** and then **Leave** to discard the current game. **Keep playing** or the next board selection cancels the request.

## Game sounds

Tap **Sound** below the panel to cycle through **On**, **Low** and **Off**. The setting is saved on this device and also applies to the lessons and bot matches.

The dice sound comes from the tray. A soft tap confirms a piece selection and a knock marks its landing square. Captures and castling have their own sounds. In a game against the bot, listen for a cue when you can roll again. The board and panel show all the same information with sound off.

Pausing stops active sounds. The pending roll or move resumes when the app returns to the foreground. In **Watch bots**, the same victory sound plays for either winner.

## Board settings

Open **Placement** below the side panel before or during a match. **Tabletop** starts with a flat 51 cm board and a 30 cm tray on the same virtual plane, **Comfort** starts at a 20° tilt and [**Focus**](docs/focus.png) brings a larger board 15 cm closer at 65°. For Tabletop, look down from above or increase the tilt to see past the pieces.

Use **Panel tilt** to lean the controls back from upright (0°) to 65° in 5° steps. Tabletop starts at 35°. Comfort and Focus start upright. The angle previews immediately, even during a roll. The app remembers it separately for each preset. **Reset** restores the preset's panel angle. **Recenter** keeps your angle. Lessons use their own panel positions.

In **Tabletop**, choose **Adjust table** to unlock calibration. **Side** shifts the set up to 30 cm left or right. **Recenter** restores the default offsets and rotation within the app while preserving size and tilt. **Lock table** protects your calibration.

Move both objects together using **Height** (±20 cm in 1 cm steps) and **Distance** (15 cm closer to 10 cm farther in 5 cm steps). **Rotation** turns them around their shared midpoint in 5° steps up to 45° either way. Placement is manual. The app does not detect furniture. Changes during a roll wait for the simulation to finish.

**Board size** (80–115%) and **Board tilt** (0–65°) adjust the board in steps of 5% and 5°. The tray stays level. Each preset remembers its own changes on this device. **Reset** restores the selected preset, preserving table calibration in Tabletop. **Done** returns to the game. Board taps are disabled during setup, but bots continue playing.

## Build from source

Use JDK 17, Git, Android SDK Platform 37.1 and Android SDK Build-Tools 37.0.0. Set ANDROID_HOME to your SDK directory and start an arm64 PICO emulator. Review the [PICO SDK terms](https://developer.picoxr.com/document/distribute/sdk-license-terms/) before resolving the SDK dependencies. Gradle downloads the dependencies on the first build.

```sh
git clone https://github.com/fortemate/dicechess-pico.git
cd dicechess-pico
./gradlew :app:spotlessCheck :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.fortemate.dicechess.pico/com.fortemate.picochess.platform.LaunchActivity
```

Use **Watch bots** for a hands-free game. To see the settled rolls, moves and sound cues, run `adb logcat -s DiceLab FortemateGame FortematePlay FortemateAudio`.

### Optional wooden sounds for local testing

The default build includes all 13 effects. Fortemate developers with access to the private sound pack can replace the six board and tray recordings in a debug build. Use Python 3.9+ and FFmpeg.

```sh
python3 tools/wood_audio.py ../dicechess-assets
./gradlew -PwoodAudio=true :app:assembleDebug
```

The converter checks the source MP3s against the asset manifest and writes mono 48 kHz WAVs and the pack notice under the ignored `app/.gradle/woodAudio` directory. Keep these builds local. Omit the property to restore the default mix. Release builds always use the bundled CC0 clips.

## Code quality

Run `./gradlew :app:lintDebug` to check the Android app locally. Open
`app/build/reports/lint-results-debug.html` to review the findings. Android CI
keeps the `android-lint` artifact for 14 days, including when lint reports errors.

Qodana Community for Android runs separately on pull requests, pushes to
`main` and manual Android CI runs. It scans the full project using the
`qodana.recommended` profile in [qodana.yaml](qodana.yaml). Download
`qodana-report` from the workflow run within 14 days to inspect the SARIF file.
Findings are advisory. A failed scan or a missing report fails the job.
Qodana 2026.3 needs experimental support for AGP 9.5.3. To reproduce the scan
locally with Docker and the Qodana CLI, run the following command. No Qodana
Cloud token is required.

```sh
qodana scan --property=gradle.ide.support.future.agp.versions=true
```

## Tabletop camera recovery (emulator only)

Set up the view first, with downward pitch and no yaw or roll. Use one connected
PICO emulator with the game in the foreground. From a shell with Python 3.9+,
`adb` and `pico-cli` on PATH, run the guard before playing.

```sh
python3 tools/camera_guard.py
# For an alternate build, append --package followed by its application ID.
```

Android CI runs the camera recovery tests before the Gradle build. To run the
same tests locally from the repository root, you only need Python 3.9+.

```sh
(cd tools && python3 -B -m unittest -v test_camera_guard)
```

The guard remembers the starting view. It watches for a fresh `RECENTER_CAMERA`
event or a direct jump from that view to a level pose near the original position
or origin. It waits for two identical readings, skips recording and background
apps, and logs `VERIFIED` after checking the new pose. Stop it with Ctrl+C
before changing the intended view. It also exits on a logged game end or process
exit. No camera control runs in the APK.

## Diagnosing dice retries

`DiceLab` reports the number of consecutive stable comparisons and the final
sample for each die in local tray coordinates, with the lift removed. A flat
die has center Y near -0.0975. Face 0 means no face pointed sufficiently
upwards. An empty reason list describes only the last comparison. All three
dice must pass together for five consecutive comparisons. A timeout retries
the complete roll, up to five attempts in total. In `Retry 2 / 1`, 2 is the
turn number and 1 is the failed attempt.

## Updating locked dependencies

The root `gradle.lockfile` tracks the app's compile and runtime classpaths for the variants built in CI. The Scala bridge has its own `engine/gradle.lockfile`. After changing a dependency, regenerate both files, review the diff and run the normal CI command above without `--write-locks`.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :engine:dependencies --configuration runtimeClasspath --write-locks
```

If an older checkout compiled the engine from source, run `./gradlew clean` once to remove stale Scala classes and TASTy files before building.

## Checking toolchain upgrades

Android CI builds both debug and minified release APKs. CodeQL checks GitHub Actions and traces Kotlin compilation. A buildless Java scan cannot check the Kotlin app. Keep the Kotlin compiler within the [CodeQL extractor's supported range](https://codeql.github.com/docs/codeql-overview/supported-languages-and-frameworks/) when updating the [Gradle and AGP versions](https://kotlinlang.org/docs/gradle-configure-project.html).

After changing the toolchain, run a bot match in both debug and a locally signed, minified release build in the PICO emulator. Launching the menu alone does not initialize the Scala engine. R8 must preserve Scala 3 lazy backing fields looked up by name. With Spatial SDK 6.3.4, Lifecycle ViewModel Compose 2.11.x crashes on first composition because the spatial host lacks `LocalHostDefaultProvider`. Recheck this constraint when upgrading PICO.

Compare the three settled faces with each logged roll and replay the trace against the engine.

## What runs where

- The [existing Dice Chess engine](https://github.com/fortemate/dicechess-engine) supplies the rules and bots. The local `:engine` module exposes a small Scala bridge to Kotlin. Gradle resolves `com.fortemate:dicechess-engine_3` and its transitive rules library from Maven Central. Update the engine version in [the version catalog](gradle/libs.versions.toml).
- The PICO client creates the board and pieces from geometry, simulates three dice in a tray and reads their upper faces once they settle. The bot seed controls tie breaking. Physics can produce a different game each run.
- Each piece has a convex input target that follows its position. A shared surface under the pieces maps other taps into board coordinates. Thanks to the PICO developer community for suggesting this approach.

The JVM tests replay recorded games and check move selection, castling, blocked rolls and board coordinates. They cannot validate headset ergonomics. Tested on the PICO 6.3.1 emulator on Apple silicon. Headset testing is pending.

For a longer local replay with deterministic seeds, run the following command. This tests the choice logic against the engine without launching the emulator.

```sh
PICO_REPLAY_GAMES=1000 ./gradlew :app:testDebugUnitTest --tests '*PlayerReplayTest' --rerun
```

## Licensing and origin

Fortemate source is licensed under [AGPL-3.0-only](LICENSE). The engine retains its own license. The Android scaffold was adapted from [PICO Physics](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-Physics/tree/47fa856) under [Apache 2.0](LICENSE-APACHE). See [PICO’s copyright notice](PICO-NOTICE.txt). We changed the package, resources, dependencies and scene, replacing the domino sample with the chess client. The Gradle wrapper is distributed under Apache 2.0. PICO SDK binaries are not included.

The Thinkle portrait comes from Fortemate’s Dice Chess character set. It is reserved for Fortemate’s Dice Chess applications and excluded from the code license. See [the portrait notice](app/src/main/assets/THINKLE-NOTICE.txt). Replace it in independent forks.

Sound effects from Kenney’s Casino Audio and Interface Sounds packs are CC0. See the [sound credits and source filenames](app/src/main/assets/SOUND-NOTICE.txt).
