package app.subboost.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette

/**
 * TV remote-friendly precision stepper row with unmistakable D-pad focused [-] and [+] buttons.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RemoteStepperControl(
    title: String,
    subtitle: String,
    valueText: String,
    accentColor: Color = SubBoostPalette.CyanAccent,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalTvMetrics.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SubBoostPalette.Surface)
            .border(1.dp, SubBoostPalette.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = metrics.cardPadding, vertical = if (metrics.isCompact) 10.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = SubBoostPalette.TextPrimary,
                fontSize = metrics.labelSize,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = SubBoostPalette.TextSecondary,
                fontSize = 11.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StepperButton(
                symbol = "−",
                enabled = canDecrement,
                onClick = onDecrement
            )

            Box(
                modifier = Modifier.widthIn(min = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = valueText,
                    color = accentColor,
                    fontSize = if (metrics.isCompact) 20.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            StepperButton(
                symbol = "+",
                enabled = canIncrement,
                onClick = onIncrement
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StepperButton(
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val metrics = LocalTvMetrics.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .height(if (metrics.isCompact) 40.dp else 44.dp)
            .widthIn(min = if (metrics.isCompact) 48.dp else 54.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = SubBoostPalette.SurfaceElevated,
            contentColor = SubBoostPalette.TextPrimary,
            focusedContainerColor = SubBoostPalette.CyanAccent,
            focusedContentColor = Color(0xFF04131A),
            pressedContainerColor = SubBoostPalette.SkyAccent,
            pressedContentColor = Color(0xFF04131A),
            disabledContainerColor = SubBoostPalette.Background,
            disabledContentColor = SubBoostPalette.TextMuted
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, SubBoostPalette.BorderSubtle)),
            focusedBorder = Border(BorderStroke(2.dp, Color.White))
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
