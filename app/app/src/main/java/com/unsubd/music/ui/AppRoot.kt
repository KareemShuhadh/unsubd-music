package com.unsubd.music.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.unsubd.music.MainViewModel
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.MiniPlayer
import com.unsubd.music.ui.library.LibraryScreen
import com.unsubd.music.ui.lyrics.LyricsScreen
import com.unsubd.music.ui.more.MoreScreen
import com.unsubd.music.ui.player.NowPlayingScreen
import com.unsubd.music.ui.playlists.PlaylistDetailScreen
import com.unsubd.music.ui.playlists.PlaylistsScreen
import com.unsubd.music.ui.queue.QueueScreen
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveBg
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm
import kotlinx.coroutines.launch

object Routes {
    const val LIBRARY = "library"
    const val PLAYLISTS = "playlists"
    const val MORE = "more"
    const val PLAYLIST = "playlist/{playlistId}"
    fun playlist(id: Long) = "playlist/$id"
}

/** Pages of the full-screen player sheet that floats above the library. */
enum class SheetPage { Player, Lyrics, Queue }

private val mainRoutes = setOf(Routes.LIBRARY, Routes.PLAYLISTS, Routes.MORE)

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun hasAudioPermission(context: Context): Boolean {
    val perm = if (Build.VERSION.SDK_INT >= 33)
        Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val context = LocalContext.current
    var granted by rememberSaveable { mutableStateOf(hasAudioPermission(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        granted = result[Manifest.permission.READ_MEDIA_AUDIO] == true ||
                result[Manifest.permission.READ_EXTERNAL_STORAGE] == true
    }

    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(requiredPermissions())
    }

    if (!granted) {
        PermissionScreen(onAsk = { launcher.launch(requiredPermissions()) })
        return
    }

    LaunchedEffect(Unit) { vm.init() }
    AppNav(vm)
}

@Composable
private fun PermissionScreen(onAsk: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Rounded.MusicNote, null, tint = Bone,
            modifier = Modifier.size(96.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text("UNSUBD needs your music", color = TextWarm, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Allow access to audio files so the app can find and play the songs on your phone.",
            color = Subtle, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onAsk,
            colors = ButtonDefaults.buttonColors(containerColor = Bone, contentColor = OliveBg),
        ) { Text("Allow access", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun AppNav(vm: MainViewModel) {
    val nav = rememberNavController()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    // the player is an overlay sheet floating above the library (YTM-style),
    // NOT a nav destination — so swiping it down reveals the library,
    // mini player and bottom nav underneath
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var sheetPage by rememberSaveable { mutableStateOf(SheetPage.Player) }
    val openPlayer = {
        sheetPage = SheetPage.Player
        sheetOpen = true
    }

    BackHandler(enabled = sheetOpen) {
        when (sheetPage) {
            SheetPage.Player -> sheetOpen = false
            else -> sheetPage = SheetPage.Player
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = OliveBg,
            bottomBar = {
                if (route in mainRoutes) {
                    Column {
                        if (playerState.current != null) {
                            MiniPlayer(
                                state = playerState,
                                onOpenPlayer = openPlayer,
                                onToggle = PlayerController::toggle,
                                onNext = PlayerController::next,
                                onPrevious = PlayerController::previous,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                            )
                        }
                        BottomNav(
                            current = route,
                            onSelect = { target ->
                                nav.navigate(target) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Routes.LIBRARY,
                modifier = Modifier.padding(padding),
            ) {
                val sheetEnter = slideInVertically(tween(340)) { it } + fadeIn(tween(340))
                val sheetExit = slideOutVertically(tween(340)) { it } + fadeOut(tween(300))

                composable(Routes.LIBRARY) {
                    LibraryScreen(vm = vm, onOpenPlayer = openPlayer)
                }
                composable(Routes.PLAYLISTS) {
                    PlaylistsScreen(
                        vm = vm,
                        onOpenPlaylist = { id -> nav.navigate(Routes.playlist(id)) },
                    )
                }
                composable(Routes.MORE) {
                    MoreScreen(vm = vm)
                }
                composable(
                    Routes.PLAYLIST,
                    arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                    enterTransition = { sheetEnter },
                    exitTransition = { fadeOut(tween(250)) },
                    popEnterTransition = { fadeIn(tween(250)) },
                    popExitTransition = { sheetExit },
                ) { entry ->
                    PlaylistDetailScreen(
                        vm = vm,
                        playlistId = entry.arguments?.getLong("playlistId") ?: -1L,
                        onClose = { nav.popBackStack() },
                        onOpenPlayer = openPlayer,
                    )
                }
            }
        }

        // full-screen player sheet — covers everything incl. the bottom bar;
        // dragging it down shows the library + mini player underneath.
        // Plain if{} (not AnimatedVisibility) so every open is a FRESH
        // composition — rapid open/swipe cycles can never inherit a
        // stale off-screen drag offset from a previous close.
        if (sheetOpen) {
            PlayerSheet(
                vm = vm,
                page = sheetPage,
                onPageChange = { sheetPage = it },
                onClosed = {
                    sheetOpen = false
                    sheetPage = SheetPage.Player
                },
            )
        }
    }
}

/**
 * Hosts the player sheet pages with a manual slide-up entrance and a
 * slide-down exit for button closes. Swipe-to-dismiss closes instantly
 * instead — the sheet has already animated itself off-screen by then.
 */
@Composable
private fun PlayerSheet(
    vm: MainViewModel,
    page: SheetPage,
    onPageChange: (SheetPage) -> Unit,
    onClosed: () -> Unit,
) {
    val enter = remember { Animatable(1f) } // 1 = fully below the screen
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { enter.animateTo(0f, tween(340)) }

    val requestClose: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                enter.animateTo(1f, tween(300))
                onClosed()
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = enter.value * size.height.toFloat() },
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState == SheetPage.Player) {
                    fadeIn(tween(250)) togetherWith fadeOut(tween(200))
                } else {
                    (slideInVertically(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                        fadeOut(tween(200))
                }
            },
            label = "sheetPage",
        ) { p ->
            when (p) {
                SheetPage.Player -> NowPlayingScreen(
                    vm = vm,
                    onClose = requestClose,
                    onSwipeClose = onClosed,
                    onOpenLyrics = { onPageChange(SheetPage.Lyrics) },
                    onOpenQueue = { onPageChange(SheetPage.Queue) },
                )
                SheetPage.Lyrics -> LyricsScreen(
                    vm = vm,
                    onClose = { onPageChange(SheetPage.Player) },
                )
                SheetPage.Queue -> QueueScreen(
                    vm = vm,
                    onClose = { onPageChange(SheetPage.Player) },
                )
            }
        }
    }
}

@Composable
private fun BottomNav(current: String?, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple(Routes.LIBRARY, "Library", Icons.Rounded.MusicNote),
        Triple(Routes.PLAYLISTS, "Playlists", Icons.Rounded.QueueMusic),
        Triple(Routes.MORE, "More", Icons.Rounded.MoreHoriz),
    )
    NavigationBar(
        containerColor = OliveBg,
        contentColor = Subtle,
    ) {
        items.forEach { (route, label, icon) ->
            val selected = current == route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(route) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontSize = 12.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Bone,
                    selectedTextColor = Bone,
                    unselectedIconColor = Faint,
                    unselectedTextColor = Faint,
                    indicatorColor = OliveSurface,
                ),
            )
        }
    }
}
