export interface Env {
  TMDB_API_KEY: string;
}

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "public, max-age=300, s-maxage=300",
};

function isAllowedPath(path: string): boolean {
  return (
    /^\/3\/trending\/(all|movie|tv)\/(day|week)$/.test(path) ||
    /^\/3\/(movie|tv)\/(popular|top_rated|upcoming|now_playing|on_the_air|airing_today)$/.test(path) ||
    /^\/3\/genre\/(movie|tv)\/list$/.test(path) ||
    /^\/3\/discover\/(movie|tv)$/.test(path) ||
    /^\/3\/(movie|tv)\/\d+$/.test(path) ||
    /^\/3\/tv\/\d+\/season\/\d+$/.test(path) ||
    /^\/3\/search\/(multi|movie|tv)$/.test(path) ||
    /^\/3\/find\/tt\d+$/.test(path)
  );
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { headers: corsHeaders });
    }
    if (request.method !== "GET") {
      return Response.json({ error: "Method not allowed" }, { status: 405, headers: corsHeaders });
    }
    if (!env.TMDB_API_KEY) {
      return Response.json({ error: "Backend is not configured" }, { status: 503, headers: corsHeaders });
    }

    const incoming = new URL(request.url);
    const path = incoming.pathname.replace(/\/+$/, "");
    if (!isAllowedPath(path)) {
      return Response.json({ error: "TMDB endpoint is not allowed" }, { status: 404, headers: corsHeaders });
    }

    const target = new URL(`https://api.themoviedb.org${path}`);
    for (const [key, value] of incoming.searchParams) {
      if (key.toLowerCase() === "api_key") continue;
      target.searchParams.set(key, value);
    }
    target.searchParams.set("api_key", env.TMDB_API_KEY);

    try {
      const upstream = await fetch(target.toString(), {
        headers: { Accept: "application/json" },
        cf: { cacheTtl: 300, cacheEverything: true },
      });
      const body = await upstream.text();
      return new Response(body, {
        status: upstream.status,
        headers: {
          ...corsHeaders,
          "Content-Type": upstream.headers.get("Content-Type") || "application/json",
        },
      });
    } catch {
      return Response.json({ error: "TMDB service is temporarily unavailable" }, { status: 502, headers: corsHeaders });
    }
  },
};
