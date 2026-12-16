# Interactive Map

Offline interactive game maps for Android. Browse pins, filter them, and track what you have found, with no internet connection once the map databases are installed.
No ads, no paywall, just the maps

> Personal, unofficial project. Not affiliated with or endorsed by any game publisher or map website.

## Features

- 38 game maps, fully offline
- Pins, category filters and search
- Mark locations as found, with progress saved per game
- Home screen in 1-column or 2-column view, with favourites
- Reorganise the game list by drag and drop
- "NEW" band on games added by an update
- Export / import the save of a single game (`.json`), or all games (`.zip`)
- Download, pause, resume or cancel each game's database, or download every missing one at once
- Optional hourly update check

## Install

1. Go to the [Releases](../../releases) page and download `interactive_map.apk`.
2. Allow installing from unknown sources if Android asks.
3. Open the app and download the databases you want from a game's page.

Requires Android 7.0 (API 24) or later. Each game is a separate database file. 
If you install multiples games, please note that the size of the files can be large


## Build from source

Requirements: JDK 17+, Android SDK (platform 34, build-tools 34.0.0), Gradle 8.7.

```bash
export ANDROID_HOME=/path/to/android-sdk
gradle assembleDebug          # app/build/outputs/apk/debug/
gradle assembleRelease        # unsigned, sign it with apksigner
```

The `tools/` folder holds the scripts used to pack a game into a `.db` (`pack-data.py`) and to sync the game sites into the app (`sync-assets.sh`).

## Updates

The app can check this repository's latest release for a newer version, every hour (on by default) or on demand from **Settings > Updates**.

## AI usage 
This project was made entierly with ai, i had acces to a premium model and i wanted to test the limit of the said model
(i don't have acces to it anymore so i will do everything by hand as of now)

## Contributing

Bug reports and suggestions are welcome as issues.
