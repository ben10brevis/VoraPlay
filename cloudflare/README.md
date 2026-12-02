# VoraPlay TMDB Worker

This Cloudflare Worker keeps the TMDB API key on the server. Never put the key in this repository, Android source, or the APK.

## Deploy from the Cloudflare dashboard

1. Open https://dash.cloudflare.com/ and sign in.
2. Go to **Workers & Pages** and select your `voraplay-tmdb` Worker.
3. Open **Edit code**.
4. Replace the complete editor contents with [`worker.js`](./worker.js).
5. Deploy the Worker.
6. Under **Settings → Variables and Secrets**, confirm there is a secret named exactly `TMDB_API_KEY`. Keep its value private.

## Verify

Open `https://YOUR-WORKER-URL/3/trending/all/week?language=en-US`. A JSON response containing trending titles means the Worker is connected. If you see `Backend is not configured`, check that the secret is attached to this Worker and deployed.

## Security notes

- The secret is injected through the module Worker's `env.TMDB_API_KEY` binding and is never returned to the app.
- Only read-only TMDB metadata endpoints are allowed.
- No stream extraction, playback URL resolution, or remote code execution is implemented.
- Public CORS is enabled for app access. For a public production release, add rate limiting and an app-specific access policy.
