package com.example.core

object Brand {
    const val APP_NAME = "EmpleoEC"
    const val BASE_URL = "https://encuentraempleo.trabajo.gob.ec/socioEmpleo-war"
    const val GITHUB_REPO_URL = "https://github.com/anderfreire/EmpleoEC"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    const val MAX_RECENT_SEARCHES = 8
    const val FRESH_SEARCH_CACHE_MS = 60_000L
    const val STALE_SEARCH_CACHE_MS = 600_000L
    const val METADATA_CACHE_MS = 30 * 60_000L
    const val CATALOG_CACHE_MS = 24 * 60 * 60_000L
    const val PORTAL_SESSION_TTL_MS = 20 * 60_000L
    const val IDLE_EVICT_THRESHOLD_MS = 90_000L
}
