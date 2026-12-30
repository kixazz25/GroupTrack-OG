package com.geeksville.mesh.grouptrack

import com.geeksville.mesh.convoy.ConvoyConfig
import com.geeksville.mesh.convoy.MapStateStore
import com.geeksville.mesh.convoy.SpatialDisplayManager
import com.grouptrack.shared.log.gtLogger

/**
 * RIDEMAPSHARE-2026-12-29 (Fred 12-29 17:57): the ride map's saved LAYER STATE -- seed at open, save on every viewport settle --
 * moved AS IS from Android's GroupTrackScreen.kt (RIDEMAPSTATE-2026-10-05 seeds; saveConvoyState) so Android and the iPad read and
 * write it through ONE code. Before this the iPad neither read nor wrote the layer states / selected rows (it saved only the frame
 * and the route state), so it opened with every layer ALL. Uses only existing shared code: MapStateStore, GtRouteDialogs, gtLogger.
 */
object GtRideMapState {
    private const val DS_OFF = 0   // GroupTrackScreen.kt's DS_OFF, as is

    /** Android's `cmSeed`: the ride map's saved snapshot, read once at open. */
    fun seed(): MapStateStore.MapSnapshot = MapStateStore.readMap(MapStateStore.rideKey()).also { snap ->
        // RIDEMAPLOG-2026-12-29: certification -- what the start-up READ found in the persistence JSON.
        gtLogger("RIDEMAPSTATE").i { "RIDEMAPSTATE read: " + describe(snap.types) + " frame=" + (snap.bbox?.let { b -> "" + b.south + "," + b.west + "," + b.north + "," + b.east } ?: "none") }
    }

    /** RIDEMAPLOG-2026-12-29: "Trails=1 (3 ids) Tracks=0 (0 ids) ..." -- state and selected-id count per type, for the two certification lines. */
    private fun describe(types: Map<String, MapStateStore.TypeState>): String =
        listOf("Trails", "Tracks", "Waypoints", "Routes").joinToString(" ") { k -> val ts = types[k]; k + "=" + (ts?.state ?: "-") + " (" + (ts?.rows?.size ?: 0) + " ids)" }

    /** Android's `cmSeed.types[type]?.state ?: DS_OFF` -- a type never saved opens OFF. */
    fun seedState(snap: MapStateStore.MapSnapshot, type: String): Int = snap.types[type]?.state ?: DS_OFF

    /** Android's `MapStateStore.checkedIdsFor(cmSeed, type)`. CODE RULE 1: null = no selection list saved for the type (the store's own answer). */
    fun seedChecked(snap: MapStateStore.MapSnapshot, type: String): Set<String>? = MapStateStore.checkedIdsFor(snap, type)

    /** MAPSTARTUP-2026-10-19: a saved ride-map frame worth restoring -- not 0,0,0,0, north > south, east > west, no more than 2 degrees
     *  tall or wide (a ride area, not a world view). GroupTrackScreen.kt's mapFrameOk body, as is. */
    fun frameOk(s: Double, w: Double, n: Double, e: Double): Boolean =
        !(s == 0.0 && w == 0.0 && n == 0.0 && e == 0.0) && n > s && e > w && (n - s) <= 2.0 && (e - w) <= 2.0

    /**
     * saveConvoyState()'s body, AS IS. The checked-id sets are nullable because the screen's holders are (CODE RULE 1: null = no
     * selection list for that type -- rowsFor writes no rows, exactly as before). GtRoute.routeState() is written out as its body.
     */
    fun save(trailState: Int, trackState: Int, waypointState: Int, routeState: Int,
             trailCheckedIds: Set<String>?, trackCheckedIds: Set<String>?, waypointCheckedIds: Set<String>?, routeCheckedIds: Set<String>?,
             lastViewportSouth: Double, lastViewportWest: Double, lastViewportNorth: Double, lastViewportEast: Double) {
        // [Fix1] Mirror planning: SELECTED rows from persistent per-type checked-id set
        // (NOT activeListType-gated artifactList) -> no clobber of non-active types.
        fun rowsFor(type: String): List<MapStateStore.Row> {
            val checkedIds = when (type) {
                "Trails" -> trailCheckedIds
                "Tracks" -> trackCheckedIds
                "Waypoints" -> waypointCheckedIds
                "Routes" -> routeCheckedIds
                else -> null
            } ?: return emptyList()
            return checkedIds.map { id -> MapStateStore.Row(id, "", true) }
        }
        val types = mapOf(
            "Trails" to MapStateStore.TypeState(trailState, rowsFor("Trails")),
            "Tracks" to MapStateStore.TypeState(trackState, rowsFor("Tracks")),
            "Waypoints" to MapStateStore.TypeState(waypointState, rowsFor("Waypoints")),
            "Routes" to MapStateStore.TypeState(routeState, rowsFor("Routes"))
        )
        // MAPSTARTUP-2026-10-19: never save a frame the map has not reported yet (0,0,0,0 -> the tester's z0) or a world-size one.
        // CODE RULE 1: bbox null = no usable frame -> the next entry centres on my cart (RIDEENTRY). The layer states are still saved.
        val bbOk = frameOk(lastViewportSouth, lastViewportWest, lastViewportNorth, lastViewportEast)
        if (!bbOk) gtLogger("ConvoyMap").w { "MAPSTARTUP-2026-10-19: frame not saved (not usable): $lastViewportSouth,$lastViewportWest,$lastViewportNorth,$lastViewportEast" }
        // FRAMEKEEP-2026-12-30 (Fred 12-30 10:40): an unusable view no longer ERASES the saved frame -- the previous one is kept, so the
        // page's own wide default view (or closing the app zoomed out) cannot wipe the view the rider will reopen on.
        val keptBox = if (bbOk) null else MapStateStore.readMap(MapStateStore.rideKey()).bbox
        // GTROUTE1-2026-10-23: ONE MAP's RouteState -- GtRoute.routeState()'s body (ROUTERECOVER-2026-12-02: the rule is GtRouteDialogs.routeStateNow)
        val rs = GtRouteDialogs.routeStateNow()?.let { MapStateStore.RouteState(open = it.open, status = it.status, draftName = it.draftName) }
        // RIDEMAPLOG-2026-12-29: certification -- what this WRITE puts in the persistence JSON.
        gtLogger("RIDEMAPSTATE").i { "RIDEMAPSTATE write: " + describe(types) + " frame=" + (if (bbOk) "" + lastViewportSouth + "," + lastViewportWest + "," + lastViewportNorth + "," + lastViewportEast else (if (keptBox != null) "not usable -- previous kept" else "not saved")) }
        MapStateStore.saveMap(MapStateStore.rideKey(), MapStateStore.MapSnapshot(types, MapStateStore.PanelBoxes(),
            if (bbOk) MapStateStore.BBox(lastViewportSouth, lastViewportWest, lastViewportNorth, lastViewportEast) else keptBox, null, rs))   // FRAMEKEEP-2026-12-30
    }

    /**
     * MAPLOADSHARE-2026-12-29: THE MAP-ON-LOAD PROCESS -- Android's GroupTrackScreen onPageFinished body, AS IS, so both platforms
     * start the map with ONE code (saved map type / offline choice, frame restore + saved layers redrawn, else centre on my cart,
     * last fix, or the first fix). The primitives are the ones the body already used (MAPLOAD 4b-2d), handed in under their names.
     * Returns true when the body ran to its end -- Android counts mapReady only then, as before.
     *
     * pageGone: Android's `view == null` (the iPad: false -- its page is there when it calls). (RIDEMAPLOG-2026-12-29: the old raster source list
     * raster source list (MapSourceManager, Android only); the iPad passes none / "[]" -- it has the vector map only (Fred 17:52).
     * setFrame: the screen's four lastViewport* holders. lastKnownFix may throw without location permission, as Android's did.
     */
    fun onMapPageLoaded(
        viewModel: com.geeksville.mesh.convoy.ConvoyViewModelShared,
        pageGone: Boolean,
        mapJsFn: (String, ((String) -> Unit)?) -> Unit,
        mapHasInternet: () -> Boolean,
        lastKnownFix: () -> com.geeksville.mesh.convoy.LatLngPoint?,
        mainPost: (() -> Unit) -> Unit,
        mainPostDelayed: (Long, () -> Unit) -> Unit,
        setFrame: (Double, Double, Double, Double) -> Unit,
    ): Boolean {
        // the body calls mapJs(js) and mapJs(js) { answer } -- the screen's own mapJs, by the same name (CODE RULE 1: done null = no answer wanted)
        fun mapJs(js: String, done: ((String) -> Unit)? = null) = mapJsFn(js, done)
        // HTMLVER-2026-08-13B: read the HTML's own version back so settings
        // can show it. Cheap, once per page load.
        mapJs("window.__htmlVersion || ''") { v ->
            val clean = v?.trim('"') ?: ""
            if (clean.isNotBlank() && clean != "null") {
                ConvoyConfig.MAP_HTML_VERSION = clean
                gtLogger("HtmlVer").i { "HTMLVER-2026-08-13B loaded $clean" }
            }
        }

            mapJs("setRouteMode(false)")
            // NOJUMP-2026-10-23: ONE MAP -- the page's own late "centre on my location" may not move the map.
            mapJs("window.gtNoAutoView = true;")
            // GTROUTE1-2026-10-23: ONE MAP's Route+ -- the page lets route taps through.
            mapJs("window.gtOneMapRoute = true;")
            // Auto-sense connectivity: use local tiles if no internet
            if (pageGone) return false   // MAPLOADSHARE: Android passes view == null. MAPLOAD-2026-12-05: was `val ctx = view?.context ?: return` (ctx only fed the two device reads below)
            val hasInternet = mapHasInternet()   // MAPLOAD-2026-12-05: ConnectivityManager -> the primitive
            // PERSISTVIEW-2026-10-23: this map's saved type (if still a slot) and its saved offline choice.
            val savedView = MapStateStore.readView(MapStateStore.rideKey())
            // RIDEMAPLOG-2026-12-29: the saved RASTER type -> ACTIVE_TILE_SOURCE is retired (dead since VECONE 11-01; RASTERRETIRE).
            val goLocal = !hasInternet || savedView.offline
            if (goLocal) gtLogger("ConvoyMap").d { if (!hasInternet) "No internet — auto-switching to local tiles" else "PERSISTVIEW: saved choice is LOCAL" }   // RIDEMAPLOG: raster tile URL retired, its log stays
            if (goLocal) {
                // Auto-set offline mode so source button taps also use local tiles
                mainPost {
                    viewModel.setLocalTiles(true)
                    viewModel.setOfflineMode(true)
                }
            }
            mainPostDelayed(600) {   // MAPLOAD-2026-12-05: was view?.postDelayed({ ... }, 600)
                // RIDEMAPLOG-2026-12-29: setTileUrl / setOverlayLayers retired -- no-ops on the vector page (vec_ports.js:398-399).
                // [Fix2] Entry restore vs GPS. Re-read FRESH (cmSeed remembered
                // from first compose; stale on re-entry). bbox present = in-session
                // re-entry -> restore saved frame; absent = cold launch -> GPS.
                val rsEntry = MapStateStore.readMap(MapStateStore.rideKey())
                val bbEntry = rsEntry.bbox
                // MAPSTARTUP-2026-10-19 (Fred 10-19 14:35): the saved frame is restored ONLY when online and usable; otherwise RIDEENTRY
                // below centres on my cart at z15 (the live viewport draw then fills the displayed layers for that view).
                val frameUse = bbEntry != null && hasInternet && frameOk(bbEntry.south, bbEntry.west, bbEntry.north, bbEntry.east)
                if (bbEntry != null && !frameUse) gtLogger("ConvoyMap").i { "MAPSTARTUP-2026-10-19: saved frame NOT restored (" + (if (!hasInternet) "offline" else "not usable: ${bbEntry.south},${bbEntry.west},${bbEntry.north},${bbEntry.east}") + ") -- centring on my cart" }
                if (bbEntry != null && frameUse) {
                    // SEED lastViewport* BEFORE draw — closes the stale window for
                    // other readers (route-snap, save) until onViewportChanged fires.
                    setFrame(bbEntry.south, bbEntry.west, bbEntry.north, bbEntry.east)   // MAPLOADSHARE: the screen's four lastViewport* holders
                                    mapJs("fitBounds([${bbEntry.south},${bbEntry.north}],[${bbEntry.west},${bbEntry.east}])")
                    gtLogger("ConvoyMap").d { "Restored persisted frame" }
                    SpatialDisplayManager.drawPersistedState(MapStateStore.rideKey(), ::mapJs)   // SPATIALSHARE-2026-12-05: the map function where the WebView was
                } else {
                    // Trails loaded on demand via TRAILS button
                    // Center map on device last known location
                    try {
                        val loc = lastKnownFix()   // MAPLOAD-2026-12-05: LocationManager GPS ?: NETWORK -> the primitive (throws SecurityException as before)
                        // RIDEENTRY-2026-10-03 (Fred): entering the ride map ALWAYS positions it. My cart from the TICK first (radio GPS
                        // or tablet GPS, whichever the tick is using); then Android's cached fix; else wait for the first fix
                        // (every 2 s, up to 2 minutes) instead of leaving the map at its default view.
                        val meNow = viewModel.convoyState.value.nodes.firstOrNull { it.isMyCart && it.latitude != 0.0 && it.longitude != 0.0 }
                        if (meNow != null) {
                            gtLogger("ConvoyMap").d { "RIDEENTRY: centring on my cart from the tick: ${meNow.latitude}, ${meNow.longitude}" }
                            mapJs("setView(${meNow.latitude}, ${meNow.longitude}, 15)")
                        } else if (loc != null && loc.latitude != 0.0 && loc.longitude != 0.0) {
                            gtLogger("ConvoyMap").d { "Centering map on device GPS: ${loc.latitude}, ${loc.longitude}" }
                            mapJs("setView(${loc.latitude}, ${loc.longitude}, 15)")
                        } else {
                            gtLogger("ConvoyMap").w { "RIDEENTRY: no position yet -- centring on the first fix" }
                            fun centreOnFirstFix(triesLeft: Int) {
                                mainPostDelayed(2000) {   // MAPLOAD-2026-12-05: was wv.postDelayed({ ... }, 2000)
                                    val m = viewModel.convoyState.value.nodes.firstOrNull { it.isMyCart && it.latitude != 0.0 && it.longitude != 0.0 }
                                    if (m != null) {
                                        gtLogger("ConvoyMap").d { "RIDEENTRY: first fix -- centring: ${m.latitude}, ${m.longitude}" }
                                        mapJs("setView(${m.latitude}, ${m.longitude}, 15)")
                                    } else if (triesLeft > 0) {
                                        centreOnFirstFix(triesLeft - 1)
                                    }
                                }
                            }
                            centreOnFirstFix(60)
                        }
                    } catch (e: Throwable) {   // MAPLOADSHARE: the same catch by name -- common Kotlin has no SecurityException class
                if (e::class.simpleName != "SecurityException") throw e
                        gtLogger("ConvoyMap").w { "Location permission not granted — map stays at default view" }
                    }
                }
            }
        return true
    }
}
