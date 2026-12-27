package com.grouptrack.shared.imports

import com.grouptrack.shared.json.GtOrgJson
import com.grouptrack.shared.log.gtLogger
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * SOURCEBACKUP-2026-12-27 (Fred 12-27 10:07): SECONDARY server addresses per trail source, kept ONLINE so they can be maintained
 * without an app release. A separate list from the bundled trail_sources.json (the primaries), which is not touched.
 *   {"version": 1, "updated": "2026-12-27", "backups": {"<source id>": ["<query url>", ...]}}
 * Used only when a source's primary address fails (GtTrailImport.fetchSourceToFile). A secondary must serve the same fields.
 */
object GtSourceBackups {
    const val URL = "https://grouptrack.org/config/trail_source_backups.json"
    const val FILE = "trail_source_backups.json"
    private val log = gtLogger("SourceBackups")

    /** The "backups" object of a valid list, or null. */
    private fun backupsOf(text: String?): JsonObject? = try {
        if (text == null) null else ((GtOrgJson.parse(text) as? JsonObject)?.get("backups") as? JsonObject)
    } catch (e: Exception) { null }

    /** The saved secondaries for [sourceId], in order; empty when none are saved. Never throws. */
    fun urlsFor(env: GtImportEnv, sourceId: String): List<String> = try {
        val f = env.paths.filesDir() / FILE
        val text = if (env.files.fs.exists(f)) env.files.fs.read(f) { readUtf8() } else null
        val arr = backupsOf(text)?.get(sourceId) as? JsonArray
        if (arr == null) emptyList() else (0 until arr.size).map { GtOrgJson.optString(arr, it) }.filter { it.startsWith("https://") }
    } catch (e: Exception) { emptyList() }

    /** SOURCEORDER-2026-12-27 (Fred 10:26 / 10:30, TESTING ONLY): the bundled trail_sources.json "address_order". Released as
     *  "primary". "secondary" bypasses the app's list -- the online secondaries only. Anything else = "primary". Never throws. */
    fun bypassPrimary(env: GtImportEnv): Boolean = try {
        GtOrgJson.optString(GtOrgJson.parse(env.platform.readAsset("trail_sources.json")) as? JsonObject, "address_order") == "secondary"
    } catch (e: Exception) { false }

    /** Fetch the online list (8 s) and save it only if valid. One line for the log. Never throws. */
    fun refresh(env: GtImportEnv): String = try {
        val t = env.http.get(URL, 8000)
        val b = backupsOf(t)
        if (t == null) "no answer -- kept the last good copy"
        else if (b == null) "not a valid backup list -- kept the last good copy"
        else {
            val dir = env.paths.filesDir()
            val tmp = dir / (FILE + ".part")
            env.files.fs.write(tmp) { writeUtf8(t) }
            env.files.fs.atomicMove(tmp, dir / FILE)
            "saved -- secondaries for " + b.keys.joinToString(", ").ifEmpty { "no sources" }
        }
    } catch (e: Exception) { "failed: " + (e.message ?: e.toString()) + " -- kept the last good copy" }
}
