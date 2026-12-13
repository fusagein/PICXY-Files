package com.picxy.files.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.picxy.files.R
import com.picxy.files.data.FileSortOption
import com.picxy.files.data.FilesSettings
import com.picxy.files.ui.components.FilesIconButton
import com.picxy.files.ui.components.FilesToggle
import com.picxy.files.ui.components.TablerIcon
import com.picxy.files.ui.theme.PicxyColors

@Composable
fun FilesSettingsScreen(
    settings: FilesSettings,
    hasStoragePermission: Boolean,
    onRequestStoragePermission: () -> Unit,
    onUpdateSettings: (FilesSettings) -> Unit,
    onBack: () -> Unit
) {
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
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilesIconButton(onClick = onBack, size = 38.dp) { tint ->
                    TablerIcon(R.drawable.ic_tabler_chevron_left, tint = tint, size = 19.dp)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text("SETTINGS", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                    Text("PICXY Files Control", style = MaterialTheme.typography.titleLarge, color = PicxyColors.PureWhite)
                }
            }
            Text("v1.0.0", style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextMuted)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                SectionHead(R.drawable.ic_tabler_folder, "BROWSING & SORTING")
                Spacer(modifier = Modifier.height(10.dp))
                CardBox {
                    SwitchRow(
                        iconRes = if (settings.showHidden) R.drawable.ic_tabler_eye else R.drawable.ic_tabler_eye_off,
                        title = "Show Hidden Files",
                        subtitle = "Reveal .dotfiles and system hidden directories",
                        checked = settings.showHidden,
                        onCheckedChange = { onUpdateSettings(settings.copy(showHidden = it)) }
                    )
                    LineDiv()
                    SwitchRow(
                        iconRes = R.drawable.ic_tabler_folder,
                        title = "Folders Always First",
                        subtitle = "Keep directories grouped above individual files",
                        checked = settings.foldersFirst,
                        onCheckedChange = { onUpdateSettings(settings.copy(foldersFirst = it)) }
                    )
                    LineDiv()
                    ChipsRow(
                        iconRes = R.drawable.ic_tabler_arrows_sort,
                        title = "Sort By",
                        options = FileSortOption.entries.map { it.label },
                        selectedIndex = settings.sortOption.ordinal,
                        onSelect = { onUpdateSettings(settings.copy(sortOption = FileSortOption.entries[it])) }
                    )
                    LineDiv()
                    ChipsRow(
                        iconRes = R.drawable.ic_tabler_adjustments_horizontal,
                        title = "Sort Direction",
                        options = listOf("Ascending", "Descending"),
                        selectedIndex = if (settings.ascending) 0 else 1,
                        onSelect = { onUpdateSettings(settings.copy(ascending = it == 0)) }
                    )
                }
            }

            item {
                SectionHead(R.drawable.ic_tabler_shield_check, "SAFETY & PERMISSIONS")
                Spacer(modifier = Modifier.height(10.dp))
                CardBox {
                    SwitchRow(
                        iconRes = R.drawable.ic_tabler_trash,
                        title = "Confirm Before Delete",
                        subtitle = "Ask confirmation before permanently deleting",
                        checked = settings.confirmDelete,
                        onCheckedChange = { onUpdateSettings(settings.copy(confirmDelete = it)) }
                    )
                    LineDiv()
                    SwitchRow(
                        iconRes = R.drawable.ic_tabler_device_mobile_vibration,
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile clicks on toolbar & selection",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticsEnabled = it)) }
                    )
                    LineDiv()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !hasStoragePermission) { onRequestStoragePermission() }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            TablerIcon(R.drawable.ic_tabler_device_sd_card, tint = PicxyColors.PureWhite, size = 18.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("All Files Access", style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                                Text("MANAGE_EXTERNAL_STORAGE system grant", style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (hasStoragePermission) PicxyColors.SurfaceElevated else PicxyColors.PureWhite)
                                .border(1.dp, if (hasStoragePermission) PicxyColors.Hairline else PicxyColors.PureWhite, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (hasStoragePermission) "Allowed" else "Allow",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasStoragePermission) PicxyColors.TextSecondary else PicxyColors.PureBlack
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHead(@DrawableRes iconRes: Int, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TablerIcon(iconRes, tint = PicxyColors.TextSecondary, size = 15.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PicxyColors.SurfaceDark)
            .border(1.dp, PicxyColors.Hairline, RoundedCornerShape(22.dp))
    ) { content() }
}

@Composable
private fun LineDiv() {
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(PicxyColors.Hairline))
}

@Composable
private fun SwitchRow(@DrawableRes iconRes: Int, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            TablerIcon(iconRes, tint = PicxyColors.TextSecondary, size = 18.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PicxyColors.TextSecondary)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        FilesToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChipsRow(@DrawableRes iconRes: Int, title: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TablerIcon(iconRes, tint = PicxyColors.TextSecondary, size = 18.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (selected) PicxyColors.PureWhite else PicxyColors.SurfaceElevated)
                        .border(1.dp, if (selected) PicxyColors.PureWhite else PicxyColors.Hairline, CircleShape)
                        .clickable { onSelect(idx) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) PicxyColors.PureBlack else PicxyColors.TextSecondary)
                }
            }
        }
    }
}
