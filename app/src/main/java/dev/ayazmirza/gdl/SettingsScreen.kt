package dev.ayazmirza.gdl

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REPO = "https://github.com/ayazmirza54/gallery-dl-wrapper"

@Composable
fun SettingsScreen(onBack: () -> Unit, onLogin: () -> Unit) {
    val context = LocalContext.current
    val version by produceState("…") {
        value = withContext(Dispatchers.IO) { Python.getInstance().getModule("runner").callAttr("version").toString() }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirmLogout by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            // Seal-style tonal toggle card for the main behaviour switch
            Surface(
                onClick = { Prefs.configureFirst.value = !Prefs.configureFirst.value },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Configure before downloading",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = Prefs.configureFirst.value, onCheckedChange = null)
                }
            }

            Header("Accounts")
            SettingRow(
                Icons.Outlined.AccountCircle, "Instagram",
                if (Instagram.loggedIn) "Logged in. Tap to log out." else "Not logged in. Needed for most posts, carousels, reels and stories.",
                onClick = { if (Instagram.loggedIn) confirmLogout = true else onLogin() },
            )

            Header("Display")
            if (Build.VERSION.SDK_INT >= 31) {
                SettingRow(Icons.Outlined.Palette, "Dynamic color", "Use colors from your wallpaper",
                    onClick = { Prefs.dynamicColor.value = !Prefs.dynamicColor.value }) {
                    Switch(checked = Prefs.dynamicColor.value, onCheckedChange = null)
                }
            }
            SettingRow(Icons.Outlined.DarkMode, "Dark theme", null)
            val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 8.dp)) {
                modes.forEachIndexed { i, (key, label) ->
                    SegmentedButton(
                        selected = Prefs.darkTheme.value == key,
                        onClick = { Prefs.darkTheme.value = key },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) { Text(label) }
                }
            }

            Header("Storage")
            SettingRow(Icons.Outlined.Folder, "Download location", Downloader.outDir.path)
            SettingRow(
                Icons.Outlined.Description, "Config file",
                if (Downloader.configFile.isFile) "config.json found. Cookies and logins in it are used."
                else "Put a config.json in the download folder to use cookies, logins and filename formats.",
            )

            Header("About")
            SettingRow(Icons.Outlined.Info, "gallery-dl", "Version $version")
            SettingRow(Icons.Outlined.Code, "Source code", REPO.removePrefix("https://"), onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO)))
            })
        }
    }
    if (confirmLogout) LogoutDialog(onDismiss = { confirmLogout = false })
}

@Composable
private fun LogoutDialog(onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Log out of Instagram?") },
    text = { Text("The saved session is deleted from this phone. You can log in again any time.") },
    confirmButton = { TextButton(onClick = { Instagram.logout(); onDismiss() }) { Text("Log out") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
)

@Composable
private fun Header(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 56.dp, top = 24.dp, bottom = 8.dp),
)

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    summary: String?,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) = ListItem(
    headlineContent = { Text(title) },
    supportingContent = summary?.let { { Text(it) } },
    leadingContent = { Icon(icon, null) },
    trailingContent = trailing,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
)
