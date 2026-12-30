package com.geeksville.mesh.grouptrack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.grouptrack.shared.help.GtHelpLinks   // HELPWINDOWFIX-2026-12-30

/**
 * HELPWINDOW-2026-12-30 (Fred 12:05): THE HELP / DOCUMENT VIEWER, ONE COPY -- Android's GtHelpViewer.kt (TOUCHSTD-2026-10-22,
 * HELPTOP-2026-10-27), moved; same package and names, so every Android caller is unchanged. The iPad's IosDocView is retired.
 *   - its own full-screen window, so HELP sits above every dialog;
 *   - the X row ABOVE the page (a native web view paints over Compose on iOS -- IOSDOCCLOSE-2026-12-06);
 *   - an unknown document key opens the manual (Android's rule).
 * Platform pieces (Fred 12:05, approved): GtDocWebView -- a bundled document at a section in the platform web view; and the
 * full-screen window settings (gtHelpWindowProperties, gtHelpWindowTop).
 * "" = closed (CODE RULE 1: no null).
 */
object GtHelpView {
    val doc = mutableStateOf("")
    /** HELP for a function id -- the manual section the shared link table gives it. */
    fun open(id: String) { doc.value = GtHelpLinks.linkFor(id) }
    /** A document key as the link table / docs chooser give it ("manual#map", "notes", "legal"). */
    fun openDoc(key: String) { doc.value = key }
    fun close() { doc.value = "" }
}

@Composable
fun GtHelpViewer() {
    val d = GtHelpView.doc.value
    if (d.isEmpty()) return
    val asset = docsAssetFor(d.substringBefore("#")) ?: "grouptrack_manual.html"   // Android: an unknown key is the manual
    val frag = d.substringAfter("#", "")
    // The window's back key / outside tap close it (onDismissRequest) -- Android's BackHandler did the same.
    GtDialog(onDismissRequest = { GtHelpView.close() }, properties = gtHelpWindowProperties()) {
        Surface(modifier = Modifier.fillMaxSize(), color = Gt.panel) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth().then(gtHelpWindowTop()).padding(8.dp), horizontalArrangement = Arrangement.End) {   // CLOSEX-2026-10-22
                    GtCloseButton({ GtHelpView.close() })
                }
                GtDocWebView(asset, frag, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/** HELPWINDOW-2026-12-30 platform piece: the full-screen window (Android: also drawn under the status bar, as before). */
expect fun gtHelpWindowProperties(): DialogProperties

/** HELPWINDOW-2026-12-30 platform piece: what keeps the X row clear of the top of the screen (Android: nothing, as before). */
@Composable
expect fun gtHelpWindowTop(): Modifier

/** HELPWINDOW-2026-12-30 platform piece: [asset] from the app's bundled documents, opened at [fragment] ("" = the top). */
@Composable
expect fun GtDocWebView(asset: String, fragment: String, modifier: Modifier)
