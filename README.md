# VoraPlay

VoraPlay is an Android movie and series discovery app built with Kotlin and Jetpack Compose. It combines a Liquid Glass-inspired interface, TMDB metadata, a personal watchlist, and playback of the owner's authorized private Telegram document library through FileBot.

## Features

- Home, Search, Add-ons, Library, and Settings navigation.
- Add-on-first playback: install HTTPS manifest URLs or repository indexes, enable/disable providers, refresh manifests, discover streams from title details, and play selected streams in the built-in libmpv-first player, with Media3 fallback.
- Telegram FileBot remains an optional secondary source in title details.
- Liquid Glass-inspired dark interface and appearance customizations.
- TMDB movie and series discovery, search, artwork, ratings, synopsis, cast, and episode details.
- Optional private Telegram document search through the authenticated FileBot API.
- Shared CinemaOS/Nuvio-style libmpv-first player for add-on and FileBot streams, with request headers, external subtitles, separate audio tracks, hardware-decoding preference, and Media3 fallback.
- FileBot connection URL and API key stored with Android Keystore-backed encrypted preferences.
- Supports Telegram documents up to 4 GiB, subject to Telegram and hosting limits.

## Android setup

1. Open the project in Android Studio with JDK 17+.
2. Allow Gradle sync and run the app on a device or emulator.
3. Open VoraPlay → Settings → Private Telegram Library.
4. Enter your deployed FileBot HTTPS base URL and the API key configured on that FileBot host.

TMDB metadata is served through the configured Cloudflare Worker. The TMDB API key remains on the Worker and is not embedded in the APK.

## FileBot backend setup

Follow [VORAPLAY_INTEGRATION.md](https://github.com/ben10brevis/filebot/blob/feature/voraplay-api/VORAPLAY_INTEGRATION.md) in the FileBot repository.

The FileBot host must be deployed with `VORAPLAY_API_KEY` set, and its Telegram streaming clients must have access to the configured private storage channel. The channel's documents must already be indexed by FileBot.

## Playback flow

1. VoraPlay discovers a title through TMDB.
2. The primary Play action asks enabled add-ons for streams using the title's TMDB ID, title, year, and media type.
3. The user selects a source and VoraPlay opens it in the built-in Media3 player.
4. Telegram is available separately as an optional secondary source; it searches the user's own configured FileBot library.

See [ADDON_PROTOCOL.md](ADDON_PROTOCOL.md) for repository, manifest, and stream-response formats.

The API key is sent only to the configured HTTPS FileBot backend. The returned stream URL is a bearer-style link and should be treated as private.

## Build stack

- Kotlin 17 / Jetpack Compose / Material 3
- libmpv Android binding (primary playback engine)
- AndroidX Media3 ExoPlayer (fallback playback engine)
- AndroidX DataStore Preferences
- AndroidX Security Crypto
- TMDB metadata through Cloudflare Workers
- HTTPS JSON add-on manifests and stream endpoints
- FileBot FastAPI + Telethon/Pyrofork streaming backend

## License

VoraPlay is distributed under the GNU General Public License v3. See [LICENSE](LICENSE).

## Limitations

- The player now uses a libmpv-first decoding path with Media3 fallback. The complete CinemaOS/Nuvio player UI, advanced track controls, subtitle styling, and full engine failover behavior are not yet ported.
- The FileBot integration still requires deployment configuration on your FileBot host.
- Large-file playback depends on your hosting provider's outbound bandwidth, memory, request duration, and Telegram transfer availability.
- Only media you own or are authorized to access should be stored and played through this integration.
