# VoraPlay Android starter

A Kotlin + Jetpack Compose UI starter for a customizable movie and series discovery app.

## Included
- Home, Search, Library, Plugins & Add-ons, Settings navigation
- Liquid Glass-inspired translucent cards and dark theme
- Appearance controls: Liquid Glass, Frosted Glass, AMOLED, Material You
- Accent, blur, motion, card density, poster size, grid, language, navigation and playback preference UI
- IMDb-ID-first search UI concept
- Repository validation UI placeholder

## Build
Open this folder in Android Studio (JDK 17+), allow Gradle sync, then run the `app` configuration on an Android device.

## Important implementation status
This is a UI starter, not a finished streaming client. The repository validation, catalogue APIs, IMDb/TMDB metadata, persistent settings, provider adapters and playback are intentionally left as implementation tasks. Only connect sources you are authorized to use. Do not treat an arbitrary manifest as trusted: validate its schema, permissions, network destinations and content rights before enabling it.
