package com.geeksville.mesh.grouptrack

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.DialogProperties
import com.grouptrack.shared.platform.iosBundleAssetPath
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

/** HELPWINDOW-2026-12-30: the iPad's platform pieces of the shared help viewer -- the body of its IosDocView, unchanged. */
actual fun gtHelpWindowProperties(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false)   // IOSHELPTOP-2026-12-01

@Composable
actual fun gtHelpWindowTop(): Modifier = Modifier.statusBarsPadding()   // IOSDOCCLOSE-2026-12-06

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun GtDocWebView(asset: String, fragment: String, modifier: Modifier) {
    val path = iosBundleAssetPath(asset)
    if (path == null) {
        // CODE RULE 1: a build made before the asset sync ran has no documents in its bundle. Say so; do not pretend.
        Text("This document is not in this build.\n\nRun gt_iosres --apply and rebuild.", color = Gt.text, fontSize = 15.sp,
            modifier = modifier.padding(24.dp))
        return
    }
    UIKitView(
        factory = {
            val web = WKWebView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = WKWebViewConfiguration())
            val u = NSURL.fileURLWithPath(path)
            val s = u.absoluteString
            val at = if (fragment.isEmpty() || s == null) u else (NSURL.URLWithString(s + "#" + fragment) ?: u)
            web.loadFileURL(at, allowingReadAccessToURL = u)   // \u26a0 loadFileURL, not loadHTMLString: the manual is 10.8 MB
            web
        },
        modifier = modifier,
    )
}
