# VoraPlay TMDB Worker

This Cloudflare Worker keeps the TMDB API key on the server. Never put the key in this repository, Android source, or the APK.

## Deploy from the Cloudflare dashboard

1. Open https://dash.cloudflare.com/ and sign in.
2. Go to **Workers & Pages** → **Create** → **Worker**.
3. Name it `voraplay-tmdb`, create it, then open **Edit code**.
4. Replace the starter code with the contents of `worker.ts` from this folder and deploy.
5. Open the Worker **Settings** → **Variables and Secrets**.
6. Add a secret named exactly `TMDB_API_KEY` and paste your TMDB API Read Access key (v3 auth key) as its value. Save and redeploy if prompted.
7. Copy the Worker URL, usually `https://voraplay-tmdb.<your-subdomain>.workers.dev`.

## Verify

Open `<WORKER_URL>/3/trending/all/week?language=en-US` in a browser. A JSON response containing titles means the Worker is connected. If you see `Backend is not configured`, check the secret name and value.

## Security notes

- The key is injected by the Worker and is never returned to the app.
- Only read-only metadata endpoints are allowed.
- No stream extraction, playback URL resolution, or remote code execution is implemented.
- The Worker currently enables public CORS for app access. For a production release, add rate limiting and an app-specific access policy to reduce abuse.
