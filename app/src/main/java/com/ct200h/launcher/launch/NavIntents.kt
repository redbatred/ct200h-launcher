package com.ct200h.launcher.launch

import java.net.URLEncoder

const val GOOGLE_MAPS = "com.google.android.apps.maps"

/** The URI that starts navigation to [address] in [navPkg], or null when there is no address. */
fun navigationUri(address: String, navPkg: String): String? {
    val trimmed = address.trim()
    if (trimmed.isEmpty()) return null
    // a plus sign means a space only in web forms; map apps differ, and %20 is read the same by all
    val q = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
    return if (navPkg == GOOGLE_MAPS) "google.navigation:q=$q" else "geo:0,0?q=$q"
}
