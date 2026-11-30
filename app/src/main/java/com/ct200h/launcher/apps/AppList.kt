package com.ct200h.launcher.apps

data class AppEntry(val pkg: String, val label: String)

/** What the Apps screen shows: everything except hidden apps and this launcher, by name. */
fun visibleApps(all: List<AppEntry>, hidden: Set<String>, self: String): List<AppEntry> =
    all.filter { it.pkg != self && it.pkg !in hidden }.sortedBy { it.label.lowercase() }

/** The apps whose name contains [query], those that start with it first. A blank query keeps them all. */
fun searchApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return apps
    val hits = apps.filter { it.label.lowercase().contains(q) }
    return hits.filter { it.label.lowercase().startsWith(q) } + hits.filterNot { it.label.lowercase().startsWith(q) }
}
