package dev.ayazmirza.gdl

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.chaquo.python.PyException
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

    fun saveSession(text: String, onOk: () -> Unit, onError: (String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread {
            try {
                Python.getInstance().getModule("runner").callAttr("write_session", text, cookiesFile.path)
                main.post {
                    loggedIn = true
                    onOk()
                }
            } catch (e: PyException) {
                main.post { onError(e.message.orEmpty().substringAfter(": ")) }
            }
        }
    }

    fun logout() {
        cookiesFile.delete()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        loggedIn = false
    }
}

private const val LOGIN_URL = "https://www.instagram.com/accounts/login/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InstagramLoginScreen(onDone: () -> Unit) {
    var finished by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    val web = remember { arrayOfNulls<WebView>(1) }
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
                actions = { TextButton(onClick = { showPaste = true }) { Text("Paste session") } },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // Instagram refuses embedded WebViews: drop the "; wv" and "Version/4.0" markers so it sees mobile Chrome
                        settings.userAgentString = settings.userAgentString
                            .replace("; wv", "")
                            .replace(Regex(" Version/\\d+(\\.\\d+)*"), "")
                        // ...and the X-Requested-With header, which tells sites the app's package name
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String?) = check()

                            // Instagram is a single-page app: login can finish without a full page load
                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) = check()

                            // instagram:// and intent:// redirects would replace the page with an error
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                                request.url.scheme != "http" && request.url.scheme != "https"

                            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                if (!request.isForMainFrame) return
                                val code = response.statusCode
                                error = "Instagram answered HTTP $code. " + when (code) {
                                    429 -> "Too many attempts from this network. Wait a few minutes, switch Wi-Fi/mobile data, or paste your session instead."
                                    else -> "It's refusing the in-app login. Paste your session from a computer instead."
                                }
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, err: WebResourceError) {
                                if (request.isForMainFrame) error = "Couldn't load Instagram: ${err.description}."
                            }
                        }
                        loadUrl(LOGIN_URL)
                        web[0] = this
                    }
                },
            )
            error?.let { msg ->
                LoginError(
                    msg,
                    onRetry = {
                        error = null
                        web[0]?.loadUrl(LOGIN_URL)
                    },
                    onPaste = { showPaste = true },
                )
            }
        }
    }
    if (showPaste) {
        PasteSessionDialog(
            onDismiss = { showPaste = false },
            onSaved = {
                showPaste = false
                finished = true
                onDone()
            },
        )
    }
}

@Composable
private fun LoginError(message: String, onRetry: () -> Unit, onPaste: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
            Text(
                "Login page didn't load",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onRetry) { Text("Retry") }
                Button(onClick = onPaste) { Text("Paste session") }
            }
        }
    }
}

@Composable
private fun PasteSessionDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste Instagram session") },
        text = {
            Column {
                Text(
                    "On a computer, open instagram.com logged in, press F12, go to Application " +
                        "(Storage in Firefox) > Cookies > www.instagram.com and copy the value of sessionid.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = { Text("sessionid") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    // it's a login credential: masked, and no keyboard suggestions/learning
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { Instagram.saveSession(text, onOk = onSaved, onError = { error = it }) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
