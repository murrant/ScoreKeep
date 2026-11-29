# Score Keep

Score keeping for card games, board games and sports. Pick a game profile, add players, and tap to score.

## Features

- **Game profiles** set up the scoreboard for each game. They control the layout, quick buttons, target score, win condition, dealer rotation and bidding rules.
  - Built in: Score Sheet, Tally Counter, 500, Hearts, Up and Down the River, Euchre, Spades, Cribbage, Rummy, Golf, Mexican Train, Darts 501, Basketball, Football, Soccer, Volleyball, Table Tennis.
  - Customize any built-in profile or build your own from scratch.
- **Four scoreboard styles**
  - *Counter*: one big tile per player. Tap the score for a point, or use quick buttons (+2, +3, TD, Loner…). Can track quarters or halves.
  - *Score sheet*: enter a whole round with a built-in keypad that handles negative numbers and sums like `15+10`. Profiles can add one-tap values (darts 60/100/180, golf 2–7). Can fill in the last player automatically when rounds add up to a fixed total, and has a one-tap "shot the moon" for Hearts.
  - *Bid & tricks*: steppers for bids (in bidding order), then tricks pre-filled from the bids. Supports exact-bid and overtrick scoring, bag penalties, nil bids (a bid of 0, or a partner's nil in team games), and hand sizes that go up then back down.
  - *500*: choose the bidder, contract and tricks won. Scored on the Avondale schedule, including misère and slams.
- **Quick to set up**: search games or pick a recent one, tap recent players to fill seats, choose who deals first, and list who's on each team.
- **Easy to fix mistakes**: undo and redo from a snackbar, long-press any quick button to subtract it, and tap a round to edit or delete it (with undo).
- Winner detection (targets, win-by-2, lose-at, round limits, count-down to zero), rematch (the deal passes left), share results, keep-screen-on, and dark mode with dynamic color.

## Building

Requires Android Studio (or a JDK 21+) and the Android SDK. Gradle uses the JDK in `gradle/gradle-daemon-jvm.properties`.

```bash
./gradlew :app:assembleDebug        # build the APK
./gradlew :app:testDebugUnitTest    # scoring engine tests
```

To check the shrunk (R8) release build on a device, installed beside the debug app as "Score Keep (R8)":

```bash
./gradlew :app:installReleaseTest
```

Release signing reads `keystore.properties` (git-ignored) in the project root when it exists:

```properties
RELEASE_STORE_FILE=/path/to/keystore
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

## Code layout

- `model/`: profiles, built-in profiles and the scoring engine (plain Kotlin, unit tested)
- `data/`: Room entities, DAOs and database (schemas exported to `app/schemas`), repositories, DataStore settings
- `ui/`: Jetpack Compose screens, one package each for home, new game, game board, profiles and settings, plus shared `components` and `theme`

## Publishing

See [store/README.md](store/README.md) for the Play Store bundle, listing text, graphics and console checklist.
