package com.ct200h.launcher.apps

data class AppEntry(val pkg: String, val label: String)

/** What the Apps screen shows: everything except hidden apps and this launcher, by name. */
fun visibleApps(all: List<AppEntry>, hidden: Set<String>, self: String): List<AppEntry> =
    all.filter { it.pkg != self && it.pkg !in hidden }.sortedBy { it.label.lowercase() }
