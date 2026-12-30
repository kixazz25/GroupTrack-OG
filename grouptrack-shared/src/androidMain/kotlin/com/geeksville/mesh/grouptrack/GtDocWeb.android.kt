package com.geeksville.mesh.grouptrack

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties

/** HELPWINDOW-2026-12-30: Android's platform pieces of the shared help viewer -- the body of its GtHelpViewer.kt, unchanged. */
actual fun gtHelpWindowProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)   // HELPTOP-2026-10-27

@Composable
actual fun gtHelpWindowTop(): Modifier = Modifier

@Composable
actual fun GtDocWebView(asset: String, fragment: String, modifier: Modifier) {
    val url = "file:///android_asset/" + asset + (if (fragment.isNotEmpty()) "#$fragment" else "")
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE   // as the docs viewer: never a cached asset
                settings.allowFileAccess = true
                webViewClient = android.webkit.WebViewClient()
                loadUrl(url)
            }
        },
        update = { wv -> if (wv.url != url) wv.loadUrl(url) }
    )
}
