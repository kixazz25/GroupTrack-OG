package com.grouptrack.shared.ui

/** DATAONE-2026-12-31: the iPad's half of the shared GtData -- IosWriteDb's shared reader, writer and track store. Installed with
 *  the panel chrome (GtIosPanels.kt, beside the ISSUE platform). */
internal object GtDataIos : com.grouptrack.shared.db.GtDataPlatform {
    private val log = com.grouptrack.shared.log.gtLogger("GtDataIos")
    override fun <T> read(none: T, f: (com.grouptrack.shared.spatial.GtRead) -> T): T {
        val r = IosWriteDb.reader() ?: return none
        return try { f(r) } catch (e: Throwable) { log.w { "DATAONE read failed: " + e.message }; none }
    }
    override fun writer(): com.grouptrack.shared.spatial.GtWrite? = IosWriteDb.writer()
    override fun tracks(): com.grouptrack.shared.track.GtTracks? = IosWriteDb.tracks()
    override fun mapConns(): Pair<androidx.sqlite.SQLiteConnection, androidx.sqlite.SQLiteConnection?>? = IosWriteDb.conns()   // DATAVIEWS-2026-12-31
    override fun searchConn(): androidx.sqlite.SQLiteConnection? = IosAiSearchDb.conn()
    // DATASEAMS-2026-12-31: Main -- the iPad ran these database calls on the main thread (saveOnMain), and still does
    override val io: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Main
}
