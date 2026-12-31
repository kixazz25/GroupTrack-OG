package com.geeksville.mesh.grouptrack

import androidx.compose.foundation.clickable   // GTAI5E-2026-10-23
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding   // GTAI2-2026-10-23
import androidx.compose.foundation.layout.fillMaxSize   // GTAI3-2026-10-23
import androidx.compose.foundation.layout.fillMaxHeight   // GTAI5-2026-10-23
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width   // PLANTABLE-2026-11-03
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geeksville.mesh.convoy.ConvoyRouteToolbar
import com.geeksville.mesh.convoy.GtTrailTable   // TRAILTABLEFIX-2026-11-24
import com.geeksville.mesh.convoy.shared   // TRAILTABLEFIX-2026-11-24: SelTable.shared()
import com.geeksville.mesh.convoy.MapStateStore
import com.geeksville.mesh.convoy.ROUTE_LS_NEW
import com.geeksville.mesh.convoy.ROUTE_LS_RESUMED
import com.geeksville.mesh.convoy.ROUTE_METHOD_DRAW
import com.geeksville.mesh.convoy.ROUTE_METHOD_P2P
import com.geeksville.mesh.convoy.ROUTE_METHOD_SUGGEST
import com.geeksville.mesh.convoy.RouteDraftStore
import com.geeksville.mesh.convoy.RouteManager
import com.geeksville.mesh.convoy.SpatialDbManager
import kotlinx.coroutines.launch
import com.grouptrack.shared.log.gtLogger

/*
 * GTROUTE1-2026-10-23 (2.7c, Fred 13:09-13:35): ROUTE+ STAGE 1 -- "Build it myself" on ONE MAP.
 *
 * Route+ lived ONLY inside the planner screen (ConvoyMapViewerScreen: ~40 locals + every dialog). This is the planner's
 * manual Route+, COPIED (the planner keeps its own until it is retired -- 09-06 method), as ONE module a map calls with
 * its page ([GtRoute.js]) and its view ([GtRoute.vp]). Every engine call is the planner's: RouteManager (points, trail
 * snap, segments), RouteDraftStore (SHARED drafts -- Fred 13:16: no map name), SpatialDbManager (save, notes, anchor,
 * trailheads). The open/draft STATE is per map (MapStateStore.RouteState, written by the host map under its own key).
 *
 * ENTRY ORDER (Fred 13:18, 13:35) -- the checks come BEFORE the manual / AI choice; leftover AI routes are NEVER deleted
 * here (only from the compare table):
 *   1. an open AI compare set           -> says so (the compare table itself comes with stage 2: AI route design)
 *   2. an unnamed draft                 -> the unnamed-draft resolver (Keep with a name / Discard)
 *   3. any in-progress draft or a route left open by a crash -> the in-progress picker (resume / delete / new)
 *   4. nothing pending                  -> the Route panel's choices; Build it myself launches LOCKED (one mode, the other
 *                                          not shown -- ConvoyRouteToolbar methodLocked).
 */
object GtRoute {
    // ROUTEDEAD-2026-12-31 (AI unit part D): only the members used from outside this object (and what they use) remain;
    //   the rest had moved to shared code and was deleted. The compile on both platforms proved nothing used them.
    /** The host map's page; set by the host (ConvoyScreen) -- runs one JS call. */
    var js: (String) -> Unit                      // ROUTELAUNCH-2026-11-23: the host's, in shared code
        get() = GtRouteLaunch.js
        set(v) { GtRouteLaunch.js = v }
    /** The host map's last view: S, W, N, E, zoom -- set by the host's onViewportChanged. */
    var vp: DoubleArray                           // ROUTELAUNCH-2026-11-23
        get() = GtRouteLaunch.vp
        set(v) { GtRouteLaunch.vp = v }
    /** The host map's state save (writes RouteState under the map's own key). */
    var persist: () -> Unit                       // ROUTELAUNCH-2026-11-23
        get() = GtRouteLaunch.persist
        set(v) { GtRouteLaunch.persist = v }
    // GTAI2-2026-10-23: set by the map that hosts Route+. wv -- the map's WebView: null until the page exists (CODE RULE 1: the
    // planner's drawBatch takes WebView?, and before the page loads there is nothing to draw on). layersNow -- the map's four layer
    // switches (Trails, Tracks, Waypoints, Routes), so the compare table can put them back exactly as they were.
    var wv: () -> android.webkit.WebView? = { null }
    var layersNow: () -> List<Int> = { emptyList() }
    // AITRAILSOFF-2026-12-02 (Fred 10:58): the host's Trails switch (the FILTER's gtSetDisplay). Default does nothing -- the one
    //  host (GroupTrackScreen, beside layersOnForAi) sets it; unset, the map view simply leaves the trails as they are.
    var trailsShow: (Boolean) -> Unit   // AIHOST-2026-12-02: the shared seam
        get() = GtAiHost.trailsShow
        set(v) { GtAiHost.trailsShow = v }
    // ROUTELAUNCH-2026-11-23: one copy, in shared GtRouteLaunch. Same names, same types, so every
    // read and write in this file and in GroupTrackScreen is unchanged.
    val routeMode get() = GtRouteLaunch.routeMode
    val routeMethod get() = GtRouteLaunch.routeMethod
    val routeName get() = GtRouteLaunch.routeName
    /** true = the in-progress picker's "+ new route" asked for the Route panel's choices (GroupTrack opens it). */
    val wantChooser = mutableStateOf(false)

    // set by the host map: turn Trails, Tracks and Waypoints on for the trailhead step (the planner's AISTEPS layer defaults).
    var layersOnForAi: () -> Unit                 // ROUTELAUNCH-2026-11-23
        get() = GtRouteLaunch.layersOnForAi
        set(v) { GtRouteLaunch.layersOnForAi = v }
    // GTAI4B-2026-10-23 (Fred 15:43): set by the host map -- the compare table closes EVERYTHING in the filter and puts it back.
    var hideAll: () -> Unit = {}
    var restoreAll: () -> Unit = {}
    // ROUTEDEADFIX-2026-12-31: kept -- GroupTrackScreen's hideAll / restoreAll use these (through val g = GtRoute)
    var compareHid = false                 // the table (not the rider) hid everything -- only then does exit restore it
    var compareOffGrid = BooleanArray(0)   // off-grid areas (Available, Downloading) before the table; empty = none
    /** GTAI3: Route panel › AI route design, or the selector's "+ AI route design". NOTHING IS DELETED (Fred 13:35, 14:34) --
     *  the planner cleared leftover AI routes and the unnamed draft here; the AI search does not use them. */
    fun startAi() = GtAiHost.startAi()   // AIHOST-2026-12-02: the shared body (GtAiHost.kt)

    /** the planner's onProximityTap, copied: a tap while the flow asks for a place (the page sends it only while __pinSelect). */
    /** AIHOST-2026-12-02: the page's onProximityTap -> THE SHARED PIN TAP (GtAiFlow.onPinTap -- RouteModule.kt's own, moved
     *  verbatim on 11-24 for the iPad; Android now runs it too, through the seams GtRouteHost installs). */
    @Suppress("UNUSED_PARAMETER") fun onPinTap(ctx: android.content.Context, lat: Double, lon: Double) {
        aiScope.launch { GtAiFlow.onPinTap(lat, lon) }
    }
    private val aiScope = kotlinx.coroutines.MainScope()

    // HOME1-2026-10-23 (Fred 21:21 -- the planner-only functions get their home before the planner goes):
    //   a saved route's narrative ("" = none open), the work-in-progress narrative, and the host map's detail card opener.
    val savedNotesRouteId = GtRouteNotes.routeId   // ROUTENOTESHOST-2026-12-17: the shared host's state, so every opener still opens it
    var openDetail: (String, String) -> Unit = { _, _ -> }
    var addRide: (String) -> Unit = { _ -> }   // ROUTERIDE-2026-11-05: the host's CREATE A RIDE for a route id

    /**
     * AIFAIL-2026-11-03: the same from a recipe JSON -- a saved route's (its own FILTER stays: [applyFilter] false), or a recipe file
     * someone sent with an ISSUE report (Route > Build from a recipe file: [applyFilter] true -- the recipe's FILTER values are set
     * first, so the search runs on the same trails).
     */
    @Suppress("UNUSED_PARAMETER") fun buildFromRecipeJson(ctx: android.content.Context, r: org.json.JSONObject, applyFilter: Boolean) =
        GtAiRecipe.buildFromRecipe(com.grouptrack.shared.json.GtOrgJson.parse(r.toString()) as kotlinx.serialization.json.JsonObject, applyFilter)   // AIPORT2-2026-12-02: the shared body (GtAiRecipe)

    private fun methodStr(): String = when (routeMethod.intValue) { ROUTE_METHOD_DRAW -> "draw"; ROUTE_METHOD_SUGGEST -> "suggest"; else -> "point" }

    /** Auto-save the draft (after every point, as the planner does). */
    fun autosave() {
        val nm = routeName.value
        if (nm.isBlank()) return
        runCatching {
            if (RouteDraftStore.draftExists(nm)) RouteDraftStore.overwriteDraft(nm, methodStr()) else RouteDraftStore.writeDraft(nm, methodStr())
        }
    }

    /** The build line from the current points, against the trails and tracks in view (IO). */
    fun buildLine(ctx: android.content.Context): String {
        val v = vp
        SpatialDbManager.init(ctx)
        val tl = SpatialDbManager.queryTrailsByViewport(v[0], v[1], v[2], v[3])
        val tk = SpatialDbManager.queryTracksByViewport(v[0], v[1], v[2], v[3])
        // VERTEXDROP-2026-11-23: the assembly is shared now (GtRouteLaunch.buildLinePts), the reads
        // stay Android's. Signature unchanged, so :1009, :1141 and :1491 are untouched.
        return GtRouteLaunch.buildLinePts(tl, tk)
    }

    /** The build line for a RESUMED draft: the snapped lines by id (it may lie outside the view). (IO) */
    fun buildLineById(ctx: android.content.Context): String {
        SpatialDbManager.init(ctx)
        val verts = RouteManager.routeVertices()
        val byId = HashMap<String, String>()
        byId.putAll(SpatialDbManager.queryGeomByIds(verts.filter { it.snapped && it.lineType == "trail" }.mapNotNull { it.lineId }, "trail"))
        byId.putAll(SpatialDbManager.queryGeomByIds(verts.filter { it.snapped && it.lineType == "track" }.mapNotNull { it.lineId }, "track"))
        return RouteManager.buildSegments { lineId -> byId[lineId]?.let { RouteManager.parseWktLine(it) } }
            .joinToString(",", "[", "]") { "[${it[1]},${it[0]}]" }
    }

    /**
     * A map tap while Route+ runs -- the planner's onMapTap, as is: snap to TRAILS ONLY within 44 px (15-150 m) at this
     * zoom, else a free point; log trailheads near the first point; add it; auto-save; redraw.
     */
    // ROUTELAUNCH-2026-11-23: the body moved to shared GtRouteLaunch.onTap, unchanged. This keeps the
    // same signature so every call site is untouched, supplies the four primitives the shared body
    // reads (ctx is only available here), and keeps Android's own IO dispatch exactly as it was.
    fun onTap(ctx: android.content.Context, lat: Double, lon: Double) {
        GtRouteLaunch.trailsInView = { b ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                SpatialDbManager.init(ctx)
                SpatialDbManager.queryTrailsByViewport(b[0], b[1], b[2], b[3])
            }
        }
        GtRouteLaunch.trailheadCountNear = { la, lo ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { SpatialDbManager.trailheadsNear(la, lo).size }
        }
        GtRouteLaunch.autosave = { autosave() }
        GtRouteLaunch.buildLine = { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { buildLine(ctx) } }
        kotlinx.coroutines.MainScope().launch { GtRouteLaunch.onTap(lat, lon) }
    }
}

/**
 * GTROUTE1-2026-10-23: everything Route+ shows on the host map -- the locked toolbar, save / discard, the in-progress picker,
 * the unnamed-draft resolver, the missing-trailhead prompt, the notice. HELP and X on each (10-22 standard).
 */
@Composable
fun GtRouteHost(toolbarModifier: Modifier, search: GtSearchBridge) {   // GTAI5-2026-10-23: + the map's search (the AI trailhead step)   // GTROUTE1D-2026-10-23: where the toolbar opens -- the caller's map decides
    val ctx = LocalContext.current
    val R = GtRoute
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // IOSMANUAL-2026-11-24: the HOST's half of the recheck and the resume. Android keeps its own
    // certified store, its own map state and its own picker -- only the wiring is new, and the rules
    // it feeds are the same rules, now in commonMain where the iPad reaches them too.
    // AIBUILD-2026-11-24: the AI builder's host calls. ctx and R are this composable's
    // (RouteModule.kt:930-931); R is ANDROID's GtRoute (RouteModule.kt:64). The feasibility
    // crosses as the already-shared GtRoute.PinFeasibility -- field for field Android's own
    // RouteExplorer.PinFeasibility (RouteExplorer.kt:91), so nothing is converted by hand twice.
    // TRAILTABLE-2026-11-24: the redraw half of a FILTER change, as Android has always done it.
    // FILTERONE-2026-12-30: GtAiFlow.filterChanged is shared now (GtAiFlow.kt) -- nothing to set.
    // AIHOST-2026-12-02: the AI flow is ONE COPY (GtAiHost.kt). This host supplies only what is its own: the search body
    //  (AIHOST-7), the compare table (AIHOST-6), its database, its Trails switch, its portrait lock and the pin tap's lookups.
    // AIPORT2-2026-12-02 / AIHOST7: THE SEARCH IS ONE COPY -- GtAiFlow.runSearch, the iPad's since 11-24 (its own coroutine: it outlives this composable)
    GtAiFlow.findRides = { kotlinx.coroutines.MainScope().launch { GtAiFlow.runSearch() } }
    GtAiFlow.trace = { a, b -> RouteDraftStore.traceCompare(a, b) }
    // AIPORT2-2026-12-02 / AIHOST6: THE COMPARE TABLE IS ONE COPY (GtAiCompare.kt). This host supplies its layers and its database calls.
    GtAiFlow.openCompare = { GtAiCompare.openCompare() }
    GtAiCompare.hideAll = { R.hideAll() }
    GtAiCompare.restoreAll = { R.restoreAll() }
    GtAiCompare.surfaceOf = { names -> SpatialDbManager.getSpatialDb()?.let { s -> com.geeksville.mesh.convoy.GtRouteBatch.surfacesFor(
        GtAppDb.wrap(s), SpatialDbManager.getExtensionDb()?.let { GtAppDb.wrap(it) }, names) } ?: emptyMap() }
    GtAiCompare.geomByIds = { ids, type -> SpatialDbManager.init(ctx); SpatialDbManager.queryGeomByIds(ids, type) }
    GtAiCompare.nextRouteNumber = { b -> SpatialDbManager.nextRouteNumber(b) }
    GtAiCompare.routeIdByHash = { h -> SpatialDbManager.findRouteIdByHash(h) }
    GtAiCompare.routeNameById = { id -> SpatialDbManager.routeNameById(id) }
    GtAiCompare.addAlias = { t, id, n, h -> SpatialDbManager.addAlias(t, id, n, h, null) }
    GtAiCompare.saveOnMain = false
    GtAiFlow.dbConn = { SpatialDbManager.init(ctx); SpatialDbManager.getSpatialDb()?.let { GtAppDb.wrap(it) } }
    GtAiFlow.waypointNameAt = { la, lo -> SpatialDbManager.waypointNameAt(la, lo) }
    GtAiHost.selDb = { SpatialDbManager.init(ctx); SpatialDbManager.getSpatialDb()?.let { GtAppDb.wrap(it) } }
    GtAiHost.selOnMain = false
    GtAiHost.lockPortrait = { on -> (ctx as? android.app.Activity)?.requestedOrientation =
        if (on) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    // OWNER1202-2026-12-02: the pin tap's five seams -- Android's own lookups (nearestShownTrailMeters)
    // TRAILHEADONE-2026-12-30 (Fred 11:50): the nearest trailhead is the SHARED rule (GtRead.trailheadsNear, nearest first) -- the
    //   iPad's call; Android's own three helpers and its copy of the radius are deleted.
    GtAiFlow.nearestTrailheadAt = { la, lo -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.init(ctx)
        SpatialDbManager.trailheadsNear(la, lo, GtAiFlow.TRAILHEAD_SELECT_MI).firstOrNull()?.let { th -> th.name to doubleArrayOf(th.lat, th.lon) } } }
    // TRAILSOFFOK-2026-12-31: the trailhead step no longer tests the Trails layer (T10 a) -- nothing to set.
    GtAiFlow.shownTrailMetersAt = { la, lo -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.getSpatialDb()?.let { com.geeksville.mesh.convoy.RouteExplorer.nearestShownTrailMeters(it, la, lo) } } }
    GtAiFlow.hiddenTrailMetersAt = { la, lo -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.getSpatialDb()?.let { com.geeksville.mesh.convoy.RouteExplorer.nearestShownTrailMeters(it, la, lo,
            com.geeksville.mesh.convoy.RouteExplorer.TRAILHEAD_CHECK_M, "") } } }
    GtAiHost.install()

    GtRouteLaunch.listDrafts = { RouteDraftStore.listDrafts().map { it.name to it.pointCount } }
    GtRouteLaunch.isInOpenBatch = { n -> RouteDraftStore.isInOpenBatch(n) }
    GtRouteLaunch.recoveryOpen = { MapStateStore.readMap(MapStateStore.rideKey()).routeState?.open == true }
    // ROUTEHOST-2026-12-02: GtRouteLaunch.showPicker's default is the shared picker -- nothing to install.
    com.geeksville.mesh.convoy.RouteExplorer.hashCode()   // touching RouteExplorer installs GtRoute.env (its init) for the shared draft reads
    GtRouteLaunch.loadDraft = { n -> RouteDraftStore.loadIntoRouteManager(n)?.method }
    GtRouteLaunch.buildLineById = { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { R.buildLineById(ctx) } }
    // TOASTSTART-2026-12-31: GtRouteLaunch.toast is installed once at app start (MainActivity.onCreate) -- nothing to set here.
    // ROUTESAVE-2026-12-02: the save's database calls -- each the SpatialDbManager call the old body made, on IO as it did.
    GtRouteSave.trailheadsNear = { la, lo, mi -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.init(ctx); SpatialDbManager.trailheadsNear(la, lo, mi).map { Triple(it.name, it.lat, it.lon) } } }
    GtRouteSave.linesInView = { b -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.init(ctx)
        SpatialDbManager.queryTrailsByViewport(b[0], b[1], b[2], b[3]) + SpatialDbManager.queryTracksByViewport(b[0], b[1], b[2], b[3]) } }
    GtRouteSave.insertRoute = { n, wkt, bb -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.insertRoute(n, wkt, bb[0], bb[1], bb[2], bb[3]) } }
    GtRouteSave.writeRouteNotes = { id, text -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.writeRouteNotes(id, org.json.JSONObject(text)); Unit } }
    GtRouteSave.setRouteAnchor = { id, la, lo, n -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        SpatialDbManager.setRouteAnchor(id, la, lo, n) } }
    GtRouteSave.insertTrailhead = { n, la, lo -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { SpatialDbManager.insertWaypoint(n, la, lo, "trailhead") }.isSuccess } }
    GtRouteSave.routeNameExists = { n -> SpatialDbManager.routeNameExists(n) }

    // The planner's saveCompleted, as is: trailhead within 0.1 mi of the start (else the prompt), then the route, its
    // notes and its trailhead anchor; drafts deleted; route mode off.
    val saveCompleted: () -> Unit = { GtRouteSave.saveCompleted() }   // ROUTESAVE-2026-12-02: the body is shared (GtRouteHost.kt)

    // GTROUTE1F-2026-10-23: THE resume path (selector row, the unnamed route) -- the picker's body, moved unchanged.
    // IOSMANUAL-2026-11-24: the resume is ONE SHARED BODY now (GtRouteLaunch.resumeDraft) -- load,
    // state, draw by id, centre at z10, say it, redraw. This host supplies only the scope.
    // GTROUTE1G-2026-10-23: clearing resumeReq restarts this effect, so the draw runs in scope.
    GtRouteLaunch.ResumeEffect()   // MANUALSTART-2026-12-02: this effect's body, moved to shared code unchanged

    // AIHOST-2026-12-02: the AI flow's map effects are in GtAiLayer (GtAiHost.kt), shared.

    // ── the toolbar: LOCKED to the launched method (one mode; the other is not shown) ──
    // TOOLBARGATE-2026-12-30: the gate (route mode on, AI flow closed) and the back-key notice are in GtRouteToolbarHost, shared.
    GtRouteToolbarHost(   // ROUTESAVE-2026-12-02: SAVE and SAVE COMPLETED are GtRouteSave's
        modifier = toolbarModifier,   // GTROUTE1D-2026-10-23
        backHandler = { enabled, onBack -> androidx.activity.compose.BackHandler(enabled = enabled) { onBack() } },
    )

    // AIHOST-2026-12-02: the AI flow's effects, screens, the poor-area pop-up and the notice -- ONE COPY (GtAiHost.kt).
    GtAiLayer(
        search = search,
        backHandler = { enabled, onBack -> androidx.activity.compose.BackHandler(enabled = enabled) { onBack() } },
    )

    // ROUTENOTESHOST-2026-12-17: a saved route's route-details panel -- the ONE shared host (was this file's own copy, which the
    // iPad's copy had drifted from). Only the platform back key is passed.
    GtRouteNotesHost(backHandler = { enabled, onBack -> androidx.activity.compose.BackHandler(enabled = enabled) { onBack() } })
    // ROUTEHOST-2026-12-02: the work-in-progress notes are in GtRouteDialogsLayer (below), shared.

    // AIHOST-2026-12-02: the poor-area pop-up is in GtAiLayer, shared.

    GtRouteSaveLayer()   // ROUTESAVE-2026-12-02: the save choice and the missing-trailhead prompt, shared

    // ── discard choice (the planner's) ──
    // ROUTEHOST-2026-12-02: the work-in-progress notes, the Discard dialog and the in-progress picker -- shared
    // (GtRouteHost.kt). The "Unfinished route" resolver that stood here is removed: showResolver was never set true.
    GtRouteDialogsLayer(
        onAiRoute = { R.startAi() },
        backHandler = { enabled, onBack -> androidx.activity.compose.BackHandler(enabled = enabled) { onBack() } },
    )

    // ROUTESAVE-2026-12-02: the missing-trailhead prompt is in GtRouteSaveLayer (above), shared.

    // AIHOST-2026-12-02: the notice is in GtAiLayer, shared (R.notice IS GtAiHost.notice).

    // AIPORT2-2026-12-02 / AIHOST6: the compare table, its save under an area name and its delete-all -- ONE COPY (GtAiCompare.kt)
    GtAiCompareLayer(modifier = toolbarModifier)   // HELPISSUEAI-2026-12-31: HELP + ISSUE is shared
}

// ── GTAI3-2026-10-23: the planner's guided-flow constants and trailhead helpers (ConvoyMapViewerScreen, private there), copied ──
// AILAUNCH-2026-11-23: the launch panel's step. aiActive() is `aiStep != PIN_STEP_NONE`, so it counts
// as the flow being up without a word changed there.
// AIFLOW-2026-11-23: the four steps the shared flow also names. One copy; the other six are the
// map's own and stay here.
private const val PIN_STEP_LAUNCH    = GtAiFlow.STEP_LAUNCH
private const val PIN_STEP_WELCOME   = GtAiFlow.STEP_WELCOME
private const val PIN_STEP_DISTANCE  = GtAiFlow.STEP_DISTANCE
private const val PIN_STEP_NONE      = GtAiFlow.STEP_NONE
private const val PIN_STEP_TRAILHEAD = GtAiFlow.STEP_TRAILHEAD   // AISTATE-2026-11-24
private const val PIN_STEP_RETURN    = GtAiFlow.STEP_RETURN      // AISTATE-2026-11-24
private const val PIN_STEP_ENDPOINT  = GtAiFlow.STEP_ENDPOINT    // AISTATE-2026-11-24
private const val PIN_STEP_ASK       = GtAiFlow.STEP_ASK         // AISTATE-2026-11-24
private const val PIN_STEP_INCLUDE   = GtAiFlow.STEP_INCLUDE     // AISTATE-2026-11-24
private const val PIN_STEP_SUMMARY   = GtAiFlow.STEP_SUMMARY     // AISTATE-2026-11-24
private const val PIN_STEP_SEARCH    = GtAiFlow.STEP_SEARCH      // AISTATE-2026-11-24
// AIPERIMCOUNT-2026-11-11 v5 (Fred 09:09-09:10): a ride is a loop through features, so they must REACH out -- the area is a good candidate when
//  the farthest feature (straight line from the trailhead) x this factor reaches the minimum asked (a loop through features spread
//  around that far is up to ~3x its radius; trail miles are longer than straight-line miles)
private const val AI_REACH_FACTOR = 3.0
// AIFLOOR10-2026-11-11 (Fred 08:54): the floor a search with no ride in the rider's band is run again from
private const val AI_RETRY_FLOOR = 10
private const val PIN_MAX = GtAiFlow.PIN_MAX   // AIBUILD-2026-11-24
private const val PIN_REMOVE_MI = 0.15
// TRAILHEADONE-2026-12-30: TRAILHEAD_SELECT_MI and gpMilesBetween / gpParsePointWkt / gpNearestTrailhead removed -- the shared rule is used.

// RECIPEPICK-2026-12-18: rememberRecipeFile (the system file picker for a recipe .json) retired -- Route > Build from a recipe lists the
// saved routes that carry a recipe (grouptrack-shared GtRecipePick.kt). A SENT recipe file opens through GtFileOpen, unchanged.

