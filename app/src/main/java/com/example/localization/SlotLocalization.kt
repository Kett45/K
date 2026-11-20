package com.example.localization

import com.example.data.SlotEntity

fun localizedSlotName(slot: SlotEntity, strings: AppStrings): String = when (slot.defaultKey) {
    "start" -> strings.slotDefaultStart
    "midday" -> strings.slotDefaultMidday
    "end" -> strings.slotDefaultEnd
    else -> slot.name
}
