# Score Keep

Score keeping for card games, board games and sports. Pick a game profile, add players, and tap to score.

## Features

- **Game profiles** set up the scoreboard for each game. They control the layout, quick buttons, target score, win condition, dealer rotation and bidding rules.
  - Built in: Score Sheet, Tally Counter, 500, Hearts, Up and Down the River, Euchre, Spades, Cribbage, Rummy, Golf, Mexican Train, Darts 501, Basketball, Football, Soccer, Volleyball, Table Tennis.
  - Customize any built-in profile or build your own from scratch.
- **Four scoreboard styles**
  - *Counter*: one big tile per player. Tap the score for a point, or use quick buttons (+2, +3, TD, Loner…). Can track quarters or halves.
  - *Score sheet*: enter a whole round with a built-in keypad that handles negative numbers and sums like `15+10`. Can fill in the last player automatically when rounds add up to a fixed total, and has a one-tap "shot the moon" for Hearts.
  - *Bid & tricks*: steppers for bids (in bidding order), then tricks pre-filled from the bids. Supports exact-bid and overtrick scoring, bag penalties, and hand sizes that go up then back down.
  - *500*: choose the bidder, contract and tricks won. Scored on the Avondale schedule, including misère and slams.
- Winner detection (targets, win-by-2, lose-at, round limits, count-down to zero), undo, rematch, share results, keep-screen-on, and dark mode with dynamic color.

## Building

Requires Android Studio (or a JDK 21+) and the Android SDK. Gradle uses the JDK in `gradle/gradle-daemon-jvm.properties`.

```bash
./gradlew :app:assembleDebug        # build the APK
./gradlew :app:testDebugUnitTest    # scoring engine tests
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
- `data/`: Room database, repositories and DataStore settings
- `ui/`: Jetpack Compose screens (home, new game, game board, profiles, settings)
