package com.unsubd.music.ui.more

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.HomeServerMonitor
import com.unsubd.music.data.HomeServerStore
import com.unsubd.music.data.MusicFolderStore
import com.unsubd.music.overlay.OverlayService
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.theme.AppTheme
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm
import com.unsubd.music.ui.theme.ThemeState
import com.unsubd.music.ui.theme.ThemeStore
import com.unsubd.music.ui.theme.Themes
import com.unsubd.music.widget.UnsubdWidgetProvider

private data class MoreRow(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val action: String,
)

@Composable
fun MoreScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }

    val folderStore = remember { MusicFolderStore.get(context) }
    var folderLabel by remember { mutableStateOf(folderStore.folderLabel) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val mapped = MusicFolderStore.treeUriToPath(uri)
            if (mapped != null) {
                folderStore.folderPath = mapped.first
                folderStore.folderLabel = mapped.second
                folderLabel = mapped.second
                vm.refresh()
            } else {
                dialog = "folderfail"
            }
        }
    }

    var overlayOn by remember { mutableStateOf(OverlayService.isRunning) }

    val serverStore = remember { HomeServerStore.get(context) }
    val serverReachable by HomeServerMonitor.reachable.collectAsStateWithLifecycle()
    var serverRowTick by remember { mutableIntStateOf(0) } // bump to refresh subtitle
    // computed directly in composition (not remembered) so the row always
    // reflects the live connection state after any recomposition
    val serverSubtitle = run {
        serverRowTick // tracked: re-read the store after the dialog saves
        when {
            !serverStore.isActive -> "stream from your own server (Tailscale)"
            serverReachable == true -> "connected — ${serverStore.label}"
            serverReachable == false -> "unreachable — local songs keep playing"
            else -> "connecting…"
        }
    }

    val rows = listOf(
        MoreRow(
            Icons.Rounded.Folder, "Music folder",
            folderLabel?.let { "only songs in: $it" } ?: "Music + Download (default)",
            "folder",
        ),
        MoreRow(Icons.Rounded.Cloud, "Home server", serverSubtitle, "server"),
        MoreRow(
            Icons.Rounded.PictureInPictureAlt, "Floating player",
            if (overlayOn) "on — tap to hide"
            else "music controls over any app (Waze, Maps…)",
            "floating",
        ),
        MoreRow(Icons.Rounded.Download, "Downloads", "listen offline", "downloads"),
        MoreRow(Icons.Rounded.Equalizer, "Equalizer", "sound your way", "equalizer"),
        MoreRow(
            Icons.Rounded.Nightlight, "Sleep timer",
            playerState.sleepTimerMinutesLeft?.let { "stops in $it min" } ?: "stop music later",
            "sleep",
        ),
        MoreRow(
            Icons.Rounded.Palette, "Theme",
            "${ThemeState.current.label} — app, widget & floating player",
            "theme",
        ),
        MoreRow(Icons.Rounded.Info, "About", "version 1.0", "about"),
    )

    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Text(
            "More",
            color = TextWarm, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )

        // stats card
        Surface(
            color = OliveSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(Modifier.padding(20.dp)) {
                val totalMin = songs.sumOf { it.durationMs } / 60000
                Text("${songs.size} songs in your library", color = TextWarm, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${totalMin / 60} hr ${totalMin % 60} min of music",
                    color = Subtle, fontSize = 14.sp,
                )
            }
        }

        LazyColumn {
            items(rows, key = { it.action }) { row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when (row.action) {
                                "equalizer" -> {
                                    val intent = Intent(
                                        "android.media.action.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL"
                                    )
                                    try {
                                        context.startActivity(intent)
                                    } catch (e: ActivityNotFoundException) {
                                        dialog = "noeq"
                                    }
                                }
                                "folder" ->
                                    if (folderStore.isSet) dialog = "folderopts"
                                    else folderPicker.launch(null)
                                "floating" -> {
                                    if (OverlayService.isRunning) {
                                        OverlayService.stop(context)
                                        overlayOn = false
                                    } else if (Settings.canDrawOverlays(context)) {
                                        OverlayService.start(context)
                                        overlayOn = true
                                    } else {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                        )
                                        dialog = "overlayperm"
                                    }
                                }
                                else -> dialog = row.action
                            }
                        }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Icon(row.icon, null, tint = Bone, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.title, color = TextWarm, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(row.subtitle, color = Faint, fontSize = 13.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = Faint)
                }
            }
        }
    }

    when (dialog) {
        "server" -> HomeServerDialog(
            onSaved = {
                serverRowTick++          // refresh the row subtitle
                vm.refresh()             // merge/unmerge server songs
            },
            onDismiss = { dialog = null },
        )
        "sleep" -> SleepTimerDialog(
            current = playerState.sleepTimerMinutesLeft,
            onPick = { PlayerController.setSleepTimer(it); dialog = null },
            onDismiss = { dialog = null },
        )
        "about" -> InfoDialog(
            title = "UNSUBD",
            text = "Version 1.0\n\nSimple music player for your own files — " +
                "olive & bone edition.",
            onDismiss = { dialog = null },
        )
        "downloads" -> InfoDialog(
            title = "Downloads",
            text = "Use the UNSUBD downloader on your PC (or in Termux on this phone) " +
                "to grab songs at original quality with covers and lyrics. " +
                "Anything in your Music folder shows up here automatically.",
            onDismiss = { dialog = null },
        )
        "folderopts" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = OliveSurface,
            title = { Text("Music folder", color = TextWarm, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "UNSUBD only shows songs inside:\n${folderLabel ?: ""}",
                    color = Subtle,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    folderPicker.launch(null)
                }) { Text("Change", color = Bone) }
            },
            dismissButton = {
                TextButton(onClick = {
                    folderStore.clear()
                    folderLabel = null
                    vm.refresh()
                    dialog = null
                }) { Text("Back to default", color = Bone) }
            },
        )
        "folderfail" -> InfoDialog(
            title = "Music folder",
            text = "Couldn't use that folder. Pick a folder from internal storage or the SD card.",
            onDismiss = { dialog = null },
        )
        "theme" -> ThemePickerDialog(
            current = ThemeState.current,
            onPick = {
                ThemeStore.set(context, it)
                UnsubdWidgetProvider.renderAll(context)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        "noeq" -> InfoDialog(
            title = "Equalizer",
            text = "No system equalizer was found on this device.",
            onDismiss = { dialog = null },
        )
        "overlayperm" -> InfoDialog(
            title = "Floating player",
            text = "Allow UNSUBD to \"display over other apps\" on the screen " +
                "that just opened, then come back and tap Floating player again. " +
                "Needed once — Android's rule for every floating app.",
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun SleepTimerDialog(
    current: Int?,
    onPick: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OliveSurface,
        title = { Text("Sleep timer", color = TextWarm, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                listOf(15, 30, 45, 60).forEach { min ->
                    Text(
                        "$min minutes",
                        color = TextWarm, fontSize = 16.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(min) }
                            .padding(vertical = 10.dp),
                    )
                }
                if (current != null) {
                    Text(
                        "Turn off",
                        color = Bone, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(null) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Bone) }
        },
    )
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OliveSurface,
        title = { Text(title, color = TextWarm, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = Subtle) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK", color = Bone) }
        },
    )
}

@Composable
private fun ThemePickerDialog(
    current: AppTheme,
    onPick: (AppTheme) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OliveSurface,
        title = { Text("Theme", color = TextWarm, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Themes.list.forEach { theme ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(theme) }
                            .padding(vertical = 10.dp),
                    ) {
                        // swatch: surface circle with an accent dot
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .background(theme.surface, CircleShape),
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .background(theme.accent, CircleShape)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            theme.label,
                            color = TextWarm, fontSize = 16.sp,
                            fontWeight = if (theme.id == current.id)
                                FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (theme.id == current.id) {
                            Icon(Icons.Rounded.Check, null, tint = Bone)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Bone) }
        },
    )
}
