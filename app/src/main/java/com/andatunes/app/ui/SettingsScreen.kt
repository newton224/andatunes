package com.andatunes.app.ui

import com.andatunes.app.playback.PlayerService
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.andatunes.app.BuildConfig
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.account.AccountViewModel
import com.andatunes.app.data.Backup
import com.andatunes.app.data.Http
import com.andatunes.app.data.Prefs
import com.andatunes.app.data.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** Each section and the words the search box matches. */
val settingsSections: List<Triple<String, ImageVector, String>> = listOf(
    Triple("Account", Icons.Rounded.Person, "profile sign in out email"),
    Triple("Playback", Icons.Rounded.PlayCircle, "autoplay speed skip silence"),
    Triple("Lock screen", Icons.Rounded.Lock, "clock style edge lights buttons overlay"),
    Triple("Widgets", Icons.Rounded.Widgets, "home screen"),
    Triple("Notification", Icons.Rounded.Notifications, "buttons shuffle repeat download"),
    Triple("Lyrics", Icons.Rounded.Lyrics, "style size alignment karaoke"),
    Triple("Equalizer", Icons.Rounded.Equalizer, "sound bass treble eq"),
    Triple("Downloads", Icons.Rounded.Download, "wifi offline remove"),
    Triple("Appearance", Icons.Rounded.Contrast, "dark mode theme banner"),
    Triple("Local music", Icons.Rounded.Folder, "phone songs short clips scan"),
    Triple("Storage", Icons.Rounded.Storage, "space cache size"),
    Triple("Privacy and data", Icons.Rounded.VisibilityOff, "history statistics clear"),
    Triple("Backup", Icons.Rounded.Upload, "restore export import"),
    Triple("Updates", Icons.Rounded.SystemUpdate, "new version"),
    Triple("About", Icons.Rounded.Info, "version credits"),
)

@Composable
fun SettingsList(onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search settings") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp),
        )
        settingsSections.filter { (name, _, words) -> "$name $words".contains(query.trim(), ignoreCase = true) }
            .forEach { (name, icon, _) -> Item(name, icon = icon) { onOpen(name) } }
    }
}

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsPage(section: String, vm: PlayerViewModel, account: AccountViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (section) {
            "Account" -> {
                Item(account.name.ifEmpty { "No name yet" }, account.email ?: "Not signed in")
                if (account.signedIn) Item("Sign out", icon = Icons.Rounded.Logout) { account.signOut() }
                else Item("Sign in", icon = Icons.Rounded.Login) { account.showLogin() }
            }
            "Playback" -> {
                Switch("AutoPlay", "Keep playing similar music when the queue ends", Prefs.autoplay) { Prefs.autoplay = it }
                Switch("Skip silence", "Jump over quiet gaps in songs", Prefs.skipSilence) { Prefs.skipSilence = it }
                WithOthers()
                Text("Playback speed", Modifier.padding(start = 8.dp), color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f).forEach {
                        FilterChip(selected = Prefs.speed == it, onClick = { Prefs.speed = it }, label = { Text("${it}x") })
                    }
                }
            }
            "Equalizer" -> EqualizerControls()
            "Lyrics" -> LyricsStyleChoices()
            "Notification" -> {
                Text("Android shows two extra buttons beside previous, play and next.", color = Muted)
                PlayerService.notificationChoices.forEach {
                    FilterChip(
                        selected = Prefs.text("notificationButtons", PlayerService.notificationChoices.first()) == it,
                        onClick = { Prefs.setText("notificationButtons", it) },
                        label = { Text(it) },
                    )
                }
                Text("Mode switches between shuffle, repeat all and repeat one.", color = Muted)
            }
            "Lock screen" -> LockSettings()
            "Widgets" -> WidgetSettings()
            "Downloads" -> {
                Switch("Wi-Fi only", "Do not download on mobile data", Prefs.wifiOnly) { Prefs.wifiOnly = it }
                Item("Remove all downloads", "${vm.downloads.size} songs saved", Icons.Rounded.Delete) { vm.removeAllDownloads() }
            }
            "Appearance" -> {
                Switch("Dark mode", "Deep teal background", Prefs.dark) { Prefs.dark = it }
                Switch("Sliding picks", "Scroll the home picks by itself", Prefs.autoBanner) { Prefs.autoBanner = it }
            }
            "Local music" -> {
                Switch("Hide short clips", "Leave out files under 30 seconds", Prefs.hideShort) {
                    Prefs.hideShort = it
                    vm.loadPhone()
                }
                Item("Scan again", "${vm.phone.size} songs found", Icons.Rounded.Refresh) { vm.loadPhone() }
            }
            "Storage" -> {
                var cleared by remember { mutableIntStateOf(0) }
                val downloads = remember(vm.downloads) { size(File(context.filesDir, "downloads")) }
                val images = remember(cleared) { context.imageLoader.diskCache?.size ?: 0 }
                Item("Downloaded songs", megabytes(downloads), Icons.Rounded.Download)
                Item("Clear cover cache", megabytes(images), Icons.Rounded.Delete) {
                    context.imageLoader.diskCache?.clear()
                    context.imageLoader.memoryCache?.clear()
                    cleared++
                }
            }
            "Privacy and data" -> {
                Switch("Listening history", "Used for your statistics. It stays on this phone.", Prefs.history) { Prefs.history = it }
                var asked by remember { mutableStateOf(false) }
                Item(
                    if (asked) "Tap again to delete" else "Clear listening history",
                    "This cannot be undone", Icons.Rounded.Delete,
                ) {
                    if (asked) {
                        Stats.clear(context)
                        com.andatunes.app.data.Recents.clear(context)
                    }
                    asked = !asked
                }
            }
            "Backup" -> BackupItems(vm, account)
            "Updates" -> {
                var status by remember { mutableStateOf("You have version ${BuildConfig.VERSION_NAME}") }
                var link by remember { mutableStateOf<String?>(null) }
                Item("Check for updates", status, Icons.Rounded.Refresh) {
                    status = "Checking..."
                    scope.launch {
                        val latest = withContext(Dispatchers.IO) { runCatching { latestRelease() }.getOrNull() }
                        when {
                            latest == null -> status = "Could not check. Try again."
                            latest.first == BuildConfig.VERSION_NAME -> status = "You have the latest version"
                            else -> {
                                status = "Version ${latest.first} is available"
                                link = latest.second
                            }
                        }
                    }
                }
                link?.let { url -> Item("Download update", icon = Icons.Rounded.Download) { browse(context, url) } }
            }
            "About" -> {
                Item("Andatunes ${BuildConfig.VERSION_NAME}", "Your music, your way", Icons.Rounded.Info)
                Item("Streaming by Audius", "Music belongs to its artists") { browse(context, "https://audius.co") }
                Item("Lyrics by LRCLIB", "A free community database") { browse(context, "https://lrclib.net") }
            }
        }
    }
}

@Composable
private fun BackupItems(vm: PlayerViewModel, account: AccountViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun run(done: String, work: (Context) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { work(context) } }
            vm.reloadSaved()
            account.message = if (result.isSuccess) done else "That did not work: ${result.exceptionOrNull()?.message}"
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) run("Backup saved") { Backup.write(it, uri) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run("Backup restored") { Backup.read(it, uri) }
    }
    Item("Back up", "Favourites and listening history", Icons.Rounded.Upload) { save.launch("andatunes-backup.json") }
    Item("Restore", "Choose a backup file", Icons.Rounded.Download) { open.launch(arrayOf("*/*")) }
}

@Composable
private fun Item(title: String, text: String? = null, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 16.dp), Teal)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (text != null) Text(text, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
    }
}

@Composable
private fun Switch(title: String, text: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).clickable { change(!on) }.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(text, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(on, change, colors = SwitchDefaults.colors(checkedTrackColor = Teal, checkedThumbColor = Color.White))
    }
}

private fun size(dir: File): Long = dir.walk().filter { it.isFile }.sumOf { it.length() }

private fun megabytes(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)

private fun browse(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** Version and download address of the newest release on GitHub. */
private fun latestRelease(): Pair<String, String> {
    val o = JSONObject(Http.text("https://api.github.com/repos/newton224/andatunes/releases/latest"))
    return o.getString("tag_name").removePrefix("v") to
        o.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
}
