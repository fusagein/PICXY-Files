package com.picxy.files.ui.screens

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.picxy.files.R
import com.picxy.files.data.FileSortOption
import com.picxy.files.data.FilesSettings
import com.picxy.files.ui.components.FileInspectorSheetContent
import com.picxy.files.ui.components.FilesIconButton
import com.picxy.files.ui.components.TablerIcon
import com.picxy.files.ui.components.iconForCategory
import com.picxy.files.ui.components.iconForFile
import com.picxy.files.ui.theme.InterFontFamily
import com.picxy.files.ui.theme.PicxyColors
import com.picxy.files.util.FileCategory
import com.picxy.files.util.FileOperations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class FilesTab(val label: String) {
    OVERVIEW("Overview"),
    BROWSE("Browse")
}

enum class ClipboardMode { COPY, CUT }

data class FileClipboard(
    val files: List<File>,
    val mode: ClipboardMode
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesHomeScreen(
    settings: FilesSettings,
    hasStoragePermission: Boolean,
    favorites: Set<String>,
    onRequestStoragePermission: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenImageViewer: (File) -> Unit,
    onOpenTextViewer: (File) -> Unit,
    onOpenExternal: (File) -> Unit,
    onShareFile: (File) -> Unit,
    onCycleSort: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val rootStorage = remember { Environment.getExternalStorageDirectory() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(FilesTab.OVERVIEW) }
    var currentDir by remember { mutableStateOf(rootStorage) }
    var activeCategory by remember { mutableStateOf<FileCategory?>(null) }
    var dirFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<File>>(emptyList()) }

    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clipboard by remember { mutableStateOf<FileClipboard?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Dialog / Sheet states
    var actionTarget by remember { mutableStateOf<File?>(null) }
    var inspectTarget by remember { mutableStateOf<File?>(null) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTargets by remember { mutableStateOf<List<File>>(emptyList()) }
    var showCreateDialog by remember { mutableStateOf<Boolean?>(null) } // true=folder, false=file
    var createInput by remember { mutableStateOf("") }

    val stats = remember(refreshTick, hasStoragePermission) {
        FileOperations.getStorageStats(rootStorage)
    }

    fun sortFiles(raw: List<File>): List<File> {
        val comparator: Comparator<File> = when (settings.sortOption) {
            FileSortOption.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOption.DATE -> compareBy { it.lastModified() }
            FileSortOption.SIZE -> compareBy { if (it.isDirectory) -1L else it.length() }
            FileSortOption.TYPE -> compareBy<File> { it.extension.lowercase() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val ordered = if (settings.ascending) raw.sortedWith(comparator) else raw.sortedWith(comparator.reversed())
        return if (settings.foldersFirst) {
            ordered.filter { it.isDirectory } + ordered.filter { !it.isDirectory }
        } else {
            ordered
        }
    }

    // Load current directory or active category
    LaunchedEffect(currentDir, activeCategory, settings, refreshTick, hasStoragePermission) {
        if (!hasStoragePermission) {
            dirFiles = emptyList()
            return@LaunchedEffect
        }
        isScanning = true
        dirFiles = withContext(Dispatchers.IO) {
            val cat = activeCategory
            if (cat != null) {
                FileOperations.scanCategory(rootStorage, cat, settings.showHidden)
            } else {
                val children = currentDir.listFiles()?.toList() ?: emptyList()
                val filtered = if (settings.showHidden) children else children.filterNot { it.name.startsWith(".") }
                sortFiles(filtered)
            }
        }
        isScanning = false
    }

    // Live search
    LaunchedEffect(searchQuery, currentDir, settings.showHidden) {
        if (searchQuery.isBlank() || !hasStoragePermission) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        isScanning = true
        searchResults = withContext(Dispatchers.IO) {
            FileOperations.searchRecursive(currentDir, searchQuery, settings.showHidden)
        }
        isScanning = false
    }

    fun openFileSmart(file: File) {
        if (file.isDirectory) {
            activeCategory = null
            searchQuery = ""
            currentDir = file
            selectedTab = FilesTab.BROWSE
        } else if (FileOperations.isImage(file)) {
            onOpenImageViewer(file)
        } else if (FileOperations.isTextViewable(file)) {
            onOpenTextViewer(file)
        } else {
            onOpenExternal(file)
        }
    }

    // Back navigation climbs up folders or exits category/selection cleanly
    BackHandler(
        enabled = selectedPaths.isNotEmpty() ||
            activeCategory != null ||
            (selectedTab == FilesTab.BROWSE && currentDir.absolutePath != rootStorage.absolutePath)
    ) {
        when {
            selectedPaths.isNotEmpty() -> selectedPaths = emptySet()
            activeCategory != null -> {
                activeCategory = null
                selectedTab = FilesTab.OVERVIEW
            }
            currentDir.parentFile != null && currentDir.absolutePath != rootStorage.absolutePath -> {
                currentDir = currentDir.parentFile!!
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PicxyColors.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header or Multi-Select Batch Bar
        if (selectedPaths.isNotEmpty()) {
            val selectedFiles = remember(selectedPaths, dirFiles, searchResults) {
                (dirFiles + searchResults).distinctBy { it.absolutePath }.filter { selectedPaths.contains(it.absolutePath) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilesIconButton(onClick = { selectedPaths = emptySet() }, size = 36.dp) { tint ->
                        TablerIcon(R.drawable.ic_tabler_x, tint = tint, size = 17.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("${selectedFiles.size} selected", style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilesIconButton(
                        onClick = {
                            clipboard = FileClipboard(selectedFiles, ClipboardMode.COPY)
                            selectedPaths = emptySet()
                            statusBanner = "${selectedFiles.size} item(s) copied"
                        },
                        size = 36.dp
                    ) { tint -> TablerIcon(R.drawable.ic_tabler_copy, tint = tint, size = 16.dp) }

                    FilesIconButton(
                        onClick = {
                            clipboard = FileClipboard(selectedFiles, ClipboardMode.CUT)
                            selectedPaths = emptySet()
                            statusBanner = "${selectedFiles.size} item(s) ready to move"
                        },
                        size = 36.dp
                    ) { tint -> TablerIcon(R.drawable.ic_tabler_scissors, tint = tint, size = 16.dp) }

                    FilesIconButton(
                        onClick = {
                            val itemsToZip = selectedFiles
                            selectedPaths = emptySet()
                            scope.launch {
                                val dest = FileOperations.resolveNonConflictingFile(currentDir, "archive.zip")
                                val ok = withContext(Dispatchers.IO) { FileOperations.zipFiles(itemsToZip, dest) }
                                statusBanner = if (ok) "Created ${dest.name}" else "ZIP creation failed"
                                refreshTick++
                            }
                        },
                        size = 36.dp
                    ) { tint -> TablerIcon(R.drawable.ic_tabler_file_zip, tint = tint, size = 16.dp) }

                    FilesIconButton(
                        onClick = { deleteTargets = selectedFiles },
                        filled = true,
                        size = 36.dp
                    ) { tint -> TablerIcon(R.drawable.ic_tabler_trash, tint = tint, size = 16.dp) }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("PICXY FILES", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = activeCategory?.label ?: if (selectedTab == FilesTab.OVERVIEW) "Storage" else currentDir.name.ifBlank { "Internal" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = PicxyColors.PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PicxyColors.SurfaceDark)
                            .border(1.dp, PicxyColors.Hairline, CircleShape)
                            .padding(3.dp)
                    ) {
                        FilesTab.entries.forEach { tab ->
                            val active = tab == selectedTab && activeCategory == null
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) PicxyColors.PureWhite else PicxyColors.SurfaceDark)
                                    .clickable {
                                        activeCategory = null
                                        selectedTab = tab
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (active) PicxyColors.PureBlack else PicxyColors.TextSecondary)
                            }
                        }
                    }

                    FilesIconButton(onClick = onOpenSettings, size = 36.dp) { tint ->
                        TablerIcon(R.drawable.ic_tabler_settings, tint = tint, size = 18.dp)
                    }
                }
            }
        }

        // Permission Gate if All Files Access not granted
        if (!hasStoragePermission) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PicxyColors.SurfaceDark)
                        .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(24.dp))
                        .padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TablerIcon(R.drawable.ic_tabler_shield_check, tint = PicxyColors.PureWhite, size = 34.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("All Files Access Required", style = MaterialTheme.typography.titleLarge, color = PicxyColors.PureWhite)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Grant full storage access so PICXY Files can browse folders, manage archives, inspect SHA-256 hashes, and edit files natively.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PicxyColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(PicxyColors.PureWhite)
                            .clickable { onRequestStoragePermission() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Allow Storage Access", style = MaterialTheme.typography.labelLarge, color = PicxyColors.PureBlack)
                    }
                }
            }
        } else {
            // Optional Status Banner
            AnimatedVisibility(visible = statusBanner != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PicxyColors.SurfaceElevated)
                        .border(1.dp, PicxyColors.SubtleBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(statusBanner ?: "", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.PureWhite)
                    TablerIcon(
                        R.drawable.ic_tabler_x,
                        tint = PicxyColors.TextSecondary,
                        size = 14.dp,
                        modifier = Modifier.clickable { statusBanner = null }
                    )
                }
            }

            // Clipboard Paste Bar
            AnimatedVisibility(visible = clipboard != null && selectedTab == FilesTab.BROWSE && activeCategory == null) {
                val cb = clipboard
                if (cb != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PicxyColors.PureWhite)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TablerIcon(R.drawable.ic_tabler_clipboard, tint = PicxyColors.PureBlack, size = 16.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${cb.files.size} to ${if (cb.mode == ClipboardMode.COPY) "copy" else "move"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PicxyColors.PureBlack
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Paste Here",
                                style = MaterialTheme.typography.labelLarge,
                                color = PicxyColors.PureBlack,
                                modifier = Modifier.clickable {
                                    val targetDir = currentDir
                                    clipboard = null
                                    scope.launch {
                                        var okCount = 0
                                        withContext(Dispatchers.IO) {
                                            cb.files.forEach { src ->
                                                val ok = if (cb.mode == ClipboardMode.COPY) {
                                                    FileOperations.copyRecursive(src, targetDir)
                                                } else {
                                                    FileOperations.moveRecursive(src, targetDir)
                                                }
                                                if (ok) okCount++
                                            }
                                        }
                                        statusBanner = "Completed for $okCount item(s)"
                                        refreshTick++
                                    }
                                }
                            )
                            TablerIcon(
                                R.drawable.ic_tabler_x,
                                tint = PicxyColors.PureBlack,
                                size = 16.dp,
                                modifier = Modifier.clickable { clipboard = null }
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = if (activeCategory != null) FilesTab.BROWSE else selectedTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.weight(1f),
                label = "files_tab_anim"
            ) { tab ->
                if (tab == FilesTab.OVERVIEW) {
                    OverviewContent(
                        stats = stats,
                        rootStorage = rootStorage,
                        favorites = favorites,
                        onSelectCategory = { cat ->
                            activeCategory = cat
                            selectedTab = FilesTab.BROWSE
                        },
                        onOpenFolder = { dir ->
                            activeCategory = null
                            currentDir = dir
                            selectedTab = FilesTab.BROWSE
                        },
                        onOpenFavorite = { f -> openFileSmart(f) }
                    )
                } else {
                    BrowseContent(
                        rootStorage = rootStorage,
                        currentDir = currentDir,
                        activeCategory = activeCategory,
                        files = if (searchQuery.isNotBlank()) searchResults else dirFiles,
                        isScanning = isScanning,
                        searchQuery = searchQuery,
                        selectedPaths = selectedPaths,
                        favorites = favorites,
                        onSearchChange = { searchQuery = it },
                        onNavigateDir = { dir ->
                            activeCategory = null
                            searchQuery = ""
                            currentDir = dir
                        },
                        onCycleSort = onCycleSort,
                        onNewFolder = {
                            createInput = ""
                            showCreateDialog = true
                        },
                        onNewFile = {
                            createInput = ""
                            showCreateDialog = false
                        },
                        onFileClick = { file ->
                            if (selectedPaths.isNotEmpty()) {
                                selectedPaths = if (selectedPaths.contains(file.absolutePath)) selectedPaths - file.absolutePath else selectedPaths + file.absolutePath
                            } else {
                                openFileSmart(file)
                            }
                        },
                        onFileLongClick = { file ->
                            selectedPaths = selectedPaths + file.absolutePath
                        },
                        onFileMore = { file -> actionTarget = file }
                    )
                }
            }
        }
    }

    // Per-File Action Bottom Sheet
    if (actionTarget != null) {
        val target = actionTarget!!
        val isFav = favorites.contains(target.absolutePath)
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = PicxyColors.SurfaceDark,
            contentColor = PicxyColors.PureWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(target.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(4.dp))

                ActionSheetTile(R.drawable.ic_tabler_external_link, if (target.isDirectory) "Open Folder" else "Open") {
                    actionTarget = null
                    openFileSmart(target)
                }
                if (target.isFile && FileOperations.isZip(target)) {
                    ActionSheetTile(R.drawable.ic_tabler_archive, "Extract ZIP Here") {
                        actionTarget = null
                        val outDir = FileOperations.resolveNonConflictingFile(target.parentFile ?: currentDir, target.nameWithoutExtension)
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { FileOperations.unzipFile(target, outDir) }
                            statusBanner = if (ok) "Extracted to ${outDir.name}" else "Extraction failed"
                            refreshTick++
                        }
                    }
                }
                ActionSheetTile(R.drawable.ic_tabler_file_zip, "Compress to ZIP") {
                    actionTarget = null
                    scope.launch {
                        val dest = FileOperations.resolveNonConflictingFile(target.parentFile ?: currentDir, "${target.nameWithoutExtension}.zip")
                        val ok = withContext(Dispatchers.IO) { FileOperations.zipFiles(listOf(target), dest) }
                        statusBanner = if (ok) "Created ${dest.name}" else "Compression failed"
                        refreshTick++
                    }
                }
                ActionSheetTile(R.drawable.ic_tabler_copy, "Copy") {
                    clipboard = FileClipboard(listOf(target), ClipboardMode.COPY)
                    actionTarget = null
                    statusBanner = "Copied ${target.name}"
                }
                ActionSheetTile(R.drawable.ic_tabler_scissors, "Move (Cut)") {
                    clipboard = FileClipboard(listOf(target), ClipboardMode.CUT)
                    actionTarget = null
                    statusBanner = "Ready to move ${target.name}"
                }
                ActionSheetTile(R.drawable.ic_tabler_pencil, "Rename") {
                    renameTarget = target
                    renameInput = target.name
                    actionTarget = null
                }
                ActionSheetTile(R.drawable.ic_tabler_star, if (isFav) "Remove from Favorites" else "Add to Favorites") {
                    onToggleFavorite(target.absolutePath)
                    actionTarget = null
                }
                if (target.isFile) {
                    ActionSheetTile(R.drawable.ic_tabler_share, "Share") {
                        actionTarget = null
                        onShareFile(target)
                    }
                }
                ActionSheetTile(R.drawable.ic_tabler_info_circle, "Properties & SHA-256") {
                    inspectTarget = target
                    actionTarget = null
                }
                ActionSheetTile(R.drawable.ic_tabler_trash, "Delete") {
                    actionTarget = null
                    if (settings.confirmDelete) {
                        deleteTargets = listOf(target)
                    } else {
                        scope.launch {
                            withContext(Dispatchers.IO) { target.deleteRecursively() }
                            refreshTick++
                        }
                    }
                }
            }
        }
    }

    // Properties & SHA-256 Inspector Sheet
    if (inspectTarget != null) {
        ModalBottomSheet(
            onDismissRequest = { inspectTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = PicxyColors.SurfaceDark,
            contentColor = PicxyColors.PureWhite
        ) {
            FileInspectorSheetContent(file = inspectTarget!!, onClose = { inspectTarget = null })
        }
    }

    // Rename Dialog
    if (renameTarget != null) {
        val target = renameTarget!!
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = PicxyColors.SurfaceDark,
            titleContentColor = PicxyColors.PureWhite,
            title = { Text("Rename", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PicxyColors.PureWhite,
                        unfocusedBorderColor = PicxyColors.Hairline,
                        focusedTextColor = PicxyColors.PureWhite,
                        unfocusedTextColor = PicxyColors.PureWhite,
                        cursorColor = PicxyColors.PureWhite
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = renameInput.trim()
                    if (clean.isNotEmpty() && target.parentFile != null) {
                        val dest = File(target.parentFile, clean)
                        val ok = target.renameTo(dest)
                        statusBanner = if (ok) "Renamed to $clean" else "Rename failed"
                        refreshTick++
                    }
                    renameTarget = null
                }) { Text("Save", color = PicxyColors.PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = PicxyColors.TextSecondary) }
            }
        )
    }

    // Create Folder / File Dialog
    if (showCreateDialog != null) {
        val isFolder = showCreateDialog!!
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            containerColor = PicxyColors.SurfaceDark,
            titleContentColor = PicxyColors.PureWhite,
            title = { Text(if (isFolder) "New Folder" else "New Text File", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = createInput,
                    onValueChange = { createInput = it },
                    placeholder = { Text(if (isFolder) "Folder name" else "notes.txt", color = PicxyColors.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PicxyColors.PureWhite,
                        unfocusedBorderColor = PicxyColors.Hairline,
                        focusedTextColor = PicxyColors.PureWhite,
                        unfocusedTextColor = PicxyColors.PureWhite,
                        cursorColor = PicxyColors.PureWhite
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = createInput.trim()
                    if (name.isNotEmpty()) {
                        val dest = FileOperations.resolveNonConflictingFile(currentDir, name)
                        val ok = if (isFolder) dest.mkdirs() else runCatching { dest.createNewFile() }.getOrDefault(false)
                        statusBanner = if (ok) "Created ${dest.name}" else "Creation failed"
                        refreshTick++
                    }
                    showCreateDialog = null
                }) { Text("Create", color = PicxyColors.PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = null }) { Text("Cancel", color = PicxyColors.TextSecondary) }
            }
        )
    }

    // Delete Confirmation Dialog
    if (deleteTargets.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { deleteTargets = emptyList() },
            containerColor = PicxyColors.SurfaceDark,
            titleContentColor = PicxyColors.PureWhite,
            title = { Text("Delete ${deleteTargets.size} item(s)?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("This permanently deletes the selected files or folders from storage.", color = PicxyColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    val list = deleteTargets
                    deleteTargets = emptyList()
                    selectedPaths = emptySet()
                    scope.launch {
                        withContext(Dispatchers.IO) { list.forEach { it.deleteRecursively() } }
                        statusBanner = "Deleted ${list.size} item(s)"
                        refreshTick++
                    }
                }) { Text("Delete", color = PicxyColors.PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargets = emptyList() }) { Text("Cancel", color = PicxyColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun OverviewContent(
    stats: com.picxy.files.util.StorageStats,
    rootStorage: File,
    favorites: Set<String>,
    onSelectCategory: (FileCategory) -> Unit,
    onOpenFolder: (File) -> Unit,
    onOpenFavorite: (File) -> Unit
) {
    val quickDirs = remember(rootStorage) {
        listOf(
            "Internal Storage" to rootStorage,
            "Downloads" to File(rootStorage, "Download"),
            "DCIM / Camera" to File(rootStorage, "DCIM"),
            "Documents" to File(rootStorage, "Documents"),
            "Music" to File(rootStorage, "Music")
        ).filter { it.second.exists() }
    }
    val favFiles = remember(favorites) { favorites.map { File(it) }.filter { it.exists() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Storage Gauge Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(PicxyColors.SurfaceDark)
                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(24.dp))
                    .clickable { onOpenFolder(rootStorage) }
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TablerIcon(R.drawable.ic_tabler_device_sd_card, tint = PicxyColors.PureWhite, size = 19.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("INTERNAL STORAGE", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                    }
                    Text(
                        text = "${(stats.usedFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = PicxyColors.PureWhite
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "${FileOperations.formatSize(stats.usedBytes)} used",
                    style = MaterialTheme.typography.displaySmall,
                    color = PicxyColors.PureWhite
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${FileOperations.formatSize(stats.freeBytes)} free of ${FileOperations.formatSize(stats.totalBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PicxyColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(PicxyColors.Hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(stats.usedFraction.coerceIn(0.02f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(PicxyColors.PureWhite)
                    )
                }
            }
        }

        // Smart Categories 2x3 Grid
        item {
            Text("CATEGORIES", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FileCategory.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { cat ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PicxyColors.SurfaceDark)
                                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(18.dp))
                                    .clickable { onSelectCategory(cat) }
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TablerIcon(iconForCategory(cat), tint = PicxyColors.PureWhite, size = 19.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(cat.label, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                            }
                        }
                    }
                }
            }
        }

        // Quick Locations
        item {
            Text("LOCATIONS", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(PicxyColors.SurfaceDark)
                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(22.dp))
            ) {
                quickDirs.forEachIndexed { idx, (label, dir) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFolder(dir) }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TablerIcon(R.drawable.ic_tabler_folder, tint = PicxyColors.PureWhite, size = 18.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(label, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                        }
                        TablerIcon(R.drawable.ic_tabler_chevron_right, tint = PicxyColors.TextMuted, size = 17.dp)
                    }
                    if (idx < quickDirs.lastIndex) {
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(PicxyColors.Hairline))
                    }
                }
            }
        }

        // Starred Favorites
        if (favFiles.isNotEmpty()) {
            item {
                Text("FAVORITES", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    favFiles.forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(PicxyColors.SurfaceDark)
                                .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(16.dp))
                                .clickable { onOpenFavorite(file) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                TablerIcon(iconForFile(file), tint = PicxyColors.PureWhite, size = 18.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(file.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TablerIcon(R.drawable.ic_tabler_star, tint = PicxyColors.PureWhite, size = 15.dp)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowseContent(
    rootStorage: File,
    currentDir: File,
    activeCategory: FileCategory?,
    files: List<File>,
    isScanning: Boolean,
    searchQuery: String,
    selectedPaths: Set<String>,
    favorites: Set<String>,
    onSearchChange: (String) -> Unit,
    onNavigateDir: (File) -> Unit,
    onCycleSort: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onFileClick: (File) -> Unit,
    onFileLongClick: (File) -> Unit,
    onFileMore: (File) -> Unit
) {
    // Build breadcrumb chain from rootStorage to currentDir
    val breadcrumbs = remember(currentDir, rootStorage) {
        val list = mutableListOf<File>()
        var cur: File? = currentDir
        while (cur != null && cur.absolutePath.startsWith(rootStorage.absolutePath)) {
            list.add(cur)
            if (cur.absolutePath == rootStorage.absolutePath) break
            cur = cur.parentFile
        }
        list.reversed().ifEmpty { listOf(rootStorage) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val glassBackdrop = rememberLayerBackdrop {
            drawRect(PicxyColors.PureBlack)
            drawContent()
        }
    Column(modifier = Modifier.fillMaxSize().layerBackdrop(glassBackdrop)) {
        // Search + Action Toolbar slot (rendered as Liquid Glass overlay below)
        Spacer(modifier = Modifier.fillMaxWidth().height(38.dp))

        // Breadcrumbs Strip
        if (activeCategory == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                breadcrumbs.forEachIndexed { idx, dir ->
                    val label = if (dir.absolutePath == rootStorage.absolutePath) "Internal" else dir.name
                    val isLast = idx == breadcrumbs.lastIndex
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLast) PicxyColors.PureWhite else PicxyColors.TextMuted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onNavigateDir(dir) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    if (!isLast) {
                        TablerIcon(R.drawable.ic_tabler_chevron_right, tint = PicxyColors.TextMuted, size = 12.dp)
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (isScanning) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Scanning storage...", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
            }
        } else if (files.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TablerIcon(R.drawable.ic_tabler_folder, tint = PicxyColors.TextMuted, size = 32.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Empty directory", style = MaterialTheme.typography.titleMedium, color = PicxyColors.TextSecondary)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(files, key = { it.absolutePath }) { file ->
                    val isSelected = selectedPaths.contains(file.absolutePath)
                    val isFav = favorites.contains(file.absolutePath)
                    val metaText = if (file.isDirectory) {
                        val count = file.list()?.size ?: 0
                        "$count items · ${FileOperations.formatDate(file.lastModified())}"
                    } else {
                        "${FileOperations.formatSize(file.length())} · ${FileOperations.formatDate(file.lastModified())}"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) PicxyColors.SurfaceElevated else PicxyColors.SurfaceDark)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PicxyColors.PureWhite else PicxyColors.Hairline,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .combinedClickable(
                                onClick = { onFileClick(file) },
                                onLongClick = { onFileLongClick(file) }
                            )
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (isSelected) PicxyColors.PureWhite else PicxyColors.SurfaceElevated)
                                .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            TablerIcon(
                                resId = if (isSelected) R.drawable.ic_tabler_check else iconForFile(file),
                                tint = if (isSelected) PicxyColors.PureBlack else PicxyColors.PureWhite,
                                size = 18.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PicxyColors.PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isFav) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TablerIcon(R.drawable.ic_tabler_star, tint = PicxyColors.OffWhite, size = 12.dp)
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PicxyColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onFileMore(file) },
                            contentAlignment = Alignment.Center
                        ) {
                            TablerIcon(R.drawable.ic_tabler_adjustments_horizontal, tint = PicxyColors.TextMuted, size = 16.dp)
                        }
                    }
                }
            }
        }
    }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .drawBackdrop(
                    backdrop = glassBackdrop,
                    shape = { RoundedCornerShape(20.dp) },
                    effects = {
                        vibrancy()
                        blur(6f.dp.toPx())
                        lens(12f.dp.toPx(), 24f.dp.toPx())
                    },
                    onDrawSurface = { drawRect(PicxyColors.PureBlack.copy(alpha = 0.5f)) }
                )
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PicxyColors.SurfaceDark)
                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TablerIcon(R.drawable.ic_tabler_search, tint = PicxyColors.TextMuted, size = 16.dp)
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = InterFontFamily, fontSize = 13.sp, color = PicxyColors.PureWhite),
                    cursorBrush = SolidColor(PicxyColors.PureWhite),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) Text("Search in folder...", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextMuted)
                        inner()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (searchQuery.isNotEmpty()) {
                    TablerIcon(R.drawable.ic_tabler_x, tint = PicxyColors.TextSecondary, size = 14.dp, modifier = Modifier.clickable { onSearchChange("") })
                }
            }

            FilesIconButton(onClick = onCycleSort, size = 38.dp) { tint ->
                TablerIcon(R.drawable.ic_tabler_arrows_sort, tint = tint, size = 16.dp)
            }
            if (activeCategory == null) {
                FilesIconButton(onClick = onNewFolder, size = 38.dp) { tint ->
                    TablerIcon(R.drawable.ic_tabler_folder_plus, tint = tint, size = 16.dp)
                }
                FilesIconButton(onClick = onNewFile, size = 38.dp) { tint ->
                    TablerIcon(R.drawable.ic_tabler_file_plus, tint = tint, size = 16.dp)
                }
            }
        }

    }
}

@Composable
private fun ActionSheetTile(iconRes: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PicxyColors.SurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TablerIcon(iconRes, tint = PicxyColors.PureWhite, size = 18.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
    }
}
