package eu.hxreborn.biometricapplock.prefs

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class AppOverrides(
    val relockDelaySeconds: Int?,
    val blockScreenshots: Boolean?,
    val listedActivities: Set<String> = emptySet(),
    val lockListedActivities: Boolean = false,
    val authMethods: Int? = null,
    val templateId: String? = null,
    val protectHide: Boolean? = null,
    val protectHideLauncher: Boolean? = null,
    val protectClearData: Boolean? = null,
    val protectForceStop: Boolean? = null,
)

data class RecentActivity(
    val className: String,
    val lastSeen: Long,
)

private const val MAX_RECENT_ACTIVITIES = 12

private fun SharedPreferences.getIntOrNull(key: String): Int? =
    if (contains(key)) getInt(key, 0) else null

private fun SharedPreferences.getBooleanOrNull(key: String): Boolean? =
    if (contains(key)) getBoolean(key, false) else null

private fun parseActivities(raw: String?): Set<String> =
    raw?.split('\n')?.filterTo(linkedSetOf()) { it.isNotBlank() }.orEmpty()

private fun parseRecents(raw: String?): List<RecentActivity> =
    raw
        ?.split('\n')
        ?.mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val name = line.substringBeforeLast(' ', line)
            val ts = line.substringAfterLast(' ', "").toLongOrNull() ?: 0L
            RecentActivity(name, ts)
        }.orEmpty()

private fun serializeRecents(recents: List<RecentActivity>): String =
    recents.joinToString("\n") { "${it.className} ${it.lastSeen}" }

class AppOverridesRepository(
    private val local: SharedPreferences,
    private val remoteProvider: () -> SharedPreferences? = { null },
) {
    private fun relockKey(pkg: String) = "app_override:$pkg:relock_delay_seconds"

    private fun blockScreenshotsKey(pkg: String) = "app_override:$pkg:block_screenshots"

    private fun listedActivitiesKey(pkg: String) = "app_override:$pkg:allowed_activities"

    private fun lockListedActivitiesKey(pkg: String) = "app_override:$pkg:lock_listed_activities"

    private fun authMethodsKey(pkg: String) = "app_override:$pkg:auth_methods"

    private fun templateIdKey(pkg: String) = "app_override:$pkg:template_id"

    private fun protectHideKey(pkg: String) = "app_override:$pkg:protect_hide"

    private fun protectHideLauncherKey(pkg: String) = "app_override:$pkg:protect_hide_launcher"

    private fun protectClearDataKey(pkg: String) = "app_override:$pkg:protect_clear_data"

    private fun protectForceStopKey(pkg: String) = "app_override:$pkg:protect_force_stop"

    private fun recentsKey(pkg: String) = "recents:$pkg"

    private fun prefix(pkg: String) = "app_override:$pkg:"

    private fun currentOverrides(pkg: String) =
        AppOverrides(
            relockDelaySeconds = local.getIntOrNull(relockKey(pkg)),
            blockScreenshots = local.getBooleanOrNull(blockScreenshotsKey(pkg)),
            listedActivities = parseActivities(local.getString(listedActivitiesKey(pkg), null)),
            lockListedActivities = local.getBoolean(lockListedActivitiesKey(pkg), false),
            authMethods = local.getIntOrNull(authMethodsKey(pkg)),
            templateId = local.getString(templateIdKey(pkg), null)?.takeIf { it.isNotEmpty() },
            protectHide = local.getBooleanOrNull(protectHideKey(pkg)),
            protectHideLauncher = local.getBooleanOrNull(protectHideLauncherKey(pkg)),
            protectClearData = local.getBooleanOrNull(protectClearDataKey(pkg)),
            protectForceStop = local.getBooleanOrNull(protectForceStopKey(pkg)),
        )

    fun authMethods(pkg: String): Int? = local.getIntOrNull(authMethodsKey(pkg))

    fun templateId(pkg: String): String? =
        local.getString(templateIdKey(pkg), null)?.takeIf { it.isNotEmpty() }

    fun current(pkg: String): AppOverrides = currentOverrides(pkg)

    fun observe(pkg: String): Flow<AppOverrides> =
        callbackFlow {
            trySend(currentOverrides(pkg))
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key?.startsWith(prefix(pkg)) == true) trySend(currentOverrides(pkg))
                }
            local.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { local.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    fun observeRecentActivities(pkg: String): Flow<List<RecentActivity>> =
        callbackFlow {
            val key = recentsKey(pkg)
            trySend(parseRecents(local.getString(key, null)))
            val listener =
                SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                    if (changed == key) trySend(parseRecents(local.getString(key, null)))
                }
            local.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { local.unregisterOnSharedPreferenceChangeListener(listener) }
        }

    private fun editLocalAndRemote(action: SharedPreferences.Editor.() -> Unit) {
        local.edit(action = action)
        runCatching {
            remoteProvider()?.edit(commit = false) {
                action()
                Prefs.LAST_REMOTE_WRITE.write(this, System.currentTimeMillis())
            }
        }
    }

    fun setRelockDelaySeconds(
        pkg: String,
        seconds: Int?,
    ) {
        val key = relockKey(pkg)
        editLocalAndRemote { if (seconds == null) remove(key) else putInt(key, seconds) }
    }

    fun setBlockScreenshots(
        pkg: String,
        blocked: Boolean?,
    ) {
        val key = blockScreenshotsKey(pkg)
        editLocalAndRemote { if (blocked == null) remove(key) else putBoolean(key, blocked) }
    }

    fun setAuthMethods(
        pkg: String,
        mask: Int?,
    ) {
        val key = authMethodsKey(pkg)
        local.edit { if (mask == null) remove(key) else putInt(key, mask) }
    }

    fun setListedActivities(
        pkg: String,
        activities: Set<String>,
    ) {
        val key = listedActivitiesKey(pkg)
        editLocalAndRemote {
            if (activities.isEmpty()) remove(key) else putString(key, activities.joinToString("\n"))
        }
    }

    fun setLockListedActivities(
        pkg: String,
        enabled: Boolean,
    ) {
        val key = lockListedActivitiesKey(pkg)
        editLocalAndRemote { if (enabled) putBoolean(key, true) else remove(key) }
    }

    fun recordRecentActivity(
        pkg: String,
        className: String,
    ) {
        if (className.isBlank()) return
        val key = recentsKey(pkg)
        val existing = parseRecents(local.getString(key, null)).filter { it.className != className }
        val updated =
            (listOf(RecentActivity(className, System.currentTimeMillis())) + existing).take(
                MAX_RECENT_ACTIVITIES,
            )
        local.edit { putString(key, serializeRecents(updated)) }
    }

    fun setTemplateId(
        pkg: String,
        id: String?,
    ) {
        val key = templateIdKey(pkg)
        editLocalAndRemote { if (id == null) remove(key) else putString(key, id) }
    }

    fun setProtectHide(
        pkg: String,
        enabled: Boolean?,
    ) {
        val key = protectHideKey(pkg)
        editLocalAndRemote { if (enabled == null) remove(key) else putBoolean(key, enabled) }
    }

    fun setProtectHideLauncher(
        pkg: String,
        enabled: Boolean?,
    ) {
        val key = protectHideLauncherKey(pkg)
        editLocalAndRemote { if (enabled == null) remove(key) else putBoolean(key, enabled) }
    }

    fun setProtectClearData(
        pkg: String,
        enabled: Boolean?,
    ) {
        val key = protectClearDataKey(pkg)
        editLocalAndRemote { if (enabled == null) remove(key) else putBoolean(key, enabled) }
    }

    fun setProtectForceStop(
        pkg: String,
        enabled: Boolean?,
    ) {
        val key = protectForceStopKey(pkg)
        editLocalAndRemote { if (enabled == null) remove(key) else putBoolean(key, enabled) }
    }

    fun reset(pkg: String) =
        editLocalAndRemote {
            remove(relockKey(pkg))
            remove(blockScreenshotsKey(pkg))
            remove(authMethodsKey(pkg))
            remove(templateIdKey(pkg))
            remove(protectHideKey(pkg))
            remove(protectHideLauncherKey(pkg))
            remove(protectClearDataKey(pkg))
            remove(protectForceStopKey(pkg))
        }

    fun prune(installedPackageKeys: Set<String>) {
        val keys = local.all.keys
        val overrideKeys =
            keys.filter { key ->
                if (!key.startsWith("app_override:")) return@filter false
                val pkgPart = key.removePrefix("app_override:")
                val firstColon = pkgPart.indexOf(':')
                if (firstColon == -1) return@filter false
                val secondColon = pkgPart.indexOf(':', firstColon + 1)
                if (secondColon == -1) return@filter false
                val packageKey = pkgPart.substring(0, secondColon)
                packageKey !in installedPackageKeys
            }
        if (overrideKeys.isNotEmpty()) {
            editLocalAndRemote { overrideKeys.forEach { remove(it) } }
        }
        val recentsKeys =
            keys.filter {
                it.startsWith("recents:") && it.removePrefix("recents:") !in installedPackageKeys
            }
        if (recentsKeys.isNotEmpty()) {
            local.edit { recentsKeys.forEach { remove(it) } }
        }
    }
}
