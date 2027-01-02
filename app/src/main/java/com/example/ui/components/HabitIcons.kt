package com.example.ui.components

import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SlotEntity
import com.example.localization.AppStrings
import java.text.BreakIterator

const val EMOJI_ICON_PREFIX = "emoji:"

data class HabitIconChoice(val key: String, val icon: ImageVector, val emoji: String)

val HabitIconCatalog: List<HabitIconChoice> = listOf(
    HabitIconChoice("star", Icons.Filled.Star, "⭐"),
    HabitIconChoice("fitness", Icons.Filled.FitnessCenter, "🏋️"),
    HabitIconChoice("run", Icons.AutoMirrored.Filled.DirectionsRun, "🏃"),
    HabitIconChoice("water", Icons.Filled.LocalDrink, "💧"),
    HabitIconChoice("book", Icons.AutoMirrored.Filled.MenuBook, "📖"),
    HabitIconChoice("meditate", Icons.Filled.SelfImprovement, "🧘"),
    HabitIconChoice("sun", Icons.Filled.WbSunny, "☀️"),
    HabitIconChoice("sleep", Icons.Filled.Bedtime, "🌙"),
    HabitIconChoice("food", Icons.Filled.Restaurant, "🍽️"),
    HabitIconChoice("coffee", Icons.Filled.Coffee, "☕"),
    HabitIconChoice("heart", Icons.Filled.Favorite, "❤️"),
    HabitIconChoice("study", Icons.Filled.School, "🎓"),
    HabitIconChoice("work", Icons.Filled.Work, "💼"),
    HabitIconChoice("code", Icons.Filled.Code, "💻"),
    HabitIconChoice("music", Icons.Filled.MusicNote, "🎵"),
    HabitIconChoice("art", Icons.Filled.Brush, "🎨"),
    HabitIconChoice("health", Icons.Filled.Medication, "💊"),
    HabitIconChoice("check", Icons.Filled.CheckCircle, "✅")
)

val HabitEmojiQuickPicks: List<String> = listOf(
    "🏃", "🏋️", "🚶", "💧", "📖", "✍️", "🎓", "🧠",
    "🧘", "🌙", "💤", "☀️", "☕", "🍽️", "💊", "❤️",
    "🕌", "🤲", "💼", "💻", "🎯", "🔥", "⭐", "✅",
    "🎵", "🎨", "🌱", "🧹", "🛒", "📵"
)

private val HabitIconMap: HashMap<String, ImageVector> = HashMap<String, ImageVector>(HabitIconCatalog.size * 2).apply {
    for (choice in HabitIconCatalog) {
        put(choice.key, choice.icon)
    }
}

private val HabitEmojiMap: HashMap<String, String> = HashMap<String, String>(HabitIconCatalog.size * 2).apply {
    for (choice in HabitIconCatalog) {
        put(choice.key, choice.emoji)
    }
}

fun isCustomEmojiIcon(key: String): Boolean {
    val trimmed = key.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith(EMOJI_ICON_PREFIX)) {
        return trimmed.removePrefix(EMOJI_ICON_PREFIX).isNotBlank()
    }
    return !HabitIconMap.containsKey(trimmed) && trimmed.any { ch ->
        val type = Character.getType(ch)
        type == Character.OTHER_SYMBOL.toInt() || type == Character.SURROGATE.toInt()
    }
}

fun extractCustomEmoji(key: String): String? {
    val trimmed = key.trim()
    if (trimmed.startsWith(EMOJI_ICON_PREFIX)) {
        return trimmed.removePrefix(EMOJI_ICON_PREFIX).trim().takeIf { it.isNotEmpty() }
    }
    return if (isCustomEmojiIcon(trimmed)) trimmed else null
}

fun encodeCustomEmoji(rawInput: String): String? {
    val glyph = extractFirstEmojiGrapheme(rawInput) ?: return null
    return "$EMOJI_ICON_PREFIX$glyph"
}

/**
 * Safely returns the first user-perceived grapheme cluster (supports ZWJ emojis,
 * skin tone modifiers, variation selectors, and regional flags).
 */
fun extractFirstEmojiGrapheme(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val iter = BreakIterator.getCharacterInstance()
    iter.setText(trimmed)
    val start = iter.first()
    val end = iter.next()
    if (start == BreakIterator.DONE || end == BreakIterator.DONE || end <= start) {
        return trimmed.take(2).takeIf { it.isNotBlank() }
    }
    val candidate = trimmed.substring(start, end).trim()
    return candidate.takeIf { it.isNotEmpty() && it.length <= 16 }
}

/**
 * Returns the emoji to display on Android home-screen widgets (RemoteViews)
 * or anywhere text emojis are rendered. Supports custom keyboard emojis directly
 * and maps every built-in preset icon key to its matching emoji.
 */
fun habitEmojiFor(key: String): String {
    extractCustomEmoji(key)?.let { return it }
    return HabitEmojiMap[key.trim()] ?: "⭐"
}

fun habitSymbolDisplayLabel(key: String): String {
    extractCustomEmoji(key)?.let { return it }
    return key.replaceFirstChar { it.uppercase() }
}

fun habitIconFor(key: String): ImageVector =
    HabitIconMap[key] ?: Icons.Filled.Star

/**
 * Renders either the user's chosen keyboard emoji or the built-in Material vector icon.
 */
@Composable
fun HabitSymbol(
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    emojiSize: TextUnit = 17.sp,
    contentDescription: String? = null
) {
    val emoji = extractCustomEmoji(iconKey)
    if (emoji != null) {
        Text(
            text = emoji,
            fontSize = emojiSize,
            maxLines = 1,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = habitIconFor(iconKey),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(iconSize)
        )
    }
}

val HabitColorPalette: List<Long> = listOf(
    0xFF2563EB, // Calm Focus Sapphire
    0xFF10B981, // Serene Growth Emerald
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
