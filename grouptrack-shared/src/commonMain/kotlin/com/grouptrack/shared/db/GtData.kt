package com.grouptrack.shared.db

/**
 * DATAONE-2026-12-31 (step 4d, Fred 13:46): THE APP'S DATABASE FOR SHARED SCREENS -- the shared, certified readers and writers
 * (GtRead, GtWrite, GtTracks), reached ONE way on both platforms. The platform owns the connections and their locking:
 *   Android -- SpatialDbManager (read-only lookup connections under its lock, its writer, its track store); Dispatchers.IO.
 *   iPad    -- IosWriteDb (its writable pair); Dispatchers.Main -- it ran these calls on the main thread (DATASEAMS-2026-12-31).
 * The ISSUE pattern (GtIssuePlatform): a shared interface, one implementation per platform, installed at start. NO DEFAULT,
 * DELIBERATELY (SKIPLOUD): a platform that forgets to install it fails at the first use, naming this object.
 */
interface GtDataPlatform {
    /** Runs [f] on the app's shared reader under the platform's own locking; [none] when the database is not open (CODE RULE 1:
     *  "not open" is a real state at start-up and after a failed open, and every caller already has its answer for it). */
    fun <T> read(none: T, f: (com.grouptrack.shared.spatial.GtRead) -> T): T
    /** The app's shared writer; null = the database is not open for writing (CODE RULE 1: the writers' existing meaning). */
    fun writer(): com.grouptrack.shared.spatial.GtWrite?
    /** The app's shared track store (waypoints, tracks); null = not open (as [writer]). */
    fun tracks(): com.grouptrack.shared.track.GtTracks?
    /** DATAVIEWS-2026-12-31: the connection pair the map reads (spatial, data); null = not open. Android: SpatialDbManager's own
     *  handles, wrapped; iPad: IosWriteDb's pair (main thread only -- [io] is Main there). */
    fun mapConns(): Pair<androidx.sqlite.SQLiteConnection, androidx.sqlite.SQLiteConnection?>?
    /** DATAVIEWS-2026-12-31: the handle the AI search's network build reads on its own thread; null = not open. Android: the map's
     *  spatial handle (its SQLiteDatabase is thread-safe); iPad: a separate read-only handle (SEARCHOFFMAIN). */
    fun searchConn(): androidx.sqlite.SQLiteConnection?
    /** The dispatcher for database work. */
    val io: kotlinx.coroutines.CoroutineDispatcher
}

object GtData {
    lateinit var platform: GtDataPlatform
}
