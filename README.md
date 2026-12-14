# Minesweeper

An endless Minesweeper game for Android. The board goes on forever in every direction, and the screen shows 8×10 cells (8 across, 10 down) at a time so the squares are big enough to hit with a thumb.

- **Drag** to move around the board, or fling it. **⌖ Start** scrolls back to where you began; that square is tinted green.
- Your first tap is always safe and always opens an area. 15% of the cells are mines.
- **Tap** to dig, **long-press** to place or remove a flag. *Flag mode* swaps the two. Tapping a moving board only stops it.
- Tap an open number that has the right number of flags around it to open all its other neighbours at once (chording).
- The top bar shows your score (✓, the cells you've cleared), a face button that starts a new game, and the play time. Your best score is saved.
- The game is saved when you leave the app and comes back the next time you open it. The clock pauses while you're away.
- When you lose, the mines near you are shown, and flags on squares without a mine are marked ✕.
- Works on Android 10 (API 29) through Android 17 (targetSdk 37). Follows the system light/dark setting. Portrait only.

## Building

Uses the same toolchain as the other apps (`default-jdk-headless aapt dalvik-exchange zipalign apksigner android-sdk-platform-23`, plus the API 29 `android.jar`). See `../apk-volume/README.md` for the one-time setup.

```bash
./build.sh                                    # → Minesweeper.apk
KEYSTORE=/path/to/debug.keystore ./build.sh
# build.sh also copies it to /sdcard/Download/Minesweeper-v<versionCode>.apk
# and deletes older Minesweeper-v*.apk copies there
# (override the folder with DOWNLOAD_DIR=...); install it from a file manager
```

Bump `versionCode` and `versionName` in `AndroidManifest.xml` each time you install over an existing build. `versionCode` (a whole number) is the suffix of the copied file, e.g. `Minesweeper-v2.apk`.

## Project layout

```
AndroidManifest.xml        package minesweeper.app, portrait, minSdk 29 / targetSdk 37
src/minesweeper/app/
  MainActivity.java        top bar (score, new game, timer), mode + Start buttons, status, best score, save/load
  BoardView.java           draws the 8×10 window, handles drag/fling, taps and long-presses
  Board.java               endless rules: mines from a hash of (seed, x, y), flood fill, chording, save format
                           (no Android code)
res/                       app name + launcher icon
tools/make_icon.py         regenerates the icons
build.sh                   build script
```

To change the mine density, edit `Board.DENSITY`. To show more or fewer cells, edit `BoardView.COLS` and `BoardView.ROWS`. If you change how mines are placed, bump `Board.VERSION` so old saved games are dropped instead of loading onto a different board.

## Development notes

- Compiled against API 29: only call APIs that exist in API 29. No lambdas (dx rejects `invokedynamic`), so use anonymous classes. Java only, no AndroidX.
- targetSdk 35+ is edge-to-edge, so the root view uses `setFitsSystemWindows(true)`.
- `Board.java` uses no Android classes, so you can test it with plain `javac`/`java`.
