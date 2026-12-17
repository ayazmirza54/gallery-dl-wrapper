package dev.ayazmirza.gdl

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.chaquo.python.Python
import java.io.File
import kotlin.concurrent.thread

/** One gallery-dl job at a time (gallery-dl keeps global state), exposed as Compose state. */
object Downloader {
    val outDir: File
        get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "gallery-dl")
    val configFile: File get() = File(outDir, "config.json")

    var running by mutableStateOf(false)
        private set
    var cancelled by mutableStateOf(false)
        private set
    var lastExit by mutableStateOf<Int?>(null)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set
    var url by mutableStateOf("")
        private set
    var skipped by mutableIntStateOf(0)
        private set
    var log by mutableStateOf("")
        private set
    val files = mutableStateListOf<File>() // newly downloaded
    val items = mutableStateListOf<File>() // every file of the job, incl. already-downloaded ones, in order
    private lateinit var defaultsFile: File

    private val main = Handler(Looper.getMainLooper())
    private val pending = StringBuilder() // only touched on the download thread

    fun init(context: Context) {
        defaultsFile = File(context.applicationContext.filesDir, "defaults.json")
    }

    private fun args(url: String, range: String): List<String> {
        // app defaults first, the user's config.json second so it can override them
        val a = mutableListOf("-d", outDir.path, "-c", defaultsFile.path)
        if (configFile.isFile) a += listOf("-c", configFile.path)
        if (Prefs.writeMetadata.value) a += "--write-metadata"
        if (Prefs.writeInfoJson.value) a += "--write-info-json"
        if (Prefs.noSkip.value) a += "--no-skip"
        if (Prefs.useArchive.value) a += listOf("--download-archive", File(outDir, "archive.sqlite3").path)
        if (range.isNotBlank()) a += listOf("--range", range.trim())
        // shortcut: whitespace split, so an option value can't contain spaces; put those in config.json
        a += Prefs.extraArgs.value.split(Regex("\\s+")).filter { it.isNotEmpty() }
        a += url.trim()
        return a
    }

    fun start(context: Context, url: String, range: String = "") {
        if (running || url.isBlank()) return
        val app = context.applicationContext
        val args = args(url, range)
        running = true
        cancelled = false
        lastExit = null
        lastError = null
        this.url = url.trim()
        skipped = 0
        files.clear()
        items.clear()
        log = "$ gallery-dl ${args.joinToString(" ")}\n"
        if (Instagram.matches(url)) {
            log += if (Instagram.loggedIn) "[app] Instagram: using your saved login\n"
            else "[app] Instagram: not logged in (Settings > Accounts > Instagram)\n"
        }
        outDir.mkdirs()

        // shortcut: plain thread, so Android may kill a long job once the app is in the background; move to a foreground service if that bites
        thread(name = "gallery-dl") {
            val code = try {
                val runner = Python.getInstance().getModule("runner")
                runner.callAttr("write_defaults", defaultsFile.path, Instagram.cookiesFile.path.takeIf { Instagram.loggedIn })
                runner.callAttr("run", args.toTypedArray(), this).toInt()
            } catch (e: Throwable) {
                write("$e\n")
                -1
            }
            if (pending.isNotEmpty()) write("\n")
            main.post {
                running = false
                lastExit = code
                if (files.isNotEmpty()) MediaScannerConnection.scanFile(app, files.map { it.path }.toTypedArray(), null, null)
            }
        }
    }

    fun cancel() {
        if (!running) return
        cancelled = true
        thread { Python.getInstance().getModule("runner").callAttr("cancel") }
    }

    /** Called by runner.py (by name, through Chaquopy) with chunks of gallery-dl's output. */
    fun write(s: String) {
        pending.append(s)
        var nl = pending.indexOf("\n")
        while (nl >= 0) {
            onLine(pending.substring(0, nl).trimEnd('\r'))
            pending.delete(0, nl + 1)
            nl = pending.indexOf("\n")
        }
    }

    // gallery-dl's pipe output: one path per downloaded file, "# path" for files it skipped
    private fun onLine(line: String) {
        val skip = line.startsWith("# ")
        val f = File(line.removePrefix("# "))
        val isFile = f.isAbsolute && f.isFile
        main.post {
            log = (log + line + "\n").takeLast(200_000)
            when {
                isFile && skip -> { skipped++; items += f }
                isFile -> { files += f; items += f }
                "][error]" in line -> lastError = line.substringAfter("][error] ")
            }
        }
    }

    fun siteOf(f: File): String = f.relativeTo(outDir).path.substringBefore('/')
}
