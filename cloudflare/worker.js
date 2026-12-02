const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "public, max-age=300"
};

function allowed(path) {
  return (
    /^\/3\/trending\/(all|movie|tv)\/(day|week)$/.test(path) ||
    /^\/3\/(movie|tv)\/(popular|top_rated|upcoming|now_playing|on_the_air|airing_today)$/.test(path) ||
    /^\/3\/genre\/(movie|tv)\/list$/.test(path) ||
    /^\/3\/discover\/(movie|tv)$/.test(path) ||
    /^\/3\/(movie|tv)\/\d+$/.test(path) ||
    /^\/3\/(movie|tv)\/\d+\/external_ids$/.test(path) ||
    /^\/3\/tv\/\d+\/season\/\d+$/.test(path) ||
    /^\/3\/search\/(multi|movie|tv)$/.test(path) ||
    /^\/3\/find\/tt\d+$/.test(path)
  );
}

export default {
  async fetch(request, env) {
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
    if (!allowed(path)) {
      return Response.json({ error: "Endpoint not allowed" }, { status: 404, headers: corsHeaders });
    }

    const target = new URL("https://api.themoviedb.org" + path);
    for (const [name, value] of incoming.searchParams) {
      if (name.toLowerCase() !== "api_key") target.searchParams.set(name, value);
    }
    target.searchParams.set("api_key", env.TMDB_API_KEY);

    try {
      const upstream = await fetch(target.toString(), { headers: { Accept: "application/json" } });
      return new Response(await upstream.text(), {
        status: upstream.status,
        headers: { ...corsHeaders, "Content-Type": upstream.headers.get("Content-Type") || "application/json" }
      });
    } catch {
      return Response.json({ error: "TMDB service unavailable" }, { status: 502, headers: corsHeaders });
    }
  }
};
