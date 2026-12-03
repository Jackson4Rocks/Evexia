/*
 * Illustrative host wiring. This file is not part of the library module; copy
 * the parts you need into your app. It deliberately uses placeholders instead
 * of Coil / a player so it has no dependencies beyond Compose Material 3.
 */
package com.example.liquidglassdemo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.bar.LiquidGlassBar
import com.liquidglass.bar.LiquidGlassConfig
import com.liquidglass.bar.LiquidGlassHost
import com.liquidglass.bar.LiquidGlassTab
import com.liquidglass.bar.tabbar.rememberFloatingTabBarScrollConnection

private val tabs = listOf(
    LiquidGlassTab("Home", Icons.Rounded.Home),
    LiquidGlassTab("Explore", Icons.Rounded.Explore),
    LiquidGlassTab("Library", Icons.Rounded.LibraryMusic),
    LiquidGlassTab("Search", Icons.Rounded.Search),
)

@Composable
fun LiquidGlassDemo() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(true) }
    val navScroll = rememberFloatingTabBarScrollConnection()

    LiquidGlassHost(
        config = LiquidGlassConfig(),
        scrollConnection = navScroll,
        bar = {
            LiquidGlassBar(
                tabs = tabs,
                selectedIndex = selected,
                onTabSelected = { selected = it },
                scrollConnection = navScroll,
                modifier = Modifier.align(Alignment.BottomCenter),
                inlineAccessory = { modifier ->
                    NowPlaying(modifier, compact = true, playing = playing) {
                        playing = !playing
                    }
                },
                expandedAccessory = { modifier ->
                    NowPlaying(modifier, compact = false, playing = playing) {
                        playing = !playing
                    }
                },
            )
        },
    ) {
        // The page. It is the only thing recorded into the glass backdrop.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        ) {
            Text(
                text = tabs[selected].label,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp),
            )
        }
    }
}

@Composable
private fun NowPlaying(
    modifier: Modifier,
    compact: Boolean,
    playing: Boolean,
    onPlayPause: () -> Unit,
) {
    Row(
        modifier = modifier.padding(
            start = 16.dp,
            end = if (compact) 8.dp else 12.dp,
            top = 4.dp,
            bottom = 4.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 9.dp),
    ) {
        Box(
            Modifier
                .size(30.4.dp)
                .clip(RoundedCornerShape(5.7.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.secondary,
                        ),
                    ),
                ),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = "Glass Garden",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "The Refraction",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                letterSpacing = 0.35.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
        IconButton(onClick = onPlayPause, modifier = Modifier.size(if (compact) 32.dp else 40.dp)) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                modifier = Modifier.size(if (compact) 24.dp else 29.dp),
            )
        }
        if (!compact) {
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = {}, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(29.dp))
            }
        }
    }
}
