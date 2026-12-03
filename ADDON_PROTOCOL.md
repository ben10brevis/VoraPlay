# VoraPlay Add-on Protocol

VoraPlay's primary playback source is its add-on provider system. Telegram FileBot is a separate optional source.

## Repository index

A repository index is an HTTPS JSON document containing manifest URLs:

```json
{
  "name": "Example Add-on Repository",
  "addons": [
    "https://provider.example/addon/manifest.json",
    { "manifest": "https://another.example/manifest.json" }
  ]
}
```

Relative manifest URLs are resolved against the repository index URL. A direct add-on manifest URL can also be installed without an index.

## Add-on manifest

```json
{
  "id": "org.example.voraplay",
  "name": "Example Provider",
  "version": "1.0.0",
  "description": "A provider for media the user is authorized to access.",
  "resources": ["stream"],
  "streamPath": "/stream/{type}/{id}.json"
}
```

The manifest must include `id` and `name`. The stream resource can be declared as the string `"stream"` or as an object with `"name": "stream"`.

Supported path placeholders:

- `{type}`: `movie` or `series`
- `{id}`: URL-encoded `tmdb:<TMDB_ID>`
- `{title}`: URL-encoded title
- `{year}`: URL-encoded release year
- `{tmdbId}`: URL-encoded TMDB numeric ID

For title-based providers, use a custom path such as:

```json
{
  "id": "org.example.title-search",
  "name": "Title Search Provider",
  "version": "1.0.0",
  "resources": ["stream"],
  "streamPath": "/search?title={title}&year={year}&tmdbId={tmdbId}&type={type}"
}
```

An absolute HTTPS URL can be supplied as `streamPath` or `streamUrlTemplate`. The app does not execute arbitrary JavaScript from add-ons.

## Stream response

The endpoint returns a JSON object with a `streams` array:

```json
{
  "streams": [
    {
      "name": "1080p · English",
      "title": "Example title",
      "url": "https://media.example/authorized-stream.m3u8",
      "quality": "1080p",
      "language": "English",
      "description": "HLS",
      "type": "hls",
      "mimeType": "application/x-mpegURL",
      "headers": {
        "Referer": "https://provider.example/"
      },
      "audioUrl": "https://media.example/audio.m3u8",
      "subtitles": [
        {
          "url": "https://media.example/subtitles/en.vtt",
          "lang": "en",
          "label": "English",
          "mimeType": "text/vtt"
        }
      ]
    }
  ]
}
```

Only HTTPS stream, separate-audio, and subtitle URLs are accepted. Optional `headers` are sent with media requests. `type` or `mimeType` identifies the stream format; `audioUrl` supplies a separate audio rendition; `subtitles` supplies external subtitle tracks. VoraPlay passes these fields into its shared player adapter, which configures libmpv playback, source headers, external subtitle tracks, and separate audio merging. Media3 is retained as a fallback engine.

## Current compatibility scope

This implementation supports VoraPlay's declarative HTTPS JSON manifest and stream protocol, plus the common `/stream/{type}/{id}.json` endpoint shape. It is not a drop-in JavaScript runtime for every CinemaOS or Stremio add-on: add-ons that require executable JavaScript, custom authentication flows, catalogs, or provider-specific runtimes need additional adapters before they can work. The Android player now uses the libmpv engine with a Media3 fallback. The full CinemaOS/Nuvio player interface and advanced track/subtitle controls are not yet ported.

Install only add-ons you trust and use sources you are authorized to access.
