package com.geeksville.mesh.grouptrack

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * DIALOGFIT-2026-12-26 (Fred 12-26 12:06 "one shared fit for all dialogs"): Material's AlertDialog plus GtPanel's screen-fit rule
 * (IPHONE288-2026-12-26) -- never wider than the screen less 16 dp, never taller than the screen less 64 dp. Every AlertDialog in
 * grouptrack-shared calls this one. The trail details panel truncated on an iPhone because Material lets a dialog be 560 dp wide and a
 * phone in portrait at the 0.8 phone scale is about 537 dp.
 * The parameters, their order and their defaults are Material's own, so every call site swapped over unchanged (all use named
 * arguments). CODE RULE 1: the nullable lambdas (dismissButton, icon, title, text) are Material's -- a dialog legitimately has no
 * dismiss button, icon, title or text -- and are passed straight through, never defaulted to something of ours.
 * A caller's own modifier (a fixed width, say) applies INSIDE the limit, so it is kept on a tablet and capped on a phone.
 * On a tablet the screen is wider than Material's 560 dp ceiling, so the limit never binds there.
 * DIALOGWIDE-2026-12-26: on a phone the dialog also USES the width (min(560 dp, screen - 16 dp)) -- see the fit block.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)   // LocalWindowInfo.containerSize, as GtPanel
@Composable
fun GtAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val win = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val fit = with(LocalDensity.current) {
        var m: Modifier = Modifier
        // DIALOGWIDE-2026-12-26: on a PHONE (short side under 600 dp -- portrait AND landscape) use the width: Material's 560 dp
        //  ceiling or the screen less 16 dp, whichever is smaller. A Material dialog otherwise sizes itself to what its content
        //  claims, and ellipsized text claims little -- the details panel sat at three-quarters width with its data squeezed
        //  (Fred 12-26 12:19 "half the screen is missing"). Tablets (short side 600 dp and up) keep Material's own sizing.
        val wDp = win.width.toDp(); val hDp = win.height.toDp()
        val phone = win.width > 0 && win.height > 0 && minOf(wDp, hDp) < 600.dp
        if (phone) m = m.width(minOf(560.dp, wDp - 16.dp))
        else if (win.width > 0) m = m.widthIn(max = wDp - 16.dp)
        if (win.height > 0) m = m.heightIn(max = hDp - 64.dp)
        m
    }
    // DIALOGPLAT-2026-12-26: the explicit phone width above was ignored -- a Compose Dialog with usePlatformDefaultWidth = true
    //  (the default) clamps its content to the platform's default dialog width (iPhone screenshots v1/v2 identical to the pixel
    //  after DIALOGWIDE, with the new code proven linked). On a phone turn it off; the explicit width keeps the 8 dp margin each
    //  side, so a tap outside still dismisses. The caller's back / outside-tap choices are kept. Tablets keep the platform width.
    val phoneDlg = with(LocalDensity.current) {
        win.width > 0 && win.height > 0 && minOf(win.width.toDp(), win.height.toDp()) < 600.dp
    }
    val dlgProps = if (phoneDlg) DialogProperties(
        dismissOnBackPress = properties.dismissOnBackPress,
        dismissOnClickOutside = properties.dismissOnClickOutside,
        usePlatformDefaultWidth = false,
    ) else properties
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = fit.then(modifier),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = dlgProps,   // DIALOGPLAT-2026-12-26
    )
}
