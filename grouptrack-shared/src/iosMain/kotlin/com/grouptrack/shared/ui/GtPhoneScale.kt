package com.grouptrack.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPhone

/**
 * IPHONE288-2026-12-26 (Fred 12-26 10:38: "buttons are fixed size and dominate the screen -- can they not be scaled to iPhone panel
 * sizes"). Every GroupTrack size (buttons, text, panel widths) was set for tablets. On an iPhone this draws the WHOLE Compose UI at
 * [PHONE_SCALE]: one rule, so every screen and every future screen shrinks together and nothing has to be sized twice.
 * iPad: untouched (the idiom is pad). Android: never runs this file.
 * The map itself is a native view and is not scaled; only the Compose controls over it are.
 * PHONESAFE-2026-12-26 (Fred 12-26 12:17: the route info screen's X / ISSUE "were under the connection and battery display
 * icons"): on an iPhone the whole UI is also laid out inside the SAFE AREA (status bar, Dynamic Island side in landscape, home
 * indicator), on a black surround. The padding consumes the insets, so overlays that already use statusBarsPadding add no second
 * gap. iPad is untouched.
 */
const val PHONE_SCALE = 0.8f
/** PHONEFONT-2026-12-26 (Fred 12-26 13:39-13:41): iPhone text at ONE fixed size -- 0.8 of the iOS default text size -- whatever the
 *  phone's Text Size setting. One constant; tune it on the simulator set to the default size (xcrun simctl ui <sim> content_size large). */
const val PHONE_FONT = 0.85f

@Composable
fun GtPhoneScale(content: @Composable () -> Unit) {
    if (UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPhone) {
        val d = LocalDensity.current
        // PHONEFONT-2026-12-26 (Fred 12-26 13:39: "every phone is different and will cause confusion"): text at ONE FIXED size
        //  (PHONE_FONT, 0.8 of the iOS default) whatever the phone's iOS Text Size setting -- at the iOS default his 16 Pro drew every worded button
        //  ~30% bigger than the simulator (set smaller) and pushed the state picker off the screen. Every iPhone now looks the same.
        CompositionLocalProvider(LocalDensity provides Density(d.density * PHONE_SCALE, PHONE_FONT)) {
            // PHONESAFE-2026-12-26: inside the safe area, so no top row sits under the status bar
            Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)) { content() }
        }
    } else {
        content()
    }
}
