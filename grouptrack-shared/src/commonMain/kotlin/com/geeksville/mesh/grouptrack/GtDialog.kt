package com.geeksville.mesh.grouptrack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * DIALOGDENSITY-2026-12-27 (Fred 12-26 22:58 / 12-27 09:07): on iOS a Compose Dialog is its own window layer and re-supplies
 * LocalDensity from the platform, so the iPhone's app-wide size (GtPhoneScale: scale 0.8, text PHONE_FONT) stopped at the dialog's
 * edge and Import trails drew at the phone's own text setting. GtDialog is Compose's Dialog with the OPENER's density carried in.
 * Same parameters and defaults as Dialog, so every call swapped over unchanged. A no-op on Android and the iPad.
 */
@Composable
fun GtDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val opener = LocalDensity.current
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        CompositionLocalProvider(LocalDensity provides opener) { content() }
    }
}
