package com.geeksville.mesh.grouptrack

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import com.grouptrack.shared.settings.GtSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ISSUESHARE-2026-12-30 (Fred 13:15): ANDROID's platform pieces of the shared ISSUE (grouptrack-shared GtIssueReport.kt).
 * Every body is this file's own 2.8.10 code, moved out of GtIssue / GtIssueHost unchanged: PixelCopy of the window (a dialog's
 * own when ISSUE is pressed in one), the issues/ folder in the app's files, the email intent to support with the screens (and
 * a Route report's recipe) attached, the version / device lines, the toasts. Installed in MainActivity.onCreate.
 * The send-to setting is the shared GtIssueMode -- the same SharedPreferences file and key (gt_issue / send_to) as before.
 */
class GtIssueAndroid(private val ctx: Context) : GtIssuePlatform {

    private fun dir() = File(ctx.getExternalFilesDir(null), "issues").apply { mkdirs() }

    override fun capture(fileName: String, from: Any?, dialog: Boolean, done: (String?) -> Unit) {
        val view = from as? View
        val act = view?.context?.findActivity() ?: run { done(null); return }
        val w = if (dialog) windowOf(view, act) else act.window
        val v = w.decorView
        if (v.width <= 0 || v.height <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) { done(null); return }
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(w, bmp, { r ->
            var out: String? = null
            if (r == PixelCopy.SUCCESS) {
                val f = File(dir(), fileName)
                runCatching { f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) } }
                if (f.exists()) out = f.absolutePath
            }
            done(out)
        }, Handler(Looper.getMainLooper()))
    }

    /** the window a view is drawn in -- a dialog's own window when the screen is a dialog, else the activity's. */
    private fun windowOf(view: View, act: Activity): Window {
        var v: Any? = view
        while (v is View) {
            if (v is DialogWindowProvider) return v.window
            v = v.parent
        }
        return act.window
    }

    override fun delete(path: String) { runCatching { File(path).delete() } }

    override fun saveReport(fileName: String, text: String): String? =
        runCatching { File(dir(), fileName).also { it.writeText(text) }.absolutePath }.getOrNull()

    override fun emailReport(to: String, subject: String, body: String, files: List<String>, anyType: Boolean): Boolean {
        val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(ctx, ctx.packageName + ".provider", File(it)) })
        val send = Intent(if (uris.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
            type = if (anyType) "*/*" else "image/jpeg"   // AIFAIL-2026-11-03: pictures + the recipe
            putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (uris.size > 1) putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) else if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0])
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching { ctx.startActivity(Intent.createChooser(send, "Send the issue report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    override fun appLine(): String = runCatching { com.geeksville.mesh.BuildConfig.VERSION_NAME + " (" + com.geeksville.mesh.BuildConfig.VERSION_CODE + ")" }.getOrDefault("?")
    override fun versionName(): String = runCatching { com.geeksville.mesh.BuildConfig.VERSION_NAME }.getOrDefault("?")
    override fun deviceLine(): String = Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
    override fun groupMode(): Boolean = runCatching { com.geeksville.mesh.convoy.GroupMode.on.value }.getOrDefault(false)
    override fun settings(): GtSettings = GtSettingsAndroid(ctx)
    override fun thumb(path: String): ImageBitmap? =
        runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap() }.getOrNull()
    override fun say(message: String) { android.widget.Toast.makeText(ctx, message, android.widget.Toast.LENGTH_LONG).show() }
    override fun stampNow(): String = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date())
    @Composable override fun from(): Any? = LocalView.current
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}
