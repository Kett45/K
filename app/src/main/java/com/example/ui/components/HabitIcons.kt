package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.SlotEntity
import com.example.localization.AppStrings

data class HabitIconChoice(val key: String, val icon: ImageVector)

val HabitIconCatalog: List<HabitIconChoice> = listOf(
    HabitIconChoice("star", Icons.Filled.Star),
    HabitIconChoice("fitness", Icons.Filled.FitnessCenter),
    HabitIconChoice("run", Icons.AutoMirrored.Filled.DirectionsRun),
    HabitIconChoice("water", Icons.Filled.LocalDrink),
    HabitIconChoice("book", Icons.AutoMirrored.Filled.MenuBook),
    HabitIconChoice("meditate", Icons.Filled.SelfImprovement),
    HabitIconChoice("sun", Icons.Filled.WbSunny),
    HabitIconChoice("sleep", Icons.Filled.Bedtime),
    HabitIconChoice("food", Icons.Filled.Restaurant),
    HabitIconChoice("coffee", Icons.Filled.Coffee),
    HabitIconChoice("heart", Icons.Filled.Favorite),
    HabitIconChoice("study", Icons.Filled.School),
    HabitIconChoice("work", Icons.Filled.Work),
    HabitIconChoice("code", Icons.Filled.Code),
    HabitIconChoice("music", Icons.Filled.MusicNote),
    HabitIconChoice("art", Icons.Filled.Brush),
    HabitIconChoice("health", Icons.Filled.Medication),
    HabitIconChoice("check", Icons.Filled.CheckCircle)
)

fun habitIconFor(key: String): ImageVector =
    HabitIconCatalog.firstOrNull { it.key == key }?.icon ?: Icons.Filled.Star

val HabitColorPalette: List<Long> = listOf(
    0xFFFF6B35, // Sunrise Coral
    0xFF0EA5E9, // Sky Teal
    0xFF16A34A, // Fresh Mint
    0xFFF59E0B, // Sunny Gold
    0xFF8B5CF6, // Vivid Violet
    0xFFEC4899, // Playful Pink
    0xFF14B8A6, // Ocean Aqua
    0xFFE11D48, // Berry Red
    0xFF3B82F6, // Royal Blue
    0xFF84CC16  // Lime Spark
)

fun Color.Companion.fromHexLong(hex: Long): Color = Color(hex)

fun localizedSlotName(slot: SlotEntity, strings: AppStrings): String = when (slot.defaultKey) {
    "start" -> strings.slotDefaultStart
    "midday" -> strings.slotDefaultMidday
    "end" -> strings.slotDefaultEnd
    else -> slot.name
}
