package com.grouptrack.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geeksville.mesh.grouptrack.Gt
import com.geeksville.mesh.grouptrack.GtButton
import com.geeksville.mesh.grouptrack.GtCheck
import com.geeksville.mesh.grouptrack.GtStdHelpIssueClose
import com.grouptrack.shared.settings.GtSettings
import kotlin.math.roundToInt

/** IPHONE288-2026-12-26: on a phone the whole UI draws at this scale (buttons, panels, text). */
const val PHONE_SCALE = 0.8f

/**
 * DISPLAYSIZE-2026-12-27 (Fred 12-27 09:41-09:58): the phone's Display size setting. TEXT ONLY -- the layout stays at
 * PHONE_SCALE, because nothing scrolls sideways (Fred 14:36 12-26). 85-100 in 1% steps (09:47); the top of the range per phone
 * size (maxFor, 09:43); "Phone setting" hands text back to the phone's own Text Size (09:44). Same rules and defaults on
 * Android phones (09:45). DEFAULT 85 = PHONEFONT-2026-12-26 (Fred 13:57 "85% looks good").
 */
object GtDisplaySize {
    const val MIN = 85
    const val DEFAULT = 85
    const val STORE = "grouptrack_display"
    private const val KEY_PCT = "text_pct"
    private const val KEY_PHONE = "use_phone_setting"
    /** true while the app is drawing as a phone (set by GtPhoneDisplay) -- Settings shows the row only then. */
    val phone = mutableStateOf(false)
    val pct = mutableIntStateOf(DEFAULT)
    val usePhone = mutableStateOf(false)
    /** true while the slider bar is over the map. */
    val editing = mutableStateOf(false)
    private var openedPct = DEFAULT
    private var openedPhone = false
    /** CODE RULE 1: null until the host's GtPhoneDisplay installs the platform store on its first composition -- the only
     *  writer (DONE) is reached from a screen drawn inside that wrapper, so it is always set by then. */
    private var settings: GtSettings? = null
    private var loaded = false
    /** DISPLAYFIRST-2026-12-27 (Fred 10:19): no Display size ever saved on this device -- the one-time message shows. */
    val firstInstall = mutableStateOf(false)
    /** DISPLAYFIRST-2026-12-27: the message is up. */
    val notice = mutableStateOf(false)

    /**
     * The top of the range for a phone whose short side is [shortDp] (dp at the phone's own density). Fred 09:43: "the range
     * should allow us to target specifically for each phone screen size". Every size class starts at 100; a class is lowered
     * only where the simulator walk at the iOS default text size measures a worded button that no longer fits.
     */
    fun maxFor(shortDp: Float): Int = when {
        shortDp < 380f -> 100   // iPhone 13 mini / SE class -- to be measured
        shortDp < 420f -> 100   // iPhone 16 Pro / 15 class -- to be measured
        else -> 100             // Pro Max / Plus class -- to be measured
    }

    fun load(s: GtSettings) {
        if (loaded) return
        settings = s
        val p = s.store(STORE)
        pct.intValue = p.getInt(KEY_PCT, DEFAULT).coerceIn(MIN, 100)
        usePhone.value = p.getBoolean(KEY_PHONE, false)
        firstInstall.value = !p.contains(KEY_PCT)   // DISPLAYFIRST-2026-12-27
        loaded = true
    }

    fun beginEdit() { openedPct = pct.intValue; openedPhone = usePhone.value; editing.value = true }
    fun done() {
        settings?.store(STORE)?.edit { putInt(KEY_PCT, pct.intValue); putBoolean(KEY_PHONE, usePhone.value) }
        editing.value = false
    }
    /** DISPLAYFIRST-2026-12-27: OK on the first-install message -- keep the default and never show it again. */
    fun noticeSeen() { notice.value = false; firstInstall.value = false; done() }
    fun cancel() { pct.intValue = openedPct; usePhone.value = openedPhone; editing.value = false }
    fun label(): String = if (usePhone.value) "Phone setting" else "${pct.intValue}%"
}

/**
 * DISPLAYSIZE-2026-12-27: the phone rule, shared by the iPhone and Android phones. A phone = a screen whose SHORT side is under
 * 600 dp at its own density (every iPhone and Android phone; never an iPad or Android tablet). On a phone the UI draws at
 * PHONE_SCALE with text at the Display size setting; [safeArea] = the iPhone's safe-area surround (PHONESAFE-2026-12-26 -- Android
 * already handles its insets). Not a phone: [content] exactly as before. Dialogs carry this density in through GtDialog /
 * GtAlertDialog (DIALOGDENSITY-2026-12-27). While the setting is edited the slider bar sits in the CENTRE (Fred 09:57).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)   // LocalWindowInfo.containerSize, as GtPanel
@Composable
fun GtPhoneDisplay(settings: GtSettings, safeArea: Boolean, content: @Composable () -> Unit) {
    GtDisplaySize.load(settings)
    val d = LocalDensity.current
    val win = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val shortDp = if (win.width > 0 && win.height > 0) minOf(win.width, win.height) / d.density else 0f
    val phone = shortDp > 0f && shortDp < 600f
    SideEffect { GtDisplaySize.phone.value = phone }
    if (!phone) { content(); return }
    val max = GtDisplaySize.maxFor(shortDp)
    // DISPLAYFIRST-2026-12-27 (Fred 10:19): first install on a phone -- one message once the map is up and the splash is gone
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!GtDisplaySize.firstInstall.value) return@LaunchedEffect
        while (!com.geeksville.mesh.grouptrack.GtSplash.mapReady.value) kotlinx.coroutines.delay(250)
        kotlinx.coroutines.delay(3500)   // the splash's 3 s count after the map is ready
        GtDisplaySize.notice.value = true
    }
    val font = if (GtDisplaySize.usePhone.value) d.fontScale else GtDisplaySize.pct.intValue.coerceAtMost(max) / 100f
    CompositionLocalProvider(LocalDensity provides Density(d.density * PHONE_SCALE, font)) {
        val inner: @Composable () -> Unit = {
            Box(Modifier.fillMaxSize()) {
                content()
                if (GtDisplaySize.editing.value) GtDisplaySizeBar(max)
                if (GtDisplaySize.notice.value) GtDisplaySizeNotice()   // DISPLAYFIRST-2026-12-27
            }
        }
        if (safeArea) Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)) { inner() }
        else inner()
    }
}

/** DISPLAYSIZE-2026-12-27: the slider bar, centred over the map; every button around it resizes as it moves (Fred 09:48 / 09:57). */
@Composable
private fun GtDisplaySizeBar(max: Int) {
    val s = GtDisplaySize
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(color = Gt.panel, shape = RoundedCornerShape(12.dp), shadowElevation = 8.dp,
            modifier = Modifier.padding(24.dp).widthIn(max = 440.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Display size \u2014 text", color = Gt.text, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    GtStdHelpIssueClose("menu.settings") { s.cancel() }
                }
                Text(s.label(), color = Gt.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (!s.usePhone.value && s.pct.intValue > GtDisplaySize.MIN) s.pct.intValue -= 1 },
                        enabled = !s.usePhone.value) { Text("\u2212", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    Slider(
                        value = s.pct.intValue.coerceAtMost(max).toFloat(),
                        onValueChange = { v -> s.pct.intValue = v.roundToInt().coerceIn(GtDisplaySize.MIN, max) },
                        valueRange = GtDisplaySize.MIN.toFloat()..max.toFloat(),
                        steps = (max - GtDisplaySize.MIN - 1).coerceAtLeast(0),
                        enabled = !s.usePhone.value,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { if (!s.usePhone.value && s.pct.intValue < max) s.pct.intValue += 1 },
                        enabled = !s.usePhone.value) { Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                }
                Row(Modifier.fillMaxWidth().clickable { s.usePhone.value = !s.usePhone.value },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GtCheck(s.usePhone.value)
                    Column {
                        Text("Phone setting", color = Gt.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Use this phone\u2019s own text size. Some screens may need scrolling.", color = Gt.text, fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { s.cancel() }) { Text("CANCEL", fontWeight = FontWeight.Bold) }
                    GtButton("DONE", { s.done() })
                }
            }
        }
    }
}

/** DISPLAYFIRST-2026-12-27 (Fred 10:19): the one-time first-install message on a phone. OK keeps the default (85%) and is remembered. */
@Composable
private fun GtDisplaySizeNotice() {
    com.geeksville.mesh.grouptrack.GtAlertDialog(
        onDismissRequest = { GtDisplaySize.noticeSeen() },
        title = { Text("Display size", fontWeight = FontWeight.Bold) },
        text = {
            Text("Screens, panels and buttons are sized for this phone at the default of " + GtDisplaySize.DEFAULT + "%. " +
                "To tune them to your display and preference, open Settings \u203a Display size at any time.")
        },
        confirmButton = { GtButton("OK", { GtDisplaySize.noticeSeen() }) }
    )
}
