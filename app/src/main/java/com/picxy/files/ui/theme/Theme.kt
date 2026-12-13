package com.picxy.files.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PicxyColors {
    val PureBlack = Color(0xFF000000)
    val SurfaceDark = Color(0xFF0B0B0B)
    val SurfaceElevated = Color(0xFF141414)
    val Hairline = Color(0xFF222222)
    val SubtleBorder = Color(0xFF2E2E2E)
    val PureWhite = Color(0xFFFFFFFF)
    val OffWhite = Color(0xFFE5E5E5)
    val TextSecondary = Color(0xFF8C8C8C)
    val TextMuted = Color(0xFF555555)
}

private val Scheme = darkColorScheme(
    primary = PicxyColors.PureWhite,
    onPrimary = PicxyColors.PureBlack,
    background = PicxyColors.PureBlack,
    onBackground = PicxyColors.PureWhite,
    surface = PicxyColors.SurfaceDark,
    onSurface = PicxyColors.PureWhite,
    surfaceVariant = PicxyColors.SurfaceElevated,
    onSurfaceVariant = PicxyColors.TextSecondary,
    outline = PicxyColors.Hairline
)

@Composable
fun PicxyFilesTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = FilesTypography, content = content)
}
