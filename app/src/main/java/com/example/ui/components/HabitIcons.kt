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

private val HabitIconMap: HashMap<String, ImageVector> = HashMap<String, ImageVector>(HabitIconCatalog.size * 2).apply {
    for (choice in HabitIconCatalog) {
        put(choice.key, choice.icon)
    }
}

fun habitIconFor(key: String): ImageVector =
    HabitIconMap[key] ?: Icons.Filled.Star

val HabitColorPalette: List<Long> = listOf(
    0xFF00F0FF, // Electric Neon Cyan
    0xFF00FF88, // Phosphor Neon Green
    0xFFE040FB, // Radiant Neon Magenta
    0xFFAA00FF, // Electric Neon Purple
    0xFFFFEA00, // Cyber Neon Yellow
    0xFFFF1744, // Laser Neon Crimson
    0xFF00E5FF, // Aqua Neon Glow
    0xFF76FF03, // Volt Neon Lime
    0xFFFF4081, // Neon Hot Pink
    0xFF651FFF  // Deep Neon Ultraviolet
)

fun localizedSlotName(slot: SlotEntity, strings: AppStrings): String = when {
    slot.defaultKey == "start" || slot.name == "بداية اليوم" -> strings.slotDefaultStart
    slot.defaultKey == "midday" || slot.name == "منتصف اليوم" -> strings.slotDefaultMidday
    slot.defaultKey == "end" || slot.name == "نهاية اليوم" -> strings.slotDefaultEnd
    else -> slot.name
}
