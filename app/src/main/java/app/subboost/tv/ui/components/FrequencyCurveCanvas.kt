package app.subboost.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import app.subboost.tv.R
import app.subboost.tv.audio.SubwooferCurveCalculator
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FrequencyCurveCanvas(
    settings: SubwooferSettings,
    modifier: Modifier = Modifier
) {
    val metrics = LocalTvMetrics.current
    val activeColor = if (settings.enabled) SubBoostPalette.CyanAccent else SubBoostPalette.TextMuted
    val gainAt35 = SubwooferCurveCalculator.gainAtFrequency(35f, settings)
    val gainAtCrossover = SubwooferCurveCalculator.gainAtFrequency(settings.crossoverHz.toFloat(), settings)
    val gainAt250 = SubwooferCurveCalculator.gainAtFrequency(250f, settings)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SubBoostPalette.Surface)
            .border(1.dp, SubBoostPalette.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(metrics.cardPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.curve_title),
                color = SubBoostPalette.TextPrimary,
                fontSize = metrics.labelSize,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (settings.enabled) {
                    String.format(Locale.US, "+%.1f dB • %d Hz", settings.gainDb, settings.crossoverHz)
                } else {
                    stringResource(R.string.status_bypass)
                },
                color = activeColor,
                fontSize = metrics.bodySize,
                fontWeight = FontWeight.Bold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .height(if (metrics.isCompact) 145.dp else 185.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF06090F))
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minHz = 20f
                val maxHz = 500f
                val minDb = -12f
                val maxDb = 16f

                fun xForFreq(hz: Float): Float {
                    val ratio = (ln(hz / minHz) / ln(maxHz / minHz)).coerceIn(0f, 1f)
                    return ratio * size.width
                }

                fun yForDb(db: Float): Float {
                    val ratio = ((db - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
                    return size.height * (1f - ratio)
                }

                // Horizontal dB grid lines
                val dbTicks = listOf(-10f, -5f, 0f, 5f, 10f, 15f)
                for (db in dbTicks) {
                    val y = yForDb(db)
                    val isZero = db == 0f
                    drawLine(
                        color = if (isZero) Color(0xFF334155) else Color(0xFF162032),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (isZero) 2f else 1f
                    )
                }

                // Logarithmic frequency grid lines
                val freqTicks = listOf(20f, 30f, 50f, 80f, 100f, 150f, 250f, 500f)
                for (hz in freqTicks) {
                    val x = xForFreq(hz)
                    drawLine(
                        color = Color(0xFF162032),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                }

                // Crossover vertical dashed guide
                val fcX = xForFreq(settings.crossoverHz.toFloat())
                drawLine(
                    color = SubBoostPalette.SkyAccent.copy(alpha = 0.55f),
                    start = Offset(fcX, 0f),
                    end = Offset(fcX, size.height),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                // Sample continuous transfer curve across 120 logarithmic frequency steps
                val steps = 120
                val strokePath = Path()
                val fillPath = Path()
                val zeroY = yForDb(0f)

                for (i in 0..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val freq = minHz * (maxHz / minHz).pow(t)
                    val gain = SubwooferCurveCalculator.gainAtFrequency(freq, settings)
                    val x = xForFreq(freq)
                    val y = yForDb(gain)

                    if (i == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (i == steps) {
                        fillPath.lineTo(x, zeroY)
                        fillPath.close()
                    }
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeColor.copy(alpha = 0.35f),
                            activeColor.copy(alpha = 0.02f)
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                )

                drawPath(
                    path = strokePath,
                    color = activeColor,
                    style = Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Highlight dot at crossover point
                val fcY = yForDb(gainAtCrossover)
                drawCircle(
                    color = SubBoostPalette.TextPrimary,
                    radius = 5.dp.toPx(),
                    center = Offset(fcX, fcY)
                )
                drawCircle(
                    color = activeColor,
                    radius = 3.dp.toPx(),
                    center = Offset(fcX, fcY)
                )
            }
        }

        // Frequency axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20 Hz", "40 Hz", "80 Hz", "150 Hz", "300 Hz", "500 Hz").forEach { label ->
                Text(
                    text = label,
                    color = SubBoostPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        // Live transparent acoustic telemetry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(
                    Locale.US,
                    "35 Hz: %+.1f dB  |  %d Hz: %+.1f dB  |  250 Hz: %+.1f dB",
                    gainAt35,
                    settings.crossoverHz,
                    gainAtCrossover,
                    gainAt250
                ),
                color = SubBoostPalette.SkyAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = stringResource(R.string.curve_transparent_note),
            color = SubBoostPalette.TextSecondary,
            fontSize = 11.sp
        )
    }
}
