package eu.hxreborn.biometricapplock.prefs

import eu.hxreborn.biometricapplock.util.METHODS_DEFAULT
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class LockBehavior { ONLY_THIS, SAME_TEMPLATE, ALL }

enum class SecretType { NONE, PIN, PASSWORD, PATTERN }

enum class UnlockMode { BOTH, SECRET_ONLY, BIOMETRIC_ONLY }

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
    val lockBehavior: LockBehavior = LockBehavior.ONLY_THIS,
    val wifiSsids: List<String> = emptyList(),
    val unlockMode: UnlockMode = UnlockMode.BIOMETRIC_ONLY,
    val secretType: SecretType = SecretType.NONE,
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
            put("lockBehavior", lockBehavior.name)
            put("wifiSsids", JSONArray(wifiSsids))
            put("unlockMode", unlockMode.name)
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
                lockBehavior =
                    runCatching { LockBehavior.valueOf(obj.optString("lockBehavior", "ONLY_THIS")) }
                        .getOrDefault(LockBehavior.ONLY_THIS),
                wifiSsids = ssids,
                unlockMode =
                    runCatching {
                        val raw =
                            obj.optString(
                                "unlockMode",
                                obj.optString("secretMode", "BIOMETRIC_ONLY"),
                            )
                        when (raw) {
                            "SYSTEM" -> UnlockMode.BIOMETRIC_ONLY
                            "CUSTOM" -> UnlockMode.SECRET_ONLY
                            else -> UnlockMode.valueOf(raw)
                        }
                    }.getOrDefault(UnlockMode.BIOMETRIC_ONLY),
                secretType =
                    runCatching { SecretType.valueOf(obj.optString("secretType", "NONE")) }
                        .getOrDefault(SecretType.NONE),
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
