# VoraPlay

VoraPlay is a Kotlin + Jetpack Compose Android starter for movie and series discovery, with a Liquid Glass-inspired interface and customizable appearance.

## Current foundation

- Compose navigation: Home, Search, Library, Plugins and Settings
- Liquid Glass-inspired dark UI
- Persistent appearance preference data layer (AndroidX DataStore)
- TMDB multi-search client for movie and TV metadata\n- Poster-based search results with an in-app title detail dialog (Coil image loading)\n- IMDb ID lookup through TMDB Find API
- HTTPS JSON manifest validator for provider metadata
- Local provider registry for validated manifest metadata

## Setup

1. Open this repository in Android Studio (JDK 17+).
2. Allow Gradle sync.
3. Run the app configuration on an Android device or emulator.
4. TMDB metadata search requires your own TMDB API key. The client accepts it at runtime; the API-key settings UI is still to be connected.

## Current limitations

This is an in-progress starter, not a finished streaming client. The metadata client and persistence/provider data layers are foundations that still need to be connected to their Compose screens and covered by tests. Catalogue pagination, a full home discovery feed, persistent secure TMDB-key storage, and Media3 playback remain future milestones. Poster loading and title detail previews are now connected to the search results.

The manifest validator reads HTTPS JSON metadata only. It does not execute remote JavaScript, fetch provider stream results, or resolve/play stream URLs. Integrate only providers and playback sources you are authorized to access. Review provider permissions, privacy practices, and content rights before enabling any integration.

## Stack

- Kotlin
- Jetpack Compose / Material 3
- AndroidX DataStore Preferences
- TMDB API (user-supplied key)
