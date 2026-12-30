package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
    embeddedText: String = ""
) {
    val text: String? = when {
        subtitleTrack == null -> null
        subtitleTrack.srtLines.isNotEmpty() -> {
            val adjustedPos = currentPositionMs - delayMs - subtitleTrack.delayMs
            subtitleTrack.srtLines.firstOrNull { line ->
                adjustedPos in line.startTimeMs..line.endTimeMs
            }?.text
        }
        !subtitleTrack.isExternal -> embeddedText.takeIf { it.isNotBlank() }
        else -> null
    }
    if (text.isNullOrBlank()) return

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
}
