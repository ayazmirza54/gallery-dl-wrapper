package dev.ayazmirza.gdl

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

@Composable
fun HomeScreen(urlState: MutableState<String>, sharedUrl: MutableState<String?>, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var url by urlState
    var showConfig by rememberSaveable { mutableStateOf(false) }
    var showLog by rememberSaveable { mutableStateOf(false) }

    fun download() {
        if (url.isBlank() || Downloader.running) return
        if (Prefs.configureFirst.value) showConfig = true else Downloader.start(context, url)
    }

    LaunchedEffect(sharedUrl.value) {
        sharedUrl.value?.let {
            url = it
            sharedUrl.value = null
            download()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { onOpen("settings") }) { Icon(Icons.Outlined.Settings, "Settings") }
                },
                actions = {
                    IconButton(onClick = { showLog = true }) { Icon(Icons.Outlined.Terminal, "Output") }
                    IconButton(onClick = { onOpen("downloads") }) { Icon(Icons.Outlined.PhotoLibrary, "Downloads") }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FloatingActionButton(
                    onClick = { clipboard.getText()?.text?.let { url = (findUrl(it) ?: it).trim() } },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) { Icon(Icons.Outlined.ContentPaste, "Paste link") }
                FloatingActionButton(
                    onClick = { download() },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ) { Icon(Icons.Outlined.Download, "Start download") }
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Row(Modifier.padding(top = 24.dp)) {
                Text("gallery-dl", style = MaterialTheme.typography.displaySmall)
                AnimatedVisibility(Downloader.running) {
                    CircularProgressIndicator(
                        Modifier.padding(start = 12.dp, top = 2.dp).size(18.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            }
            val failed = Downloader.lastExit.let { it != null && it != 0 } && !Downloader.cancelled
            // gallery-dl reports a missing/expired Instagram session as a redirect to the login or home page
            val sessionRejected = Downloader.lastError.orEmpty().let { "redirect to login page" in it || "redirect to home page" in it }
            val needsLogin = failed && Instagram.matches(Downloader.url) && (!Instagram.loggedIn || sessionRejected)
            Text(
                when {
                    needsLogin && Instagram.loggedIn -> "Instagram rejected your saved login (expired or logged out). Tap to log in again."
                    needsLogin -> "Instagram needs you to log in for this. Tap to log in."
                    else -> statusText()
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable(enabled = Downloader.running || failed) {
                        when {
                            Downloader.running -> Downloader.cancel()
                            needsLogin -> onOpen("login")
                            else -> showLog = true
                        }
                    },
            )
            Spacer(Modifier.height(24.dp))
            AnimatedVisibility(Downloader.running || Downloader.items.isNotEmpty()) {
                Column {
                    PreviewCard()
                    Spacer(Modifier.height(24.dp))
                }
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Link") },
                placeholder = { Text("https://…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { download() }),
                trailingIcon = {
                    if (url.isNotEmpty()) IconButton(onClick = { url = "" }) { Icon(Icons.Outlined.Clear, "Clear link") }
                },
            )
            Spacer(Modifier.height(160.dp)) // keeps the field clear of the FABs
        }
    }

    if (showConfig) {
        ConfigureSheet(
            url = url,
            onDismiss = { showConfig = false },
            onLogin = {
                showConfig = false
                onOpen("login")
            },
            onDownload = { range ->
                showConfig = false
                Downloader.start(context, url, range)
            },
        )
    }
    if (showLog) LogSheet(onDismiss = { showLog = false })
}

private fun statusText(): String {
    val d = Downloader
    val counts = buildString {
        append("${d.files.size} new")
        if (d.skipped > 0) append(" · ${d.skipped} already downloaded")
    }
    return when {
        d.running && d.cancelled -> "Cancelling…"
        d.running -> "Downloading: $counts. Tap to cancel."
        d.cancelled -> "Cancelled: $counts."
        d.lastExit == 0 -> "Done: $counts."
        d.lastExit != null -> "Failed: ${d.lastError ?: "exit code ${d.lastExit}"}. Tap to see output."
        else -> "Paste or share a link from Instagram, X, Reddit, Pixiv and hundreds of other sites."
    }
}

@Composable
private fun PreviewCard() {
    val context = LocalContext.current
    val items = Downloader.items
    val pager = rememberPagerState { items.size.coerceAtLeast(1) }
    // follow new files while downloading; afterwards the user swipes freely
    LaunchedEffect(items.size) {
        if (Downloader.running && items.isNotEmpty()) pager.animateScrollToPage(items.size - 1)
    }
    val current = items.getOrNull(pager.currentPage)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f) // taller would push the link field under the FABs on a 6.4" phone
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            HorizontalPager(pager, Modifier.matchParentSize()) { i ->
                val f = items.getOrNull(i)
                if (f == null) {
                    Box(Modifier.fillMaxSize()) {
                        Icon(
                            Icons.Outlined.Image, null,
                            Modifier.align(Alignment.Center).size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Box(Modifier.fillMaxSize().clickable { openFile(context, f) }) {
                        AsyncImage(model = f, contentDescription = f.name, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        if (f.extension.lowercase() in VIDEOS) {
                            Icon(Icons.Filled.PlayCircle, "Video", Modifier.align(Alignment.Center).size(56.dp), tint = Color.White)
                        }
                    }
                }
            }
            if (items.size > 1) {
                // Instagram-style "2/7" badge and page dots
                Text(
                    "${pager.currentPage + 1}/${items.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val dots = items.size.coerceAtMost(12) // keep long galleries from overflowing
                    val active = pager.currentPage * dots / items.size
                    repeat(dots) { i ->
                        Box(
                            Modifier
                                .size(if (i == active) 8.dp else 6.dp)
                                .background(Color.White.copy(alpha = if (i == active) 1f else 0.5f), CircleShape),
                        )
                    }
                }
            }
        }
        Column(Modifier.padding(16.dp)) {
            Text(
                current?.name ?: "Looking for files…",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                // e.g. "instagram · natgeo" (gallery-dl's folders) and how much of the job finished
                listOfNotNull(
                    current?.parentFile?.relativeTo(Downloader.outDir)?.path?.replace("/", " · ")?.ifEmpty { null },
                    "${Downloader.files.size} new" + if (Downloader.skipped > 0) ", ${Downloader.skipped} already saved" else "",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (Downloader.running) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun ConfigureSheet(url: String, onDismiss: () -> Unit, onLogin: () -> Unit, onDownload: (range: String) -> Unit) {
    var range by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Icon(Icons.Outlined.DoneAll, null, Modifier.align(Alignment.CenterHorizontally))
            Text(
                "Configure before downloading",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            Text(
                url,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )

            if (Instagram.matches(url) && !Instagram.loggedIn) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Log in to Instagram", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Instagram blocks most posts, carousels, reels and all stories unless you're logged in. " +
                                "Your session stays on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        FilledTonalButton(onClick = onLogin, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) {
                            Text("Log in")
                        }
                    }
                }
            }

            SectionLabel("General")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrefChip("Write metadata", Prefs.writeMetadata)
                PrefChip("Write info.json", Prefs.writeInfoJson)
                PrefChip("Re-download existing", Prefs.noSkip)
                PrefChip("Download archive", Prefs.useArchive)
            }

            SectionLabel("Advanced")
            OutlinedTextField(
                value = range,
                onValueChange = { range = it },
                label = { Text("Range") },
                placeholder = { Text("e.g. 1-20") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = Prefs.extraArgs.value,
                onValueChange = { Prefs.extraArgs.value = it },
                label = { Text("Extra gallery-dl options") },
                placeholder = { Text("e.g. --filter \"extension == 'jpg'\"") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )

            Row(
                Modifier.align(Alignment.End).padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Cancel, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cancel")
                }
                Button(onClick = { onDownload(range) }) {
                    Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Download")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
)

@Composable
private fun PrefChip(label: String, pref: BoolPref) = FilterChip(
    selected = pref.value,
    onClick = { pref.value = !pref.value },
    label = { Text(label) },
    leadingIcon = if (pref.value) {
        { Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
    } else null,
)

@Composable
private fun LogSheet(onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(Downloader.log) { scroll.scrollTo(scroll.maxValue) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Output", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { clipboard.setText(AnnotatedString(Downloader.log)) }) {
                Icon(Icons.Outlined.ContentCopy, "Copy output")
            }
        }
        SelectionContainer {
            Text(
                Downloader.log.ifEmpty { "Nothing yet. gallery-dl's output appears here while it runs." },
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(scroll)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}
