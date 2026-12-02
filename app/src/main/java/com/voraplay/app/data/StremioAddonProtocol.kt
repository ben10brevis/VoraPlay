package com.voraplay.app.data

import android.net.Uri
import java.net.URI

/**
 * Builds Stremio HTTP resource paths while preserving configured path segments.
 * For example, /{encoded-config}/manifest.json becomes
 * /{encoded-config}/stream/movie/{id}.json without decoding the config segment.
 */
object StremioAddonProtocol {
    private val supportedResources = setOf("catalog", "meta", "stream", "subtitles")

    fun resourceUrl(
        manifestUrl: String,
        resource: String,
        type: String,
        itemId: String
    ): String {
        require(resource in supportedResources) { "Unsupported add-on resource." }
        require(type.matches(Regex("[A-Za-z0-9_-]+"))) { "Invalid content type." }
        require(itemId.isNotBlank()) { "Content ID is required." }

        val uri = URI(manifestUrl.trim())
        require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS add-ons are supported." }
        require(uri.rawUserInfo == null && !uri.host.isNullOrBlank()) { "Invalid add-on URL." }
        val rawPath = uri.rawPath.orEmpty()
        require(rawPath.endsWith("/manifest.json", ignoreCase = true)) {
            "Manifest URL must end in /manifest.json."
        }

        val basePath = rawPath.removeSuffix("manifest.json").trimEnd('/')
        val encodedId = Uri.encode(itemId)
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "${uri.scheme}://${uri.rawAuthority}$basePath/$resource/$type/$encodedId.json$query"
    }

    fun supports(manifest: ProviderManifest, resource: String, type: String): Boolean {
        if (resource !in manifest.resources) return false
        return manifest.types.isEmpty() || type in manifest.types
    }
}
