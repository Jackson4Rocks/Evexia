package com.jackson4rocks.evexia.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.BasicText
import com.jackson4rocks.evexia.util.DateUtils
import kotlinx.coroutines.delay
import java.time.Instant

/** Wall-clock "now" that re-ticks every period so countdowns stay live. */
@Composable
fun rememberNowMillis(periodMs: Long = 1000): Long {
    var now by remember { mutableLongStateOf(Instant.now().toEpochMilli()) }
    LaunchedEffect(periodMs) {
        while (true) {
            delay(periodMs)
            now = Instant.now().toEpochMilli()
        }
    }
    return now
}

/** Snapshot of a live countdown: "3d 04:31:09" while in the future, `null` once passed. */
data class LiveCountdown(
    val label: String?,
    val millisLeft: Long,
)

@Composable
fun rememberLiveCountdown(targetMillis: Long): LiveCountdown {
    val now = rememberNowMillis()
    val left = targetMillis - now
    return remember(targetMillis, now) {
        LiveCountdown(label = DateUtils.countdownLabel(targetMillis, now), millisLeft = left)
    }
}

/**
 * A ticking countdown in the shape of a flip clock: "3d 04:31:09", updating
 * every second. Composes nothing once the target has passed.
 */
@Composable
fun LiveCountdownText(
    targetMillis: Long,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    val label = rememberLiveCountdown(targetMillis).label ?: return
    BasicText(
        text = label,
        style = style.copy(
            color = color,
            fontFeatureSettings = "tnum",
            fontWeight = if (bold) FontWeight.SemiBold else style.fontWeight,
        ),
        modifier = modifier,
    )
}
