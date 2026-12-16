package app.subboost.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object SubBoostPalette {
    val Background = Color(0xFF070B11)
    val Surface = Color(0xFF101722)
    val SurfaceElevated = Color(0xFF162030)
    val SurfaceFocused = Color(0xFF1E2D44)
    val BorderSubtle = Color(0xFF23324A)

    val CyanAccent = Color(0xFF00E5FF)
    val SkyAccent = Color(0xFF38BDF8)
    val ActiveEmerald = Color(0xFF22C55E)
    val WarningAmber = Color(0xFFF59E0B)
    val DangerRed = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

@Immutable
data class TvAdaptiveMetrics(
    val isCompact: Boolean,
    val horizontalSafePadding: Dp,
    val verticalSafePadding: Dp,
    val sectionGap: Dp,
    val cardPadding: Dp,
    val titleSize: TextUnit,
    val heroNumberSize: TextUnit,
    val labelSize: TextUnit,
    val bodySize: TextUnit
) {
    companion object {
        fun fromViewport(maxWidth: Dp, maxHeight: Dp): TvAdaptiveMetrics {
            val compact = maxWidth < 900.dp || maxHeight < 540.dp
            return if (compact) {
                TvAdaptiveMetrics(
                    isCompact = true,
                    horizontalSafePadding = 28.dp,
                    verticalSafePadding = 18.dp,
                    sectionGap = 12.dp,
                    cardPadding = 12.dp,
                    titleSize = 20.sp,
                    heroNumberSize = 26.sp,
                    labelSize = 13.sp,
                    bodySize = 12.sp
                )
            } else {
                TvAdaptiveMetrics(
                    isCompact = false,
                    horizontalSafePadding = 44.dp,
                    verticalSafePadding = 26.dp,
                    sectionGap = 18.dp,
                    cardPadding = 16.dp,
                    titleSize = 24.sp,
                    heroNumberSize = 32.sp,
                    labelSize = 15.sp,
                    bodySize = 13.sp
                )
            }
        }
    }
}

val LocalTvMetrics = staticCompositionLocalOf {
    TvAdaptiveMetrics.fromViewport(960.dp, 540.dp)
}

@OptIn(ExperimentalTvMaterial3Api::class)
private val DarkTvColorScheme = darkColorScheme(
    primary = SubBoostPalette.CyanAccent,
    onPrimary = Color(0xFF04131A),
    primaryContainer = Color(0xFF0A3647),
    onPrimaryContainer = SubBoostPalette.CyanAccent,
    secondary = SubBoostPalette.SkyAccent,
    onSecondary = Color(0xFF061522),
    background = SubBoostPalette.Background,
    onBackground = SubBoostPalette.TextPrimary,
    surface = SubBoostPalette.Surface,
    onSurface = SubBoostPalette.TextPrimary,
    surfaceVariant = SubBoostPalette.SurfaceElevated,
    onSurfaceVariant = SubBoostPalette.TextSecondary,
    border = SubBoostPalette.BorderSubtle
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SubBoostTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkTvColorScheme,
        content = content
    )
}
