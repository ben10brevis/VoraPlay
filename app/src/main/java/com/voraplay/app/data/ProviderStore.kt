package com.voraplay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Simple local provider registry. Stores validated manifest metadata only.
 * Provider installation is not equivalent to trusting or executing remote code.
 */
class ProviderStore(context: Context) {
    private val prefs = context.getSharedPreferences("provider_registry", Context.MODE_PRIVATE)

    fun all(): List<ProviderManifest> {
        val raw = prefs.getString("providers", "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val resources = item.optJSONArray("resources") ?: JSONArray()
                add(
                    ProviderManifest(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        version = item.optString("version").takeIf(String::isNotBlank),
                        description = item.optString("description").takeIf(String::isNotBlank),
                        resources = buildList {
                            for (j in 0 until resources.length()) add(resources.optString(j))
                        },
                        manifestUrl = item.optString("manifestUrl")
                    )
                )
            }
        }
    }

    fun save(manifest: ProviderManifest) {
        val existing = all().filterNot { it.id == manifest.id }.toMutableList()
        existing += manifest
        val array = JSONArray()
        existing.forEach { provider ->
            array.put(
                JSONObject()
                    .put("id", provider.id)
                    .put("name", provider.name)
                    .put("version", provider.version)
                    .put("description", provider.description)
                    .put("resources", JSONArray(provider.resources))
                    .put("manifestUrl", provider.manifestUrl)
            )
        }
        prefs.edit().putString("providers", array.toString()).apply()
    }

    fun remove(id: String) {
        val array = JSONArray()
        all().filterNot { it.id == id }.forEach { provider ->
            array.put(
                JSONObject()
                    .put("id", provider.id)
                    .put("name", provider.name)
                    .put("version", provider.version)
                    .put("description", provider.description)
                    .put("resources", JSONArray(provider.resources))
                    .put("manifestUrl", provider.manifestUrl)
            )
        }
        prefs.edit().putString("providers", array.toString()).apply()
    }
}
