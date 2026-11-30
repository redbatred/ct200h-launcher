package com.ct200h.launcher.launch

/** A rail or home screen action that opens an app the owner chooses. */
enum class Slot { MUSIC, PHONE, CAMERA, NAV }

sealed interface Target {
    /** Open this installed app. */
    data class App(val pkg: String) : Target
    /** Nothing usable is assigned: ask the owner to choose an app for the slot. */
    data class Pick(val slot: Slot) : Target
}

fun resolveSlot(slot: Slot, assigned: String?, installed: Set<String>): Target =
    if (assigned != null && assigned in installed) Target.App(assigned) else Target.Pick(slot)

/** Music opens whatever is playing right now, otherwise the assigned default. */
fun resolveMusic(playingPkg: String?, assigned: String?, installed: Set<String>): Target =
    if (playingPkg != null && playingPkg in installed) Target.App(playingPkg)
    else resolveSlot(Slot.MUSIC, assigned, installed)
