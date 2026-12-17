package dev.ayazmirza.gdl

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder

private val URL = Regex("https?://\\S+")

fun findUrl(text: String?): String? = URL.find(text.orEmpty())?.value

class MainActivity : ComponentActivity() {
    private val sharedUrl = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        Downloader.init(this)
        Instagram.init(this)
        if (savedInstanceState == null) handle(intent)
        setContent { AppTheme { App(sharedUrl) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) sharedUrl.value = findUrl(intent.getStringExtra(Intent.EXTRA_TEXT))
    }
}

@Composable
fun App(sharedUrl: MutableState<String?>) {
    setSingletonImageLoaderFactory { ctx ->
        ImageLoader.Builder(ctx).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build()
    }
    var screen by rememberSaveable { mutableStateOf("home") }
    var loginReturn by rememberSaveable { mutableStateOf("home") }
    // lives here, not in HomeScreen, so the typed link survives a trip to Settings/Downloads
    val url = rememberSaveable { mutableStateOf("") }
    BackHandler(screen != "home") { screen = if (screen == "login") loginReturn else "home" }

    val view = LocalView.current
    DisposableEffect(Downloader.running) {
        view.keepScreenOn = Downloader.running
        onDispose { }
    }

    AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
        when (s) {
            "downloads" -> DownloadsScreen(onBack = { screen = "home" })
            "settings" -> SettingsScreen(onBack = { screen = "home" }, onLogin = { loginReturn = "settings"; screen = "login" })
            "login" -> InstagramLoginScreen(onDone = { screen = loginReturn })
            else -> HomeScreen(url, sharedUrl, onOpen = { if (it == "login") loginReturn = "home"; screen = it })
        }
    }
}
