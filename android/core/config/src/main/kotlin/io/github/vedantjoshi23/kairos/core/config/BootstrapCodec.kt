package io.github.vedantjoshi23.kairos.core.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * The bootstrap file format, version 1 (ADR-0009; STD-SECURITY rule 4): source endpoints
 * only, never styles or secrets.
 *
 * ```json
 * { "version": 1,
 *   "apiBaseUrl": "https://whisperingorion.duckdns.org/",
 *   "tileUrl": "https://tiles.openfreemap.org/planet",
 *   "glyphUrl": null,
 *   "demUrl": "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png" }
 * ```
 *
 * Other keys are ignored, so a style in the file is never read (DOM-MAP Invariant 5). The
 * file is an untrusted hint: [decode] checks shape only, and [ConfigResolver] decides
 * whether the endpoints are acceptable.
 */
object BootstrapCodec {
    const val VERSION = 1

    /** The bootstrap file is a few hundred bytes; anything larger is not one. */
    const val MAX_BYTES = 16 * 1024

    /** The config in [text], or null if it is not a version-1 bootstrap file. Never throws. */
    fun decode(text: String): BootstrapConfig? {
        val root = parse(text) ?: return null
        return if (versionIsSupported(root)) fromJson(root) else null
    }

    fun encode(config: BootstrapConfig): String = buildJsonObject {
        put("version", VERSION)
        put("apiBaseUrl", config.apiBaseUrl)
        put("tileUrl", config.tileUrl)
        put("glyphUrl", config.glyphUrl)
        put("demUrl", config.demUrl)
    }.toString()

    private fun parse(text: String): JsonObject? = if (text.length > MAX_BYTES) null else runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()

    /** A file without a version is read as version 1. */
    private fun versionIsSupported(root: JsonObject): Boolean = when (val version = root["version"]) {
        null -> true
        is JsonPrimitive -> version.intOrNull == VERSION
        else -> false
    }

    private fun fromJson(root: JsonObject): BootstrapConfig? {
        val glyph = root.string("glyphUrl")
        val glyphValid = root["glyphUrl"].let { it == null || it is JsonNull || glyph != null }
        val required = listOf("apiBaseUrl", "tileUrl", "demUrl").mapNotNull { root.string(it) }
        return if (glyphValid && required.size == 3) BootstrapConfig(apiBaseUrl = required[0], tileUrl = required[1], glyphUrl = glyph, demUrl = required[2]) else null
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
}
