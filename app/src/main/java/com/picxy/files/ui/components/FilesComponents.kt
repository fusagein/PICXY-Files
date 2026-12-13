package com.picxy.files.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.picxy.files.R
import com.picxy.files.ui.theme.PicxyColors
import com.picxy.files.util.FileCategory
import com.picxy.files.util.FileOperations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val LocalFilesHaptics = compositionLocalOf { true }

@Composable
fun ProvideFilesHaptics(enabled: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFilesHaptics provides enabled, content = content)
}

@Composable
fun TablerIcon(
    @DrawableRes resId: Int,
    tint: Color = PicxyColors.PureWhite,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size)
    )
}

@DrawableRes
fun iconForFile(file: File): Int {
    if (file.isDirectory) return R.drawable.ic_tabler_folder
    return when (FileOperations.classifyExtension(file.extension)) {
        FileCategory.IMAGES -> R.drawable.ic_tabler_photo
        FileCategory.VIDEOS -> R.drawable.ic_tabler_video
        FileCategory.AUDIO -> R.drawable.ic_tabler_music
        FileCategory.DOCUMENTS -> R.drawable.ic_tabler_file_text
        FileCategory.ARCHIVES -> R.drawable.ic_tabler_file_zip
        FileCategory.APKS -> R.drawable.ic_tabler_package
        null -> if (FileOperations.isTextViewable(file)) R.drawable.ic_tabler_file_text else R.drawable.ic_tabler_file
    }
}

@DrawableRes
fun iconForCategory(category: FileCategory): Int {
    return when (category) {
        FileCategory.IMAGES -> R.drawable.ic_tabler_photo
        FileCategory.VIDEOS -> R.drawable.ic_tabler_video
        FileCategory.AUDIO -> R.drawable.ic_tabler_music
        FileCategory.DOCUMENTS -> R.drawable.ic_tabler_file_text
        FileCategory.ARCHIVES -> R.drawable.ic_tabler_file_zip
        FileCategory.APKS -> R.drawable.ic_tabler_package
    }
}

@Composable
fun FilesIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    filled: Boolean = false,
    enabled: Boolean = true,
    content: @Composable (Color) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalFilesHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.91f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "f_icon_s"
    )
    val bg = when {
        !enabled -> PicxyColors.SurfaceDark
        filled -> PicxyColors.PureWhite
        else -> PicxyColors.SurfaceElevated
    }
    val tint = when {
        !enabled -> PicxyColors.TextMuted
        filled -> PicxyColors.PureBlack
        else -> PicxyColors.PureWhite
    }

    Box(
        modifier = modifier
            .scale(scale)
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (filled && enabled) PicxyColors.PureWhite else PicxyColors.Hairline, CircleShape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) {
                if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        content(tint)
    }
}

@Composable
fun FilesToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalFilesHaptics.current
    val track by animateColorAsState(if (checked) PicxyColors.PureWhite else PicxyColors.SurfaceElevated, tween(200), label = "ft")
    val thumb by animateColorAsState(if (checked) PicxyColors.PureBlack else PicxyColors.TextSecondary, tween(200), label = "fth")
    val off by animateDpAsState(if (checked) 22.dp else 3.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "fo")

    Box(
        modifier = Modifier
            .size(48.dp, 28.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (checked) PicxyColors.PureWhite else PicxyColors.SubtleBorder, CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = off)
                .size(22.dp)
                .clip(CircleShape)
                .background(thumb)
        )
    }
}

@Composable
fun FileInspectorSheetContent(file: File, onClose: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var sha256 by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var computingHash by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(computingHash) {
        if (computingHash && file.isFile) {
            sha256 = withContext(Dispatchers.IO) {
                runCatching { FileOperations.computeSha256(file) }.getOrDefault("Error computing hash")
            }
            computingHash = false
        }
    }

    val permText = buildString {
        append(if (file.canRead()) "r" else "-")
        append(if (file.canWrite()) "w" else "-")
        append(if (file.canExecute()) "x" else "-")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PicxyColors.SurfaceElevated)
                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                TablerIcon(iconForFile(file), tint = PicxyColors.PureWhite, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (file.isDirectory) "Folder" else FileOperations.guessMimeType(file), style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(PicxyColors.SurfaceElevated)
                .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PropRow("Path", file.absolutePath)
            PropRow(
                label = if (file.isDirectory) "Contents" else "Size",
                value = if (file.isDirectory) "${file.listFiles()?.size ?: 0} items" else "${FileOperations.formatSize(file.length())} (${file.length()} B)"
            )
            PropRow("Modified", FileOperations.formatDate(file.lastModified()))
            PropRow("Permissions", permText)
        }

        if (file.isFile) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PicxyColors.SurfaceElevated)
                    .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TablerIcon(R.drawable.ic_tabler_hash, tint = PicxyColors.PureWhite, size = 15.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SHA-256 CHECKSUM", style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextSecondary)
                    }
                    if (sha256 == null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PicxyColors.PureWhite)
                                .clickable(enabled = !computingHash) { computingHash = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (computingHash) "Computing..." else "Calculate", style = MaterialTheme.typography.labelSmall, color = PicxyColors.PureBlack)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PicxyColors.SurfaceDark)
                                .border(1.dp, PicxyColors.SubtleBorder, CircleShape)
                                .clickable {
                                    clipboard.setText(AnnotatedString(sha256!!))
                                    copiedBanner = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (copiedBanner) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall, color = PicxyColors.PureWhite)
                        }
                    }
                }
                if (sha256 != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(sha256!!, style = MaterialTheme.typography.bodyMedium, color = PicxyColors.OffWhite)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(PicxyColors.PureWhite)
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Text("Done", style = MaterialTheme.typography.labelLarge, color = PicxyColors.PureBlack)
        }
    }
}

@Composable
private fun PropRow(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = PicxyColors.PureWhite)
    }
}
