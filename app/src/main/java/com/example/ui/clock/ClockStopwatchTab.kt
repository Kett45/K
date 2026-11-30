package com.example.ui.clock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clock.ClockMath
import com.example.data.StopwatchState
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import kotlinx.coroutines.delay

@Composable
fun ClockStopwatchTab(
    stopwatch: StopwatchState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit
) {
    val strings = LocalAppStrings.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(stopwatch.isRunning) {
        while (stopwatch.isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(33L)
        }
    }

    val totalElapsedMs = stopwatch.currentElapsedMs(nowMillis)
    val currentLapMs = stopwatch.currentLapSplitMs(nowMillis)
    val (fastestLapNum, slowestLapNum) = remember(stopwatch.laps) {
        ClockMath.findFastestAndSlowestLap(stopwatch.laps)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("clock_stopwatch_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Digital readout card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = ClockMath.formatStopwatchMs(totalElapsedMs),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 44.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("clock_sw_readout")
                )

                if (stopwatch.laps.isNotEmpty()) {
                    Text(
                        text = "${strings.clockSwCurrentLap} #${stopwatch.laps.size + 1}: ${ClockMath.formatStopwatchMs(currentLapMs)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = DisplayFontFamily
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Controls row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { if (stopwatch.isRunning) onPause() else onStart() },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("clock_sw_start_pause_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = if (stopwatch.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (stopwatch.isRunning) strings.clockSwPause else strings.clockSwStart,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FilledTonalButton(
                        onClick = onLap,
                        enabled = stopwatch.isRunning || totalElapsedMs > 0L,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clock_sw_lap_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.clockSwLap, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onReset,
                        enabled = totalElapsedMs > 0L || stopwatch.laps.isNotEmpty(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clock_sw_reset_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.clockSwReset, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Laps table
        if (stopwatch.laps.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.clockSwLapHeader,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = strings.clockSwSplitHeader,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = strings.clockSwTotalHeader,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(stopwatch.laps, key = { it.lapNumber }) { lap ->
                            val isFastest = lap.lapNumber == fastestLapNum
                            val isSlowest = lap.lapNumber == slowestLapNum
                            val accentColor = when {
                                isFastest -> Color(0xFF10B981)
                                isSlowest -> Color(0xFFEF4444)
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${lap.lapNumber}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = accentColor
                                    )
                                    if (isFastest || isSlowest) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accentColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = if (isFastest) strings.clockSwFastest else strings.clockSwSlowest,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = ClockMath.formatStopwatchMs(lap.lapSplitMs),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = accentColor
                                )

                                Text(
                                    text = ClockMath.formatStopwatchMs(lap.totalElapsedMs),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = DisplayFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }
}
