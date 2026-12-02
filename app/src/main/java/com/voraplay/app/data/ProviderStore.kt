package com.voraplay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local registry for validated add-on manifests. */
class ProviderStore(context: Context) {
    private val prefs = context.getSharedPreferences("provider_registry", Context.MODE_PRIVATE)

    fun all(): List<ProviderManifest> {
        val raw = prefs.getString("providers", "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val resources = item.optJSONArray("resources") ?: JSONArray()
                val types = item.optJSONArray("types") ?: JSONArray()
                val idPrefixes = item.optJSONArray("idPrefixes") ?: JSONArray()
                add(
                    ProviderManifest(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        version = item.optString("version").takeIf(String::isNotBlank),
                        description = item.optString("description").takeIf(String::isNotBlank),
                        resources = buildList {
                            for (j in 0 until resources.length()) add(resources.optString(j))
                        },
                        manifestUrl = item.optString("manifestUrl"),
                        types = buildList {
                            for (j in 0 until types.length()) add(types.optString(j))
                        },
                        idPrefixes = buildList {
                            for (j in 0 until idPrefixes.length()) add(idPrefixes.optString(j))
                        }
                    )
                )
            }
        }
    }

    fun save(manifest: ProviderManifest) {
        val existing = all().filterNot { it.id == manifest.id }.toMutableList()
        existing += manifest
        persist(existing)
    }

    fun remove(id: String) {
        persist(all().filterNot { it.id == id })
    }

    private fun persist(providers: List<ProviderManifest>) {
        val array = JSONArray()
        providers.forEach { provider ->
            array.put(
                JSONObject()
                    .put("id", provider.id)
                    .put("name", provider.name)
                    .put("version", provider.version)
                    .put("description", provider.description)
                    .put("resources", JSONArray(provider.resources))
                    .put("manifestUrl", provider.manifestUrl)
                    .put("types", JSONArray(provider.types))
                    .put("idPrefixes", JSONArray(provider.idPrefixes))
            )
        }
        prefs.edit().putString("providers", array.toString()).apply()
    }
}
