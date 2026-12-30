package com.geeksville.mesh.grouptrack

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.grouptrack.shared.log.gtLogger
import com.grouptrack.shared.settings.GtIssueMode
import com.grouptrack.shared.settings.GtSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ISSUESHARE-2026-12-30 (Fred 12:04 / 13:15): ISSUE, ONE COPY -- Android's GtIssue.kt (ISSUE-2026-10-24, AIFAIL-2026-11-03),
 * moved: the report state, the ISSUE button, the report panel (thumbnails of the captured screens), the CAPTURE bar, the report
 * text (a Route report carries the AI plan or last search, GtAiFlow.issueText) and SEND / SAVE with its messages. Same package
 * and names, so Android's callers (GtHelpButton, GtPanelChromeAndroid) are unchanged. The iPad's own IosIssue is retired.
 *
 * The platform pieces are [GtIssuePlatform] -- Android GtIssueAndroid (its existing code), iPad IosIssuePlatform.
 * EMAIL: the email app opens to support@grouptrack.org with the screenshots attached -- the rider taps send.
 * SAVE: the report stays in the issues folder on this device. Every report is also written to issues/ as <stamp>.txt.
 */
interface GtIssuePlatform {
    /** Capture the screen into [fileName], then [done] with its path (null = no picture). [from] is [from]'s token from the
     *  composable that asked; [dialog] = capture the window [from] is drawn in (a dialog's own) rather than the whole screen. */
    fun capture(fileName: String, from: Any?, dialog: Boolean, done: (String?) -> Unit)
    fun delete(path: String)
    /** Write [text] as [fileName] in the issues folder; its path, or null. */
    fun saveReport(fileName: String, text: String): String?
    /** Open the email app to [to] with [files] attached; false = nothing took it. [anyType] = an attachment is not a picture. */
    fun emailReport(to: String, subject: String, body: String, files: List<String>, anyType: Boolean): Boolean
    /** "App:" line of the report. */
    fun appLine(): String
    /** The version in the email subject. */
    fun versionName(): String
    /** "Device:" line of the report. */
    fun deviceLine(): String
    fun groupMode(): Boolean
    fun settings(): GtSettings
    /** A captured screen, small, for the panel; null = cannot be shown. */
    fun thumb(path: String): ImageBitmap?
    /** A short message on screen. */
    fun say(message: String)
    /** The report stamp, "yyyy-MM-dd_HHmmss", local time. */
    fun stampNow(): String
    /** The token [capture] needs from the composable that asked (Android: its View; iPad: none). */
    @Composable fun from(): Any?
}

object GtIssue {
    private val log = gtLogger("GtIssue")
    const val TO = GtSupport.TO   // RIDESTATS2-2026-12-01: one address, in shared code

    /** CODE RULE 1 -- why nullable: this object outlives every screen and is installed at start-up (Android MainActivity, iPad
     *  chrome). A tap before that is LOGGED, not swallowed. */
    var platform: GtIssuePlatform? = null

    /** the switch's current value, for the Settings rows to redraw (GtIssueMode holds it). */
    val sendsEmailState get() = GtIssueMode.sendsEmail
    /** the report panel is showing. */
    val open = mutableStateOf(false)
    /** between "+ NEXT SCREEN" and CAPTURE: the rider is moving to the next screen. */
    val nextPending = mutableStateOf(false)
    /** the pictures of this report, in order (platform paths). */
    val shots = mutableStateListOf<String>()
    /** the function the report is about: the help id of the screen ISSUE was pressed on ("" before a report starts). */
    var function = ""
    val note = mutableStateOf("")
    private var stamp = ""

    private fun p(what: String): GtIssuePlatform? = platform ?: run { log.e { "ISSUESHARE-2026-12-30: $what -- no platform installed" }; null }

    /** ISSUE pressed: a new report, the screen captured as it is. */
    fun start(fid: String, from: Any?) {
        val p = p("start") ?: return
        GtIssueMode.load(p.settings())
        shots.forEach { p.delete(it) }; shots.clear()
        note.value = ""; function = fid
        stamp = p.stampNow()
        p.capture("issue_" + stamp + "_" + (shots.size + 1) + ".jpg", from, true) { h -> if (h != null) shots.add(h); open.value = true }
    }

    /** "+ NEXT SCREEN" -> CAPTURE: the screen now showing. */
    fun captureNext(from: Any?) {
        val p = p("captureNext") ?: return
        p.capture("issue_" + stamp + "_" + (shots.size + 1) + ".jpg", from, false) { h -> if (h != null) shots.add(h); open.value = true }
    }

    private fun details(p: GtIssuePlatform): String =
        "Function: " + function + "\nApp: " + p.appLine() + "\nMode: " + (if (p.groupMode()) "Group" else "My device") +
            "\nDevice: " + p.deviceLine() + "\nWhen: " + stamp.replace('_', ' ') + "\nScreens: " + shots.size +
            "\n\nWhat is wrong:\n" + note.value.trim() + "\n" +
            // AIFAIL-2026-11-03 (Fred 11-02 19:34): a report from the Route screens carries the last AI search
            (if (function.startsWith("route")) "\n" + GtAiFlow.issueText() + "\n" else "")   // AIISSUE-2026-12-30: one copy

    /** SEND (email) or SAVE (this device). */
    fun finish() {
        val p = p("finish") ?: return
        val text = details(p)
        p.saveReport("issue_" + stamp + ".txt", text)
        open.value = false
        if (GtIssueMode.sendsEmail.value) {
            val files = ArrayList<String>(shots)
            // AIFAIL-2026-11-03 (Fred 06:48): from the Route screens, the last AI search's recipe goes with the email
            val recipe = if (function.startsWith("route")) GtAiFlow.issueRecipeJson() else ""
            if (recipe.isNotEmpty()) p.saveReport("issue_" + stamp + "_ai_recipe.json", recipe)?.let { files.add(it) }
            val ok = p.emailReport(TO, "GroupTrack issue \u00b7 " + function + " \u00b7 " + p.versionName(), text, files, recipe.isNotEmpty())
            if (!ok) p.say("No email app -- the report is saved on this tablet.")
        } else {
            p.say("Issue saved on this tablet (" + shots.size + " screen(s)).")
        }
        shots.clear()
    }

    fun cancel() {
        val p = platform
        shots.forEach { p?.delete(it) }; shots.clear(); open.value = false; nextPending.value = false
    }
}

/** ISSUE -- beside HELP and the close button (the screen standard). [id] = the screen's help id = the function in the report. */
@Composable
fun GtIssueButton(id: String, color: Color = Gt.accent) {
    val from = GtIssue.platform?.from()
    TextButton(onClick = { GtIssue.start(id, from) }) { Text("ISSUE", color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

/** The report panel, and the CAPTURE bar while the rider moves to the next screen. Drawn by GtTheme on every screen. */
@Composable
fun GtIssueHost() {
    val s = GtScheme.current.value
    val from = GtIssue.platform?.from()
    val scope = rememberCoroutineScope()
    // ISSUESCALE-2026-12-30 (Fred 14:10): a Popup / dialog is its own window on iOS and drops the iPhone's app-wide scale
    // (DIALOGDENSITY-2026-12-27) -- the opener's density is carried in, as GtDialog does. No change on Android or the iPad.
    val opener = androidx.compose.ui.platform.LocalDensity.current
    if (GtIssue.nextPending.value) {
        Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -260)) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides opener) {
            Row(Modifier.background(s.panel, RoundedCornerShape(12.dp)).border(1.dp, s.edge, RoundedCornerShape(12.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Go to the next screen, then", color = s.panelText, fontSize = 14.sp)
                GtButton("CAPTURE", {
                    GtIssue.nextPending.value = false
                    scope.launch { delay(250); GtIssue.captureNext(from) }   // the bar off the screen before the picture
                })
                GtButton("DONE", { GtIssue.nextPending.value = false; GtIssue.open.value = true })
            }
            }   // ISSUESCALE-2026-12-30
        }
    }
    if (!GtIssue.open.value) return
    val email = GtIssueMode.sendsEmail.value
    GtAlertDialog(   // ISSUESCALE-2026-12-30: the scale-carrying dialog (was Material's AlertDialog -- iPad size on the iPhone)
        onDismissRequest = {},
        // ISSUECLOSE-2026-12-30 (Fred 14:12): the X top right, as every panel (CLOSEX-2026-10-22) -- it does what CANCEL does.
        title = { Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Report an issue", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            GtCloseButton({ GtIssue.cancel() })
        } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Screen: " + GtIssue.function, fontSize = 14.sp)
                Text("" + GtIssue.shots.size + " screen(s) captured", fontSize = 14.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GtIssue.shots.forEach { f ->
                        val bmp = remember(f) { GtIssue.platform?.thumb(f) }
                        if (bmp != null) Image(bmp, contentDescription = "screen", modifier = Modifier.height(110.dp))
                    }
                }
                OutlinedTextField(value = GtIssue.note.value, onValueChange = { GtIssue.note.value = it },
                    label = { Text("What is wrong?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Text(if (email) "Sends to " + GtIssue.TO + " from your email app." else "Saved on this tablet (Settings > Send issue reports to).",
                    fontSize = 12.sp)
            }
        },
        confirmButton = { GtButton(if (email) "SEND" else "SAVE", { GtIssue.finish() }) },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GtButton("+ NEXT SCREEN", { GtIssue.open.value = false; GtIssue.nextPending.value = true })
                GtButton("CANCEL", { GtIssue.cancel() })
            }
        },
    )
}
