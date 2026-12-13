package com.picxy.files

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.picxy.files.data.FileSortOption
import com.picxy.files.data.FilesSettings
import com.picxy.files.data.FilesStorage
import com.picxy.files.ui.components.ProvideFilesHaptics
import com.picxy.files.ui.screens.BuiltInImageViewer
import com.picxy.files.ui.screens.BuiltInTextEditorViewer
import com.picxy.files.ui.screens.FilesHomeScreen
import com.picxy.files.ui.screens.FilesSettingsScreen
import com.picxy.files.ui.theme.PicxyFilesTheme
import com.picxy.files.util.FileOperations
import com.picxy.files.util.StoragePermissionHelper
import java.io.File

private sealed class FilesRoute {
    data object Home : FilesRoute()
    data object Settings : FilesRoute()
    data class ImageViewer(val file: File) : FilesRoute()
    data class TextViewer(val file: File) : FilesRoute()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PicxyFilesTheme {
                PicxyFilesApp()
            }
        }
    }
}

@Composable
private fun PicxyFilesApp() {
    val context = LocalContext.current
    val storage = remember { FilesStorage(context) }

    var settings by remember { mutableStateOf(storage.loadSettings()) }
    var favorites by remember { mutableStateOf(storage.loadFavorites()) }
    var route by remember { mutableStateOf<FilesRoute>(FilesRoute.Home) }
    var hasPerm by remember { mutableStateOf(StoragePermissionHelper.hasFullStorageAccess(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPerm = StoragePermissionHelper.hasFullStorageAccess(context)
    }

    val legacyPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPerm = StoragePermissionHelper.hasFullStorageAccess(context)
    }

    fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            StoragePermissionHelper.openAllFilesAccessSettings(context)
        } else {
            legacyPermLauncher.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            )
        }
    }

    fun updateSettings(updated: FilesSettings) {
        settings = updated
        storage.saveSettings(updated)
    }

    fun shareFile(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = FileOperations.guessMimeType(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
        }
    }

    fun openExternal(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, FileOperations.guessMimeType(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
        }
    }

    BackHandler(enabled = route == FilesRoute.Settings) { route = FilesRoute.Home }

    ProvideFilesHaptics(enabled = settings.hapticsEnabled) {
        AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "files_nav"
        ) { current ->
            when (current) {
                is FilesRoute.Home -> FilesHomeScreen(
                    settings = settings,
                    hasStoragePermission = hasPerm,
                    favorites = favorites,
                    onRequestStoragePermission = { requestStoragePermission() },
                    onToggleFavorite = { path ->
                        val next = if (favorites.contains(path)) favorites - path else favorites + path
                        favorites = next
                        storage.saveFavorites(next)
                    },
                    onOpenImageViewer = { route = FilesRoute.ImageViewer(it) },
                    onOpenTextViewer = { route = FilesRoute.TextViewer(it) },
                    onOpenExternal = { openExternal(it) },
                    onShareFile = { shareFile(it) },
                    onCycleSort = {
                        val nextIdx = (settings.sortOption.ordinal + 1) % FileSortOption.entries.size
                        updateSettings(settings.copy(sortOption = FileSortOption.entries[nextIdx]))
                    },
                    onOpenSettings = { route = FilesRoute.Settings }
                )

                is FilesRoute.Settings -> FilesSettingsScreen(
                    settings = settings,
                    hasStoragePermission = hasPerm,
                    onRequestStoragePermission = { requestStoragePermission() },
                    onUpdateSettings = { updateSettings(it) },
                    onBack = { route = FilesRoute.Home }
                )

                is FilesRoute.ImageViewer -> BuiltInImageViewer(
                    file = current.file,
                    onShare = { shareFile(current.file) },
                    onBack = { route = FilesRoute.Home }
                )

                is FilesRoute.TextViewer -> BuiltInTextEditorViewer(
                    file = current.file,
                    onBack = { route = FilesRoute.Home }
                )
            }
        }
    }
}
