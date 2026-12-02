package com.voraplay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local registry for validated add-on manifests. */
class ProviderStore(context: Context) {
    private val prefs = context.getSharedPreferences("provider_registry", Context.MODE_PRIVATE)

    fun all(): List<ProviderManifest> {
        val array = JSONArray(prefs.getString("providers", "[]") ?: "[]")
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val resources = item.optJSONArray("resources") ?: JSONArray()
                val types = item.optJSONArray("types") ?: JSONArray()
                val prefixes = item.optJSONArray("idPrefixes") ?: JSONArray()
                val catalogs = item.optJSONArray("catalogs") ?: JSONArray()
                add(ProviderManifest(
                    id = item.optString("id"), name = item.optString("name"),
                    version = item.optString("version").takeIf(String::isNotBlank),
                    description = item.optString("description").takeIf(String::isNotBlank),
                    resources = buildList { for (j in 0 until resources.length()) add(resources.optString(j)) },
                    manifestUrl = item.optString("manifestUrl"),
                    types = buildList { for (j in 0 until types.length()) add(types.optString(j)) },
                    idPrefixes = buildList { for (j in 0 until prefixes.length()) add(prefixes.optString(j)) },
                    catalogs = buildList {
                        for (j in 0 until catalogs.length()) {
                            val c = catalogs.optJSONObject(j) ?: continue
                            val extraArray = c.optJSONArray("extras") ?: JSONArray()
                            val extras = buildList {
                                for (k in 0 until extraArray.length()) {
                                    val e = extraArray.optJSONObject(k) ?: continue
                                    val options = e.optJSONArray("options") ?: JSONArray()
                                    add(ProviderCatalogExtra(e.optString("name"), e.optBoolean("isRequired"),
                                        buildList { for (n in 0 until options.length()) add(options.optString(n)) }))
                                }
                            }
                            add(ProviderCatalog(c.optString("type"), c.optString("id"), c.optString("name"), c.optBoolean("supportsSearch"), extras))
                        }
                    }
                ))
            }
        }
    }

    fun save(manifest: ProviderManifest) {
        persist(all().filterNot { it.id == manifest.id } + manifest)
    }
    fun remove(id: String) { persist(all().filterNot { it.id == id }) }

    private fun persist(providers: List<ProviderManifest>) {
        val array = JSONArray()
        providers.forEach { p ->
            val catalogs = JSONArray()
            p.catalogs.forEach { c ->
                val extras = JSONArray()
                c.extras.forEach { e ->
                    extras.put(JSONObject().put("name", e.name).put("isRequired", e.isRequired).put("options", JSONArray(e.options)))
                }
                catalogs.put(JSONObject().put("type", c.type).put("id", c.id).put("name", c.name)
                    .put("supportsSearch", c.supportsSearch).put("extras", extras))
            }
            array.put(JSONObject().put("id", p.id).put("name", p.name).put("version", p.version)
                .put("description", p.description).put("resources", JSONArray(p.resources))
                .put("manifestUrl", p.manifestUrl).put("types", JSONArray(p.types))
                .put("idPrefixes", JSONArray(p.idPrefixes)).put("catalogs", catalogs))
        }
        prefs.edit().putString("providers", array.toString()).apply()
    }
}
