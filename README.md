# Dice Chess for PICO

Roll three dice, move the matching pieces and capture the king. A pawn can open a line for a queen **on the same turn**. The order of the moves matters.

This is Fortemate’s Kotlin prototype for the PICO Space Program. You can play White against a bot or watch two bots play. The classic set pairs maple and walnut squares with original turned pieces and a felt dice tray.

![Classic chess set at the starting position with a flat, symmetrical walnut frame](docs/classic.png)

## Play

Read the [board coordinates](docs/coordinates.png) from White’s side. Files run from a to h left to right, and ranks run from 1 to 8 from near to far. Both pairs of opposite edges show the same labels.

Open **How to play** for a two-page guide. Select **Play white**, then tap any die in the tray or press **Roll dice**. Each face corresponds to a piece, from 1 for a pawn through knight, bishop, rook and queen to 6 for a king. Tap a ready die in the tray or on the panel to highlight its playable pieces. You can also select a highlighted piece directly. It lifts, and the matching die turns gold. Mint dots show open destinations and coral circles show captures. Tap anywhere on the destination square to move or **Back** to clear the selection. The side panel offers the same choices.

Hover over a piece to highlight it. Tap the piece anywhere from its base to its top, or tap the exposed part of its square. A blue outline marks the square being pressed. An unavailable square keeps the current selection and briefly shows its coordinates on the panel. Castling moves the king and rook together and uses both dice.

Dark dice are spent. Grey dice are blocked for now. Check them again after moving a piece, as a newly opened line can make another die playable.

The engine offers moves that lead to a legal turn. Use as many dice as possible unless you capture the king first. A blocked roll passes automatically. Choose **Exit game** and then **Leave** to discard the current game. **Keep playing** or the next board selection cancels the request.

## Board settings

Open **Board settings** below the side panel, including during a match. **Tabletop** lays the board flat, **Comfort** keeps the original 55° tilt and [**Focus**](docs/focus.png) brings a larger board 15 cm closer at 65°. For Tabletop, look down from above or increase the tilt to see past the pieces.

Adjust size (80–115%), distance (15 cm closer to 10 cm farther than the original position) and tilt (0–65°) in steps of 5%, 5 cm and 5°. Each preset remembers its own changes on this device. **Reset** restores the selected preset. **Done** returns to the game. Board taps are disabled during setup, but bots continue playing.

## Build from source

Use JDK 17, Git, Android SDK Platform 37.1 and Android SDK Build-Tools 37.0.0. Set ANDROID_HOME to your SDK directory and start an arm64 PICO emulator. Review the [PICO SDK terms](https://developer.picoxr.com/document/distribute/sdk-license-terms/) before resolving the SDK dependencies. Gradle downloads the dependencies on the first build.

```sh
git clone https://github.com/fortemate/dicechess-pico.git
cd dicechess-pico
./gradlew :app:spotlessCheck :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.fortemate.dicechess.pico/com.fortemate.picochess.platform.LaunchActivity
```

Use **Watch bots** for a hands-free game. To see the settled rolls and moves, run `adb logcat -s DiceLab FortemateGame FortematePlay`.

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
