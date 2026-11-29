package com.example.data.network

import com.example.core.Brand
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe isolated CookieJar. Two completely separate instances are injected
 * for searchCookies and authCookies so login/keep-alive never invalidates search ViewState.
 *
 * Also tracks session activity and Citrix NetScaler persistence cookies (`NSC_*`, 30-min TTL)
 * so repositories proactively discard stale `JSESSIONID` cookies after prolonged idle periods.
 */
class IsolatedCookieJar(
    private val clock: () -> Long = System::currentTimeMillis
) : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val lastActivityMillis = AtomicLong(0L)
    private val observedStickinessCookie = AtomicBoolean(false)

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = clock()
        if (cookies.isEmpty()) {
            if (lastActivityMillis.get() > 0L) {
                lastActivityMillis.set(now)
            }
            return
        }
        val host = url.host
        val existing = store.getOrPut(host) { mutableListOf() }
        synchronized(existing) {
            cookies.forEach { incoming ->
                existing.removeAll { it.name == incoming.name && it.path == incoming.path }
                if (incoming.expiresAt > now) {
                    existing.add(incoming)
                    if (incoming.name.startsWith(NETSCALER_COOKIE_PREFIX, ignoreCase = true)) {
                        observedStickinessCookie.set(true)
                    }
                }
            }
        }
        lastActivityMillis.set(now)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host
        val list = store[host] ?: return emptyList()
        val now = clock()
        synchronized(list) {
            list.removeAll { it.expiresAt <= now }
            return list.filter { it.matches(url) }.toList()
        }
    }

    fun markActivity() {
        if (!isEmpty()) {
            lastActivityMillis.set(clock())
        }
    }

    fun hasCookieWithPrefix(prefix: String): Boolean {
        val now = clock()
        return store.values.any { list ->
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                list.any { it.name.startsWith(prefix, ignoreCase = true) && it.expiresAt > now }
            }
        }
    }

    /**
     * Returns true when the jar has no active cookies, has been idle longer than [maxIdleMillis],
     * or lost its NetScaler sticky-node cookie (`NSC_*`) while retaining an orphaned `JSESSIONID`.
     */
    fun isSessionStale(maxIdleMillis: Long = Brand.PORTAL_SESSION_TTL_MS): Boolean {
        if (isEmpty()) return true
        val last = lastActivityMillis.get()
        if (last <= 0L) return true
        if (clock() - last > maxIdleMillis) return true
        if (observedStickinessCookie.get() && !hasCookieWithPrefix(NETSCALER_COOKIE_PREFIX)) {
            return true
        }
        return false
    }

    fun isEmpty(): Boolean {
        val now = clock()
        return store.values.all { list ->
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                list.none { it.expiresAt > now }
            }
        }
    }

    fun clear() {
        store.clear()
        lastActivityMillis.set(0L)
        observedStickinessCookie.set(false)
    }

    companion object {
        private const val NETSCALER_COOKIE_PREFIX = "NSC_"
    }
}
