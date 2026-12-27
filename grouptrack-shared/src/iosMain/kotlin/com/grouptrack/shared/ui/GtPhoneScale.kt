package com.grouptrack.shared.ui

import androidx.compose.runtime.Composable
import com.grouptrack.shared.platform.IosSettings

/**
 * IPHONE288-2026-12-26 / PHONESAFE-2026-12-26 / PHONEFONT-2026-12-26 -> DISPLAYSIZE-2026-12-27: the phone rule moved to the SHARED
 * GtPhoneDisplay (commonMain), so the iPhone and Android phones run one rule. The iPhone adds its safe-area surround. iPad: not a
 * phone (short side 600 dp and up), drawn exactly as before.
 */
@Composable
fun GtPhoneScale(content: @Composable () -> Unit) = GtPhoneDisplay(IosSettings(), safeArea = true, content)
