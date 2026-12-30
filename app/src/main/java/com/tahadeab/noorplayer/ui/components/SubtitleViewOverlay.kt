package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.data.model.SubtitleTrack

@Composable
fun SubtitleViewOverlay(
    currentPositionMs: Long,
    subtitleTrack: SubtitleTrack?,
    delayMs: Long = 0L,
    fontSizeSp: Int = 18,
    textColorHex: String = "#FFFFFF",
    bgColorHex: String = "#80000000",
    embeddedText: String = "",
    secondarySubtitleTrack: SubtitleTrack? = null
) {
    fun resolve(track: SubtitleTrack?): String? = when {
        track == null -> null
        track.srtLines.isNotEmpty() -> {
            val adjustedPos = currentPositionMs - delayMs - track.delayMs
            track.srtLines.firstOrNull { line ->
                adjustedPos in line.startTimeMs..line.endTimeMs
            }?.text
        }
        !track.isExternal -> embeddedText.takeIf { it.isNotBlank() }
        else -> null
    }
    val text = resolve(subtitleTrack)
    val secondaryText = resolve(secondarySubtitleTrack)
    if (text.isNullOrBlank() && secondaryText.isNullOrBlank()) return

    val parsedTextColor = try {
        Color(android.graphics.Color.parseColor(textColorHex))
    } catch (e: Exception) {
        Color.White
    }
    val parsedBgColor = try {
        Color(android.graphics.Color.parseColor(bgColorHex))
    } catch (e: Exception) {
        Color.Black.copy(alpha = 0.6f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 60.dp, start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!text.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .background(parsedBgColor, shape = RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = text,
                        color = parsedTextColor,
                        fontSize = fontSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (!secondaryText.isNullOrBlank()) {
                if (!text.isNullOrBlank()) Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .background(parsedBgColor.copy(alpha = 0.82f), shape = RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = secondaryText,
                        color = parsedTextColor.copy(alpha = 0.92f),
                        fontSize = (fontSizeSp - 3).coerceAtLeast(11).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
