package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import kotlin.math.roundToInt

private val eqPresetKeys = listOf(
    "Flat", "Bass Boost", "Vocal Booster", "Rock", "Pop", "Jazz", "Classical", "Dance", "Acoustic", "Custom"
)

private const val EQ_BANDS = 10

private val eqPresetGains: Map<String, FloatArray> = mapOf(
    "Flat" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Bass Boost" to floatArrayOf(8f, 7f, 6f, 4f, 1f, 0f, 0f, 0f, 0f, 0f),
    "Vocal Booster" to floatArrayOf(-2f, -1f, 0f, 1f, 3f, 6f, 5f, 3f, 1f, 0f),
    "Rock" to floatArrayOf(6f, 5f, 3f, 1f, -1f, 2f, 4f, 5f, 6f, 5f),
    "Pop" to floatArrayOf(2f, 3f, 4f, 5f, 4f, 2f, 0f, -1f, -1f, -2f),
    "Jazz" to floatArrayOf(4f, 3f, 2f, 1f, -1f, -1f, 0f, 2f, 4f, 5f),
    "Classical" to floatArrayOf(5f, 4f, 3f, 2f, -1f, -2f, 0f, 2f, 4f, 5f),
    "Dance" to floatArrayOf(7f, 6f, 4f, 2f, 1f, 3f, 4f, 3f, 2f, 1f),
    "Acoustic" to floatArrayOf(4f, 3f, 3f, 3f, 2f, 2f, 3f, 4f, 4f, 3f),
    "Custom" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
)

@Composable
private fun presetLabel(preset: String): String = stringResource(
    when (preset) {
        "Flat" -> R.string.eq_preset_flat
        "Bass Boost" -> R.string.eq_preset_bass
        "Vocal Booster" -> R.string.eq_preset_vocal
        "Rock" -> R.string.eq_preset_rock
        "Pop" -> R.string.eq_preset_pop
        "Jazz" -> R.string.eq_preset_jazz
        "Classical" -> R.string.eq_preset_classical
        "Dance" -> R.string.eq_preset_dance
        "Acoustic" -> R.string.eq_preset_acoustic
        else -> R.string.eq_preset_custom
    }
)

/**
 * Real 10-band DSP equalizer applied to the active playback audio pipeline through
 * PlaybackService (ISO bands 31 Hz .. 16 kHz). Only controls that actually change audio are shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    activePreset: String,
    initialEnabled: Boolean,
    initialGainsDb: FloatArray,
    onPresetSelected: (String) -> Unit,
    onEqChanged: (Boolean, FloatArray, Float) -> Unit,
    onDismiss: () -> Unit,
    initialPreampDb: Float = 0f,
    initialBassBoost: Int = 0,
    initialVirtualizer: Int = 0,
    onPreampChanged: (Float) -> Unit = {},
    onBassBoostChanged: (Int) -> Unit = {},
    onVirtualizerChanged: (Int) -> Unit = {}
) {
    var isEqEnabled by remember { mutableStateOf(initialEnabled) }
    var gains by remember {
        mutableStateOf(
            if (initialGainsDb.size == EQ_BANDS) initialGainsDb.copyOf()
            else FloatArray(EQ_BANDS)
        )
    }
    var preampDb by remember { mutableStateOf(initialPreampDb.coerceIn(-12f, 12f)) }
    var bassBoost by remember { mutableIntStateOf(initialBassBoost.coerceIn(0, 1000)) }
    var virtualizer by remember { mutableIntStateOf(initialVirtualizer.coerceIn(0, 1000)) }

    fun updateGains(newGains: FloatArray) {
        gains = newGains
        onEqChanged(isEqEnabled, newGains, preampDb)
    }

    fun applyPreset(preset: String) {
        onPresetSelected(preset)
        val target = eqPresetGains[preset] ?: FloatArray(EQ_BANDS)
        gains = target.copyOf()
        onEqChanged(isEqEnabled, gains, preampDb)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isEqEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = stringResource(R.string.eq_title),
                        tint = if (isEqEnabled) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(if (isEqEnabled) R.string.eq_active else R.string.eq_bypassed),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isEqEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Switch(
                    checked = isEqEnabled,
                    onCheckedChange = { checked ->
                        isEqEnabled = checked
                        onEqChanged(checked, gains, preampDb)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("eq_toggle_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
            val baselineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

            Card(
                colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .testTag("eq_graphical_curve_canvas")
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                        val width = size.width
                        val height = size.height
                        val midY = height / 2f

                        drawLine(
                            color = baselineColor,
                            start = Offset(0f, midY),
                            end = Offset(width, midY),
                            strokeWidth = 2f
                        )

                        if (isEqEnabled) {
                            val stepX = width / (gains.size - 1)
                            val path = Path()
                            val points = mutableListOf<Offset>()

                            gains.forEachIndexed { i, dbVal ->
                                val x = i * stepX
                                val normalized = (dbVal.coerceIn(-12f, 12f) + 12f) / 24f
                                val y = height - (normalized * height)
                                points.add(Offset(x, y))
                            }

                            path.moveTo(points[0].x, points[0].y)
                            for (i in 0 until points.size - 1) {
                                val p1 = points[i]
                                val p2 = points[i + 1]
                                val controlX = p1.x + (p2.x - p1.x) / 2f
                                path.cubicTo(controlX, p1.y, controlX, p2.y, p2.x, p2.y)
                            }

                            val fillPath = Path().apply {
                                addPath(path)
                                lineTo(width, height)
                                lineTo(0f, height)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(primaryColor.copy(alpha = 0.35f), Color.Transparent)
                                )
                            )
                            drawPath(path = path, color = primaryColor, style = Stroke(width = 4f))
                            points.forEach { pt ->
                                drawCircle(color = secondaryColor, radius = 6f, center = pt)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("31Hz", "125Hz", "500Hz", "4kHz", "16kHz").forEach { freq ->
                            Text(
                                freq,
                                fontSize = 10.sp,
                                color = axisLabelColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(R.string.eq_presets_label),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { applyPreset("Flat") },
                    modifier = Modifier.size(32.dp).testTag("eq_reset_flat_button")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.eq_reset),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                eqPresetKeys.forEach { preset ->
                    val isSelected = activePreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = { applyPreset(preset) },
                        label = {
                            Text(
                                presetLabel(preset),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("eq_preset_$preset")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.eq_preamp_label),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${if (preampDb > 0) "+" else ""}${preampDb.roundToInt()} dB",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = preampDb,
                        onValueChange = { newPreamp ->
                            val rounded = newPreamp.roundToInt().toFloat().coerceIn(-12f, 12f)
                            preampDb = rounded
                            onPreampChanged(rounded)
                            onEqChanged(isEqEnabled, gains, rounded)
                        },
                        valueRange = -12f..12f,
                        enabled = isEqEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_preamp_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.eq_bass_boost_label),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.eq_value_percent, bassBoost / 10),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = bassBoost.toFloat(),
                        onValueChange = { value ->
                            val next = value.roundToInt().coerceIn(0, 1000)
                            bassBoost = next
                            onBassBoostChanged(next)
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_bass_boost_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.eq_virtualizer_label),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.eq_value_percent, virtualizer / 10),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = virtualizer.toFloat(),
                        onValueChange = { value ->
                            val next = value.roundToInt().coerceIn(0, 1000)
                            virtualizer = next
                            onVirtualizerChanged(next)
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_virtualizer_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                stringResource(R.string.eq_bands_label),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            val bandLabels = listOf(
                "31 Hz" to R.string.eq_band_sub_bass,
                "62 Hz" to R.string.eq_band_sub_bass,
                "125 Hz" to R.string.eq_band_bass,
                "250 Hz" to R.string.eq_band_bass,
                "500 Hz" to R.string.eq_band_midrange,
                "1 kHz" to R.string.eq_band_midrange,
                "2 kHz" to R.string.eq_band_upper_mid,
                "4 kHz" to R.string.eq_band_upper_mid,
                "8 kHz" to R.string.eq_band_treble,
                "16 kHz" to R.string.eq_band_treble
            )

            bandLabels.forEachIndexed { index, (freqLabel, descRes) ->
                val valDb = gains.getOrElse(index) { 0f }
                Card(
                    colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.width(76.dp)) {
                            Text(freqLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(descRes),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Slider(
                            value = valDb,
                            onValueChange = { newDb ->
                                onPresetSelected("Custom")
                                val next = gains.copyOf()
                                if (index in next.indices) next[index] = newDb
                                updateGains(next)
                            },
                            valueRange = -12f..12f,
                            enabled = isEqEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eq_band_slider_$index")
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val rounded = valDb.roundToInt()
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (rounded > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else if (rounded < 0) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                    else surfaceVariant
                                )
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${if (rounded > 0) "+" else ""}$rounded dB",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (rounded > 0) MaterialTheme.colorScheme.primary
                                else if (rounded < 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
