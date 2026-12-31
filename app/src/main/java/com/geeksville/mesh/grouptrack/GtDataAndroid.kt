package com.geeksville.mesh.grouptrack

import com.geeksville.mesh.convoy.SpatialDbManager

/** DATAONE-2026-12-31: Android's half of the shared GtData -- SpatialDbManager's own shared readers and writers, opened on first
 *  use exactly as each caller did before (SpatialDbManager.init(ctx) is idempotent). Installed in MainActivity.onCreate. */
class GtDataAndroid(private val ctx: android.content.Context) : com.grouptrack.shared.db.GtDataPlatform {
    override fun <T> read(none: T, f: (com.grouptrack.shared.spatial.GtRead) -> T): T {
        SpatialDbManager.init(ctx); return SpatialDbManager.withLookups(none, f)
    }
    override fun writer(): com.grouptrack.shared.spatial.GtWrite? { SpatialDbManager.init(ctx); return SpatialDbManager.writer() }
    override fun tracks(): com.grouptrack.shared.track.GtTracks? { SpatialDbManager.init(ctx); return SpatialDbManager.sharedTracks() }
    override fun mapConns(): Pair<androidx.sqlite.SQLiteConnection, androidx.sqlite.SQLiteConnection?>? { SpatialDbManager.init(ctx)   // DATAVIEWS-2026-12-31
        return SpatialDbManager.getSpatialDb()?.let { s -> GtAppDb.wrap(s) to SpatialDbManager.getExtensionDb()?.let { GtAppDb.wrap(it) } } }
    override fun searchConn(): androidx.sqlite.SQLiteConnection? { SpatialDbManager.init(ctx); return SpatialDbManager.getSpatialDb()?.let { GtAppDb.wrap(it) } }
    override val io: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO
}
