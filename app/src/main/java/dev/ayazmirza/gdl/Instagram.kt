package dev.ayazmirza.gdl

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.chaquo.python.Python
import java.io.File
import kotlin.concurrent.thread

/** Instagram session: cookies from an in-app login, kept in app-private storage and handed to gallery-dl. */
object Instagram {
    private const val HOME = "https://www.instagram.com"
    lateinit var cookiesFile: File
        private set
    var loggedIn by mutableStateOf(false)
        private set

    fun init(context: Context) {
        cookiesFile = File(context.applicationContext.filesDir, "instagram-cookies.txt")
        loggedIn = cookiesFile.isFile
    }

    fun matches(url: String?): Boolean =
        Uri.parse(url.orEmpty().trim()).host.orEmpty().let { it == "instagram.com" || it.endsWith(".instagram.com") }

    /** Saves the WebView session if it holds a login. Returns true once logged in. */
    fun captureSession(): Boolean {
        val header = CookieManager.getInstance().getCookie(HOME) ?: return false
        if ("sessionid=" !in header) return false
        CookieManager.getInstance().flush()
        thread {
            Python.getInstance().getModule("runner").callAttr("write_cookies", header, cookiesFile.path)
            Handler(Looper.getMainLooper()).post { loggedIn = true }
        }
        return true
    }

    fun logout() {
        cookiesFile.delete()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        loggedIn = false
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InstagramLoginScreen(onDone: () -> Unit) {
    var finished by remember { mutableStateOf(false) }
    fun check() {
        if (!finished && Instagram.captureSession()) {
            finished = true
            onDone()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Log in to Instagram") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Outlined.Close, "Close") } },
            )
        },
    ) { pad ->
        AndroidView(
            modifier = Modifier.padding(pad).fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Instagram is stricter with embedded WebViews; present as plain mobile Chrome
                    settings.userAgentString = settings.userAgentString.replace("; wv", "")
                    CookieManager.getInstance().setAcceptCookie(true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) = check()
                        // Instagram is a single-page app: login can finish without a full page load
                        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) = check()
                    }
                    loadUrl("https://www.instagram.com/accounts/login/")
                }
            },
        )
    }
}
