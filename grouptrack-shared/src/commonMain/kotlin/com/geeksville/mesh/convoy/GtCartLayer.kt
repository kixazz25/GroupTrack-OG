package com.geeksville.mesh.convoy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.grouptrack.shared.log.gtLogger

/**
 * CARTLAYER-2026-12-30 -- THE CARTS ON THE MAP, one shared screen piece (Fred 12-30 10:01 / 10:46). Both screens call it.
 *
 * Draws the board (GtBoardDraw.draw: clearMarkers + addMarker per cart, the silent lead at its estimate) whenever
 *   - the board state changes (a cart added, moved, its status changed),
 *   - the silent lead's estimate changes (LEADEST-2026-10-20), or
 *   - the map page has LOADED again ([mapReady] went up) -- CARTDRAWREADY-2026-12-29: proven 12-29 20:45 on the iPad, a draw
 *     that ran before the page's cart code existed was lost and a still board never redrew it.
 * [pageReady]: the page object exists (Android: the WebView ref; iPad: the WKWebView). [js]: the screen's map JS.
 * Was: Android GroupTrackScreen.kt:449-454 (no page-loaded trigger), iPad GtIosPanels.kt two effects.
 */
@Composable
fun GtCartLayer(vm: ConvoyViewModelShared, mapReady: Int, pageReady: () -> Boolean, js: (String) -> Unit) {
    val convoyState by vm.convoyState.collectAsState()
    val leadEstimate by vm.leadEstimate.collectAsState()
    LaunchedEffect(convoyState, leadEstimate, mapReady) {
        if (!pageReady()) return@LaunchedEffect
        val est = leadEstimate?.let { GtLeadMark(it.leadId, it.lat, it.lon, it.lastLat, it.lastLon, it.silentMs) }   // CODE RULE 1: null = the lead is not silent
        GtBoardDraw.draw(convoyState.nodes, vm.offTrackIds.value, est, js) { m -> gtLogger("LEADEST").i { m } }
    }
}
