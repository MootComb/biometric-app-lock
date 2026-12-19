package eu.hxreborn.biometricapplock.prefs

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class BackupOptions(
    val restoreSettings: Boolean = true,
    val skipMissingPackages: Boolean = false,
    val importAppConfigs: Boolean = true,
    val overwriteAppConfigs: Boolean = false,
    val importTemplates: Boolean = true,
    val overwriteTemplates: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val selectedTemplates: Set<String> = emptySet(),
    val replaceAll: Boolean = false,
)

data class ImportResult(
    val settingsRestored: Boolean,
    val packagesImported: Int,
    val packagesSkipped: Int,
    val templatesImported: Int,
    val templatesSkipped: Int,
)

object SettingsBackup {
    private const val VERSION = 1
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private const val TOKEN_LENGTH = 32

    private val EXCLUDED_SETTINGS =
        setOf(
            Prefs.LOCKED_PACKAGES.key,
            Prefs.LOCK_COMMAND_TOKEN.key,
            Prefs.LAST_REMOTE_WRITE.key,
            Prefs.UNINSTALL_AUTH_GRANT_MS.key,
        )

    private val random = SecureRandom()

    fun randomToken(): String =
        buildString(TOKEN_LENGTH) {
            repeat(TOKEN_LENGTH) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }

    fun export(context: Context): String {
        val prefs = context.getSharedPreferences(Prefs.GROUP, Context.MODE_PRIVATE)
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("timestamp", System.currentTimeMillis())

        val settings = JSONObject()
        Prefs.all.forEach { spec ->
            if (spec.key in EXCLUDED_SETTINGS) return@forEach
            val value = spec.read(prefs)
            settings.put(spec.key, value)
        }
        if (Prefs.LOCK_COMMAND_ENABLED.read(prefs)) {
            settings.put(Prefs.LOCK_COMMAND_TOKEN.key, Prefs.LOCK_COMMAND_TOKEN.read(prefs))
        }
        root.put("settings", settings)

        root.put("locked_packages", Prefs.LOCKED_PACKAGES.read(prefs))

        val overrides = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (!key.startsWith("app_override:")) return@forEach
            overrides.put(key, value)
        }
        root.put("app_overrides", overrides)

        val templates = prefs.getString("templates", "[]") ?: "[]"
        root.put("templates", JSONArray(templates))

        return root.toString(2)
    }

    fun import(
        context: Context,
        json: String,
        options: BackupOptions,
    ): ImportResult {
        val root = JSONObject(json)
        val prefs = context.getSharedPreferences(Prefs.GROUP, Context.MODE_PRIVATE)
        val editor = prefs.edit()

        var settingsRestored = false
        if (options.restoreSettings) {
            val settings = root.optJSONObject("settings")
            if (settings != null) {
                Prefs.all.forEach { spec ->
                    if (spec.key in EXCLUDED_SETTINGS) return@forEach
                    if (!settings.has(spec.key)) return@forEach
                    applySetting(editor, spec, settings)
                }
                if (settings.has(Prefs.LOCK_COMMAND_TOKEN.key)) {
                    editor.putString(
                        Prefs.LOCK_COMMAND_TOKEN.key,
                        settings.optString(Prefs.LOCK_COMMAND_TOKEN.key),
                    )
                }
                settingsRestored = true
            }
        }

        var packagesImported = 0
        var packagesSkipped = 0
        if (options.importAppConfigs) {
            val lockedRaw = root.optString("locked_packages", "")
            val importedLocked = Prefs.parseLockedPackages(lockedRaw)
            val currentLocked = Prefs.parseLockedPackages(Prefs.LOCKED_PACKAGES.read(prefs))
            val pm = context.packageManager

            val filtered = LinkedHashSet<String>()
            importedLocked.forEach { key ->
                if (options.selectedPackages.isNotEmpty() &&
                    key !in options.selectedPackages
                ) {
                    return@forEach
                }
                if (options.skipMissingPackages &&
                    !isInstalled(pm, key)
                ) {
                    packagesSkipped++
                    return@forEach
                }
                filtered += key
            }

            val resultLocked =
                if (options.overwriteAppConfigs || options.replaceAll) {
                    filtered
                } else {
                    currentLocked + filtered
                }
            editor.putString(Prefs.LOCKED_PACKAGES.key, Prefs.serializeLockedPackages(resultLocked))
            packagesImported = filtered.size

            val overrides = root.optJSONObject("app_overrides")
            if (overrides != null && (options.overwriteAppConfigs || options.replaceAll)) {
                prefs.all.keys
                    .filter { it.startsWith("app_override:") }
                    .forEach { editor.remove(it) }
            }
            if (overrides != null) {
                val keys = overrides.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (!key.startsWith("app_override:")) continue
                    val pkgKey = key.removePrefix("app_override:").substringBeforeLast(':')
                    if (options.selectedPackages.isNotEmpty() &&
                        pkgKey !in options.selectedPackages
                    ) {
                        continue
                    }
                    if (options.skipMissingPackages &&
                        !isInstalled(pm, pkgKey)
                    ) {
                        continue
                    }
                    val value = overrides.opt(key)
                    when (value) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is String -> editor.putString(key, value)
                    }
                }
            }
        }

        var templatesImported = 0
        var templatesSkipped = 0
        if (options.importTemplates) {
            val imported = root.optJSONArray("templates")
            if (imported != null && imported.length() > 0) {
                val current = prefs.getString("templates", "[]") ?: "[]"
                val currentArr = runCatching { JSONArray(current) }.getOrDefault(JSONArray())
                val merged = JSONArray()
                val seenIds = mutableSetOf<String>()
                if (!options.overwriteTemplates && !options.replaceAll) {
                    for (i in 0 until currentArr.length()) {
                        val obj = currentArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        if (id.isNotEmpty()) seenIds += id
                        merged.put(obj)
                    }
                }
                for (i in 0 until imported.length()) {
                    val obj = imported.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (options.selectedTemplates.isNotEmpty() &&
                        id !in options.selectedTemplates
                    ) {
                        templatesSkipped++
                        continue
                    }
                    if (options.overwriteTemplates || options.replaceAll) {
                        merged.put(obj)
                        templatesImported++
                    } else if (id.isEmpty() || seenIds.add(id)) {
                        merged.put(obj)
                        templatesImported++
                    } else {
                        templatesSkipped++
                    }
                }
                editor.putString("templates", merged.toString())
            }
        }

        editor.apply()
        return ImportResult(
            settingsRestored = settingsRestored,
            packagesImported = packagesImported,
            packagesSkipped = packagesSkipped,
            templatesImported = templatesImported,
            templatesSkipped = templatesSkipped,
        )
    }

    private fun applySetting(
        editor: android.content.SharedPreferences.Editor,
        spec: PrefSpec<*>,
        settings: JSONObject,
    ) {
        when (spec) {
            is BoolPref -> {
                editor.putBoolean(spec.key, settings.optBoolean(spec.key, spec.default))
            }

            is StringPref -> {
                editor.putString(spec.key, settings.optString(spec.key, spec.default))
            }

            is IntPref -> {
                editor.putInt(spec.key, settings.optInt(spec.key, spec.default))
            }

            is LongPref -> {
                editor.putLong(spec.key, settings.optLong(spec.key, spec.default))
            }
        }
    }

    private fun isInstalled(
        pm: PackageManager,
        packageKey: String,
    ): Boolean {
        val pkg = packageKey.substringBeforeLast(':')
        return runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
    }
}
