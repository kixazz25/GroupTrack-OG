package com.grouptrack.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.geeksville.mesh.grouptrack.GtIssuePlatform
import com.grouptrack.shared.log.gtLogger
import com.grouptrack.shared.platform.IosArtifactSink
import com.grouptrack.shared.platform.IosBuildInfo
import com.grouptrack.shared.platform.IosClock
import com.grouptrack.shared.platform.IosScreenCapture
import com.grouptrack.shared.platform.IosSettings
import com.grouptrack.shared.platform.iosStorage
import com.grouptrack.shared.settings.GtGroupMode
import com.grouptrack.shared.settings.GtSettings
import okio.Path.Companion.toPath

/**
 * ISSUESHARE-2026-12-30: the iPad's platform pieces of the shared ISSUE (GtIssueReport.kt) -- the bodies of the retired IosIssue
 * (GtIosPanels.kt), unchanged: IosScreenCapture for the screens, the Mail composer (IosArtifactSink.emailTo) for SEND, IosBuildInfo
 * for the version and device, GtGroupMode for the mode. The report text now goes to an "issues" folder (was MapFeatures) --
 * Fred 13:15: the issues folder on both. Thumbnails: the JPEG decoded by Skia, the renderer the iPad already draws with.
 */
object IosIssuePlatform : GtIssuePlatform {
    private val log = gtLogger("GtIosIssue")
    private val capturer = IosScreenCapture()
    private fun issuesDir() = iosStorage().root().toString().toPath() / "issues"

    override fun capture(fileName: String, from: Any?, dialog: Boolean, done: (String?) -> Unit) {
        val h = capturer.capture(fileName)
        if (h == null) log.e { "ISSUESHARE-2026-12-30: no shot for " + fileName }
        done(h)
    }
    override fun delete(path: String) { runCatching { okio.FileSystem.SYSTEM.delete(path.toPath()) } }
    override fun saveReport(fileName: String, text: String): String? = try {
        val fs = okio.FileSystem.SYSTEM
        fs.createDirectories(issuesDir())
        val t = issuesDir() / fileName
        fs.write(t) { writeUtf8(text) }
        t.toString()
    } catch (e: Throwable) { log.e { "ISSUESHARE-2026-12-30: could not write " + fileName + ": " + e.message }; null }
    override fun emailReport(to: String, subject: String, body: String, files: List<String>, anyType: Boolean): Boolean {
        val ok = IosArtifactSink().emailTo(to, files, subject, body)
        log.i { "ISSUESHARE-2026-12-30: " + (if (ok) "mail presented" else "no mail account -- nothing presented") + " with " + files.size + " file(s)" }
        return ok
    }
    override fun appLine(): String = IosBuildInfo().appVersion()
    override fun versionName(): String = IosBuildInfo().appVersion()
    override fun deviceLine(): String = IosBuildInfo().device()
    override fun groupMode(): Boolean = GtGroupMode.on.value
    override fun settings(): GtSettings = IosSettings()
    override fun thumb(path: String): ImageBitmap? = runCatching {
        val bytes = okio.FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
    override fun say(message: String) = GtIosToast.show(message)
    override fun stampNow(): String {
        val t = IosClock.localNow()
        fun p(n: Int, w: Int = 2): String = n.toString().padStart(w, '0')
        return p(t.year, 4) + "-" + p(t.month) + "-" + p(t.day) + "_" + p(t.hour) + p(t.minute) + p(t.second)
    }
    @Composable override fun from(): Any? = null
}
