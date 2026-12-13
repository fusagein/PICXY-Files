package com.picxy.files.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picxy.files.R
import com.picxy.files.ui.components.FilesIconButton
import com.picxy.files.ui.components.TablerIcon
import com.picxy.files.ui.theme.PicxyColors
import com.picxy.files.util.FileOperations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BuiltInImageViewer(
    file: File,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var bitmap by remember(file.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
    var resolution by remember { mutableStateOf("") }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(file.absolutePath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                resolution = "${bounds.outWidth} × ${bounds.outHeight}"
                var sample = 1
                while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                bitmap = BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                FilesIconButton(onClick = onBack, size = 38.dp) { tint ->
                    TablerIcon(R.drawable.ic_tabler_chevron_left, tint = tint, size = 19.dp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$resolution · ${FileOperations.formatSize(file.length())}", style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextSecondary)
                }
            }
            FilesIconButton(onClick = onShare, size = 38.dp) { tint ->
                TablerIcon(R.drawable.ic_tabler_share, tint = tint, size = 17.dp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val img = bitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            } else {
                Text("Loading image...", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
            }
        }
    }
}

@Composable
fun BuiltInTextEditorViewer(
    file: File,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var content by remember(file.absolutePath) { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(file.absolutePath) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                if (file.length() > 1_500_000L) {
                    file.inputStream().bufferedReader().use { r ->
                        val buf = CharArray(120_000)
                        val n = r.read(buf)
                        if (n > 0) String(buf, 0, n) + "\n\n--- Truncated (>1.5 MB) ---" else ""
                    }
                } else {
                    file.readText(Charsets.UTF_8)
                }
            }.getOrDefault("Unable to read file.")
        }
        loaded = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PicxyColors.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                FilesIconButton(onClick = onBack, size = 38.dp) { tint ->
                    TablerIcon(R.drawable.ic_tabler_chevron_left, tint = tint, size = 19.dp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = saveMessage ?: "${FileOperations.formatSize(file.length())} · UTF-8",
                        style = MaterialTheme.typography.labelSmall,
                        color = PicxyColors.TextSecondary
                    )
                }
            }

            if (dirty && file.canWrite() && file.length() <= 1_500_000L) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PicxyColors.PureWhite)
                        .clickable {
                            val ok = runCatching { file.writeText(content, Charsets.UTF_8) }.isSuccess
                            if (ok) {
                                dirty = false
                                saveMessage = "Saved"
                            } else {
                                saveMessage = "Save failed"
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Save", style = MaterialTheme.typography.labelSmall, color = PicxyColors.PureBlack)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            if (!loaded) {
                Text("Reading...", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
            } else {
                BasicTextField(
                    value = content,
                    onValueChange = {
                        content = it
                        dirty = true
                        saveMessage = "Modified"
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = PicxyColors.OffWhite
                    ),
                    cursorBrush = SolidColor(PicxyColors.PureWhite),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
