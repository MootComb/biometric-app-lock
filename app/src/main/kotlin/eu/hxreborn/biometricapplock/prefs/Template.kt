package eu.hxreborn.biometricapplock.prefs

import eu.hxreborn.biometricapplock.util.METHODS_DEFAULT
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class LockBehavior { ONLY_THIS, SAME_TEMPLATE, ALL }

enum class SecretType { SYSTEM, PIN, PASSWORD, PATTERN }

enum class UnlockMode { SYSTEM, CUSTOM, BOTH }

data class Template(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Default",
    val relockDelaySeconds: Int = 0,
    val relockOnScreenOff: Boolean = true,
    val relockOnTaskRemoved: Boolean = true,
    val blockScreenshots: Boolean = false,
    val hideNotificationContent: Boolean = false,
    val requireConfirmation: Boolean = false,
    val opaquePrompt: Boolean = false,
    val unlockMethods: Int = METHODS_DEFAULT,
    val unlockMode: UnlockMode = UnlockMode.SYSTEM,
    val unlockScore: Int = 0,
    val lockBehavior: LockBehavior = LockBehavior.ONLY_THIS,
    val wifiSsids: List<String> = emptyList(),
    val secretType: SecretType = SecretType.SYSTEM,
    val secretHash: String? = null,
    val secretSalt: String? = null,
    val patternSize: Int = 3,
    val pinLength: Int = 4,
    val protectUninstall: Boolean = false,
    val protectClearData: Boolean = false,
    val protectForceStop: Boolean = false,
    val protectHide: Boolean = false,
    val protectHideLauncher: Boolean = false,
) {
    fun toJson(): JSONObject =
        JSONObject().apply {
            put("id", id)
            put("name", name)
            put("relockDelaySeconds", relockDelaySeconds)
            put("relockOnScreenOff", relockOnScreenOff)
            put("relockOnTaskRemoved", relockOnTaskRemoved)
            put("blockScreenshots", blockScreenshots)
            put("hideNotificationContent", hideNotificationContent)
            put("requireConfirmation", requireConfirmation)
            put("opaquePrompt", opaquePrompt)
            put("unlockMethods", unlockMethods)
            put("unlockMode", unlockMode.name)
            put("unlockScore", unlockScore)
            put("lockBehavior", lockBehavior.name)
            put("wifiSsids", JSONArray(wifiSsids))
            put("secretType", secretType.name)
            if (secretHash != null) put("secretHash", secretHash)
            if (secretSalt != null) put("secretSalt", secretSalt)
            put("patternSize", patternSize)
            put("pinLength", pinLength)
            put("protectUninstall", protectUninstall)
            put("protectClearData", protectClearData)
            put("protectForceStop", protectForceStop)
            put("protectHide", protectHide)
            put("protectHideLauncher", protectHideLauncher)
        }

    companion object {
        fun fromJson(obj: JSONObject): Template {
            val ids = obj.optJSONArray("wifiSsids")
            val ssids = mutableListOf<String>()
            if (ids != null) {
                for (i in 0 until ids.length()) {
                    val s = ids.optString(i)
                    if (s.isNotEmpty()) ssids += s
                }
            }
            return Template(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "Default"),
                relockDelaySeconds = obj.optInt("relockDelaySeconds", 0),
                relockOnScreenOff = obj.optBoolean("relockOnScreenOff", true),
                relockOnTaskRemoved = obj.optBoolean("relockOnTaskRemoved", true),
                blockScreenshots = obj.optBoolean("blockScreenshots", false),
                hideNotificationContent = obj.optBoolean("hideNotificationContent", false),
                requireConfirmation = obj.optBoolean("requireConfirmation", false),
                opaquePrompt = obj.optBoolean("opaquePrompt", false),
                unlockMethods = obj.optInt("unlockMethods", METHODS_DEFAULT),
                unlockMode =
                    runCatching { UnlockMode.valueOf(obj.optString("unlockMode", "SYSTEM")) }
                        .getOrDefault(UnlockMode.SYSTEM),
                unlockScore = obj.optInt("unlockScore", 0),
                lockBehavior =
                    runCatching { LockBehavior.valueOf(obj.optString("lockBehavior", "ONLY_THIS")) }
                        .getOrDefault(LockBehavior.ONLY_THIS),
                wifiSsids = ssids,
                secretType =
                    runCatching {
                        when (val raw = obj.optString("secretType", "SYSTEM")) {
                            "NONE" -> SecretType.SYSTEM
                            else -> SecretType.valueOf(raw)
                        }
                    }.getOrDefault(SecretType.SYSTEM),
                secretHash =
                    if (obj.has("secretHash")) {
                        obj.optString("secretHash").takeIf { it.isNotEmpty() && it != "null" }
                    } else {
                        null
                    },
                secretSalt =
                    if (obj.has("secretSalt")) {
                        obj.optString("secretSalt").takeIf { it.isNotEmpty() && it != "null" }
                    } else {
                        null
                    },
                patternSize = obj.optInt("patternSize", 3),
                pinLength = obj.optInt("pinLength", 4),
                protectUninstall = obj.optBoolean("protectUninstall", false),
                protectClearData = obj.optBoolean("protectClearData", false),
                protectForceStop = obj.optBoolean("protectForceStop", false),
                protectHide = obj.optBoolean("protectHide", false),
                protectHideLauncher = obj.optBoolean("protectHideLauncher", false),
            )
        }

        fun listFromJson(raw: String): List<Template> =
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { fromJson(it) }
                }
            }.getOrDefault(emptyList())

        fun listToJson(list: List<Template>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}
