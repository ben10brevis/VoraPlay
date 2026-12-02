# VoraPlay

VoraPlay is a Kotlin + Jetpack Compose Android app starter for movie and series discovery, with a Liquid Glass-inspired interface and customizable appearance.

## Current features

- Home, Search, Library, Plugins and Settings navigation
- Liquid Glass-inspired dark interface and appearance preferences
- TMDB trending, popular movies, popular series and genre discovery
- Movie and series search, including IMDb ID lookup through TMDB
- Poster artwork, ratings, year and synopsis previews
- HTTPS JSON manifest metadata validation and local provider registry
- TMDB API key entry in Settings, stored locally with Android Keystore-backed encrypted preferences

## Setup

1. Open the repository in Android Studio with JDK 17+.
2. Allow Gradle sync and run the app on an Android device or emulator.
3. Create a TMDB API key in your TMDB account's API settings.
4. Open VoraPlay → Settings → Metadata and enter your key. It is stored encrypted on the device; do not put it in source code or commit it to GitHub.

## Current limitations

This is an in-progress discovery app, not a finished streaming client. Full cast/crew detail pages, a persistent watchlist, catalogue pagination, and playback integration are still under development.

The manifest validator reads HTTPS JSON metadata only. It does not execute remote JavaScript, fetch provider stream results, or resolve/play stream URLs. Integrate only providers and playback sources you are authorized to access. Review provider permissions, privacy practices, and content rights before enabling any integration.

## Stack

- Kotlin
- Jetpack Compose / Material 3
- AndroidX DataStore Preferences
- AndroidX Security Crypto
- TMDB API (user-supplied key)
