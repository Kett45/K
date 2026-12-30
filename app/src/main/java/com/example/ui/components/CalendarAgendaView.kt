package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.formatTimeMinutes

private val AgendaCardShape = RoundedCornerShape(14.dp)

private data class AgendaDayBucket(
    val date: DateKey,
    val habits: List<HabitEntity>
)

/**
 * Google Calendar-style Agenda ("Terminübersicht") view showing the next 30 days.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarAgendaView(
    anchorDate: DateKey,
    habits: List<HabitEntity>,
    entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
    onOpenDay: (DateKey) -> Unit,
    onHabitClick: (HabitEntity, DateKey) -> Unit,
    onHabitLongClick: ((HabitEntity, DateKey) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val today = remember { DateKey.today() }

    val buckets = remember(anchorDate, habits) {
        (0 until 30).mapNotNull { offset ->
            val d = anchorDate.plusDays(offset)
            val iso = d.toIsoString()
            val list = habits.filter { it.appliesToDate(iso) }
                .sortedWith(compareBy<HabitEntity> { it.allDay }.thenBy { it.startMinutes ?: 1500 }.thenBy { it.sortOrder })
            if (list.isEmpty()) null else AgendaDayBucket(d, list)
        }
    }

    if (buckets.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = strings.calNoEventsUpcoming,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(buckets, key = { it.date.isoString }) { bucket ->
            val isToday = bucket.date == today
            val dayEntries = entriesByDate[bucket.date.isoString].orEmpty()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Date badge column
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDay(bucket.date) }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = strings.weekdayShort(bucket.date.isoDayOfWeek()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                    ) {
                        Text(
                            text = bucket.date.day.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = strings.monthName(bucket.date.month).take(3),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Events for that day
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bucket.habits.forEach { habit ->
                        val done = dayEntries[habit.id]?.done == true
                        val color = Color(habit.colorHex)
                        Surface(
                            shape = AgendaCardShape,
                            color = color.copy(alpha = if (done) 0.14f else 0.22f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onHabitClick(habit, bucket.date) },
                                    onLongClick = onHabitLongClick?.let { callback ->
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            callback(habit, bucket.date)
                                        }
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 12.dp,
                                        end = if (onHabitLongClick != null) 2.dp else 12.dp,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(color)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val startMin = habit.startMinutes
                                    val endMin = habit.endMinutes
                                    val timeSubtitle = if (!habit.allDay && startMin != null && endMin != null && endMin > startMin) {
                                        "${formatTimeMinutes(startMin)}–${formatTimeMinutes(endMin)} · ${
                                            RecurrenceEngine.formatDuration(startMin, endMin, strings)
                                        }"
                                    } else {
                                        strings.calAllDayLabel
                                    }
                                    Text(
                                        text = timeSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (done) color else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (onHabitLongClick != null) {
                                    IconButton(
                                        onClick = { onHabitLongClick(habit, bucket.date) },
                                        modifier = Modifier.testTag("agenda_habit_menu_${habit.id}_${bucket.date.toIsoString()}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = strings.habitQuickActionsTitle,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
