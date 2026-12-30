package com.geeksville.mesh.grouptrack

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

// HELPWINDOW-2026-12-30: GtHelpView (the open document) and GtHelpViewer (the window) moved to the shared GtHelpWindow.kt,
// same package and names -- GtHelpButton and every caller unchanged. GtHelpButton stays here until ISSUE is shared.

/** The standard HELP control for a screen's top bar. */
@Composable
fun GtHelpButton(id: String, color: Color = Gt.accent) {
    GtHelp.load(LocalContext.current)
    // ISSUE-2026-10-24: ISSUE beside HELP -- wherever HELP is, ISSUE is.
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        TextButton(onClick = { GtHelpView.open(id) }) { Text("HELP", color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        GtIssueButton(id, color)
    }
}

// PANELCHROME-2026-11-19: GtCloseButton moved to the shared GtPanelChrome.kt (same package, so its
// 46 call sites are unchanged). It is 3 lines of pure Compose and belongs with the chrome it sits in.

// HELPWINDOW-2026-12-30: GtHelpViewer() is in the shared GtHelpWindow.kt (Main.kt:772 calls it unchanged).
