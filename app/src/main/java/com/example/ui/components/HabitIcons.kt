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
    0xFF1E3A8A, // Royal Navy
    0xFF059669, // Executive Emerald
    0xFF2563EB, // Sapphire Blue
    0xFF0D9488, // Deep Teal
    0xFF4F46E5, // Indigo
    0xFFD97706, // Refined Amber
    0xFF0284C7, // Steel Sky
    0xFF7C3AED, // Royal Violet
    0xFFDC2626, // Crimson Accent
    0xFF475569  // Slate Charcoal
)

fun Color.Companion.fromHexLong(hex: Long): Color = Color(hex)

fun localizedSlotName(slot: SlotEntity, strings: AppStrings): String = when (slot.defaultKey) {
    "start" -> strings.slotDefaultStart
    "midday" -> strings.slotDefaultMidday
    "end" -> strings.slotDefaultEnd
    else -> slot.name
}
