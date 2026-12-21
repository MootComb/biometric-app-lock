package eu.hxreborn.biometricapplock.prefs

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow

class TemplateRepository(
    private val local: SharedPreferences,
) {
    private val _templates = MutableStateFlow(load())
    val templates: StateFlow<List<Template>> = _templates.asStateFlow()

    private val _defaultId = MutableStateFlow(Prefs.DEFAULT_TEMPLATE_ID.read(local))
    val defaultId: StateFlow<String> = _defaultId.asStateFlow()

    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Prefs.TEMPLATES.key) _templates.value = load()
            if (key == Prefs.DEFAULT_TEMPLATE_ID.key) {
                _defaultId.value = Prefs.DEFAULT_TEMPLATE_ID.read(local)
            }
        }

    init {
        local.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun load(): List<Template> = Template.listFromJson(Prefs.TEMPLATES.read(local))

    fun defaultTemplate(): Template =
        _templates.value.firstOrNull { it.id == _defaultId.value } ?: Template()

    fun byId(id: String): Template? = _templates.value.firstOrNull { it.id == id }

    fun save(template: Template) {
        val current = _templates.value.toMutableList()
        val index = current.indexOfFirst { it.id == template.id }
        if (index >= 0) current[index] = template else current += template
        _templates.value = current
        local.edit { Prefs.TEMPLATES.write(this, Template.listToJson(current)) }
        if (_defaultId.value.isEmpty()) {
            setDefault(template.id)
        }
    }

    fun delete(id: String) {
        if (id == _defaultId.value) return
        val current = _templates.value.filterNot { it.id == id }
        _templates.value = current
        local.edit { Prefs.TEMPLATES.write(this, Template.listToJson(current)) }
    }

    fun setDefault(id: String) {
        if (_templates.value.none { it.id == id }) return
        _defaultId.value = id
        local.edit { Prefs.DEFAULT_TEMPLATE_ID.write(this, id) }
    }

    fun observe(pkg: String): Flow<String?> =
        callbackFlow {
            val key = "app_override:$pkg:template_id"
            trySend(local.getString(key, null))
            val l =
                SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                    if (changed == key) trySend(local.getString(key, null))
                }
            local.registerOnSharedPreferenceChangeListener(l)
            awaitClose { local.unregisterOnSharedPreferenceChangeListener(l) }
        }

    fun close() {
        local.unregisterOnSharedPreferenceChangeListener(listener)
    }
}
