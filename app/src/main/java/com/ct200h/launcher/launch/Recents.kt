package com.ct200h.launcher.launch

private const val KEEP = 5

/** The recently opened apps with [pkg] moved to the front. Only the last few are kept. */
internal fun noteOpened(recent: List<String>, pkg: String): List<String> = (listOf(pkg) + (recent - pkg)).take(KEEP)
