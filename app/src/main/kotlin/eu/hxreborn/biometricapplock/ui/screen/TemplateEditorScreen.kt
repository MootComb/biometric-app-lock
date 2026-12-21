@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package eu.hxreborn.biometricapplock.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import eu.hxreborn.biometricapplock.App
import eu.hxreborn.biometricapplock.R
import eu.hxreborn.biometricapplock.prefs.LockBehavior
import eu.hxreborn.biometricapplock.prefs.SecretType
import eu.hxreborn.biometricapplock.prefs.Template
import eu.hxreborn.biometricapplock.prefs.UnlockMode
import eu.hxreborn.biometricapplock.ui.component.BackButton
import eu.hxreborn.biometricapplock.ui.component.ChoiceButtonGroup
import eu.hxreborn.biometricapplock.ui.component.SectionCard
import eu.hxreborn.biometricapplock.ui.component.SectionPosition
import eu.hxreborn.biometricapplock.ui.screen.settings.PreferenceRow
import eu.hxreborn.biometricapplock.ui.screen.settings.SettingsSectionHeader
import eu.hxreborn.biometricapplock.ui.screen.settings.SwitchPreferenceRow
import eu.hxreborn.biometricapplock.ui.theme.Tokens
import eu.hxreborn.biometricapplock.util.SecretHasher

@Composable
fun TemplateEditorScreen(
    templateId: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val app = App.from(context)
    val existing = app.templateRepository.byId(templateId)
    var template by remember(templateId) { mutableStateOf(existing ?: Template(id = templateId)) }
    var showRelockDialog by rememberSaveable { mutableStateOf(false) }
    var showSecretDialog by rememberSaveable { mutableStateOf(false) }
    var newSsid by rememberSaveable { mutableStateOf("") }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    if (existing == null) {
        onBack()
        return
    }

    fun update(updated: Template) {
        template = updated
        app.templateRepository.save(updated)
    }

    if (showSecretDialog) {
        val minLength = if (template.secretType == SecretType.PIN) template.pinLength else 4
        val maxLength = if (template.secretType == SecretType.PIN) template.pinLength else 64
        Dialog(onDismissRequest = { showSecretDialog = false }) {
            SecretSetupDialog(
                secretType = template.secretType,
                minLength = minLength,
                maxLength = maxLength,
                patternSize = template.patternSize,
                onConfirm = { secret ->
                    val salt = SecretHasher.randomSalt()
                    val hash = SecretHasher.hash(secret, salt)
                    update(template.copy(secretHash = hash, secretSalt = salt))
                    showSecretDialog = false
                },
                onDismiss = { showSecretDialog = false },
            )
        }
    }

    if (showRelockDialog) {
        RelockDelayDialog(
            currentSeconds = template.relockDelaySeconds,
            onSelect = { seconds ->
                update(template.copy(relockDelaySeconds = seconds))
                showRelockDialog = false
            },
            onDismiss = { showRelockDialog = false },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumFlexibleTopAppBar(
                navigationIcon = { BackButton(onClick = onBack) },
                title = { Text(stringResource(R.string.templates_edit_title)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + Tokens.SpacingSm,
                    bottom = contentPadding.calculateBottomPadding() + Tokens.SpacingLg,
                ),
        ) {
            item { SettingsSectionHeader(title = stringResource(R.string.templates_section_general)) }
            item {
                SectionCard {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    Tokens.PreferenceRowHorizontalPadding,
                                    Tokens.PreferenceRowVerticalPadding,
                                ),
                    ) {
                        Text(
                            text = stringResource(R.string.templates_name_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = template.name,
                            onValueChange = { update(template.copy(name = it)) },
                            modifier = Modifier.fillMaxWidth().padding(top = Tokens.SpacingSm),
                            singleLine = true,
                        )
                    }
                }
            }

            item { SettingsSectionHeader(title = stringResource(R.string.settings_lock)) }
            item {
                PreferenceRow(
                    icon = Icons.Outlined.Timer,
                    title = stringResource(R.string.app_detail_relock_delay_title),
                    summary = relockDelaySummary(template.relockDelaySeconds),
                    position = SectionPosition.Top,
                    onClick = { showRelockDialog = true },
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Screenshot,
                    title = stringResource(R.string.settings_relock_screen_off_title),
                    summary = stringResource(R.string.settings_relock_screen_off_summary),
                    checked = template.relockOnScreenOff,
                    onCheckedChange = { update(template.copy(relockOnScreenOff = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.settings_relock_task_removed_title),
                    summary = stringResource(R.string.settings_relock_task_removed_summary),
                    checked = template.relockOnTaskRemoved,
                    onCheckedChange = { update(template.copy(relockOnTaskRemoved = it)) },
                    position = SectionPosition.Bottom,
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.templates_section_behavior)) }
            item {
                SectionCard(position = SectionPosition.Top) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    Tokens.PreferenceRowHorizontalPadding,
                                    Tokens.PreferenceRowVerticalPadding,
                                ),
                    ) {
                        Text(
                            text = stringResource(R.string.templates_lock_behavior_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ChoiceButtonGroup(
                            options = LockBehavior.entries,
                            selected = template.lockBehavior,
                            onSelect = { update(template.copy(lockBehavior = it)) },
                            label = { lockBehaviorLabel(it) },
                        )
                    }
                }
            }
            item {
                SectionCard(position = SectionPosition.Middle) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    Tokens.PreferenceRowHorizontalPadding,
                                    Tokens.PreferenceRowVerticalPadding,
                                ),
                    ) {
                        Text(
                            text = stringResource(R.string.templates_unlock_score_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ChoiceButtonGroup(
                            options = listOf(0, 1, 2, 3),
                            selected = template.unlockScore,
                            onSelect = { update(template.copy(unlockScore = it)) },
                            label = { it.toString() },
                        )
                    }
                }
            }

            item { SettingsSectionHeader(title = stringResource(R.string.settings_protection)) }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Screenshot,
                    title = stringResource(R.string.settings_block_screenshots_title),
                    summary = stringResource(R.string.settings_block_screenshots_summary),
                    checked = template.blockScreenshots,
                    onCheckedChange = { update(template.copy(blockScreenshots = it)) },
                    position = SectionPosition.Top,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.NotificationsOff,
                    title = stringResource(R.string.settings_hide_notification_content_title),
                    summary = stringResource(R.string.settings_hide_notification_content_summary),
                    checked = template.hideNotificationContent,
                    onCheckedChange = { update(template.copy(hideNotificationContent = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Delete,
                    title = stringResource(R.string.templates_protect_uninstall),
                    summary = stringResource(R.string.templates_protect_uninstall_summary),
                    checked = template.protectUninstall,
                    onCheckedChange = { update(template.copy(protectUninstall = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = stringResource(R.string.templates_protect_clear_data),
                    summary = stringResource(R.string.templates_protect_clear_data_summary),
                    checked = template.protectClearData,
                    onCheckedChange = { update(template.copy(protectClearData = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.templates_protect_force_stop),
                    summary = stringResource(R.string.templates_protect_force_stop_summary),
                    checked = template.protectForceStop,
                    onCheckedChange = { update(template.copy(protectForceStop = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.templates_protect_hide),
                    summary = stringResource(R.string.templates_protect_hide_summary),
                    checked = template.protectHide,
                    onCheckedChange = { update(template.copy(protectHide = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.templates_protect_hide_launcher),
                    summary = stringResource(R.string.templates_protect_hide_launcher_summary),
                    checked = template.protectHideLauncher,
                    onCheckedChange = { update(template.copy(protectHideLauncher = it)) },
                    position = SectionPosition.Bottom,
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.unlock_section)) }
            item {
                SectionCard(position = SectionPosition.Top) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    Tokens.PreferenceRowHorizontalPadding,
                                    Tokens.PreferenceRowVerticalPadding,
                                ),
                    ) {
                        Text(
                            text = stringResource(R.string.templates_unlock_mode_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ChoiceButtonGroup(
                            options = UnlockMode.entries,
                            selected = template.unlockMode,
                            onSelect = { update(template.copy(unlockMode = it)) },
                            label = { unlockModeLabel(it) },
                        )
                    }
                }
            }
            if (template.unlockMode != UnlockMode.SYSTEM) {
                item {
                    SectionCard(position = SectionPosition.Middle) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        Tokens.PreferenceRowHorizontalPadding,
                                        Tokens.PreferenceRowVerticalPadding,
                                    ),
                        ) {
                            Text(
                                text = stringResource(R.string.templates_secret_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            ChoiceButtonGroup(
                                options = SecretType.entries,
                                selected = template.secretType,
                                onSelect = { newType ->
                                    val reset =
                                        if (newType != template.secretType) {
                                            template.copy(
                                                secretType = newType,
                                                secretHash = null,
                                                secretSalt = null,
                                            )
                                        } else {
                                            template.copy(secretType = newType)
                                        }
                                    update(reset)
                                },
                                label = { secretTypeLabel(it) },
                            )
                            if (template.secretType != SecretType.SYSTEM) {
                                Spacer(Modifier.height(Tokens.SpacingSm))
                                Text(
                                    text =
                                        if (template.secretHash != null) {
                                            stringResource(R.string.templates_secret_set)
                                        } else {
                                            stringResource(R.string.templates_secret_not_set)
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(Tokens.SpacingSm))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Tokens.SpacingSm),
                                ) {
                                    TextButton(onClick = { showSecretDialog = true }) {
                                        Text(
                                            stringResource(
                                                if (template.secretHash != null) {
                                                    R.string.templates_secret_change
                                                } else {
                                                    R.string.templates_secret_set_action
                                                },
                                            ),
                                        )
                                    }
                                    if (template.secretHash != null) {
                                        TextButton(
                                            onClick = {
                                                update(
                                                    template.copy(
                                                        secretHash = null,
                                                        secretSalt = null,
                                                    ),
                                                )
                                            },
                                        ) {
                                            Text(stringResource(R.string.templates_secret_clear))
                                        }
                                    }
                                }
                            }
                            if (template.secretType == SecretType.PIN) {
                                Spacer(Modifier.height(Tokens.SpacingSm))
                                Text(
                                    text = stringResource(R.string.templates_pin_length_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                ChoiceButtonGroup(
                                    options = listOf(4, 6, 8, 12),
                                    selected = template.pinLength,
                                    onSelect = { update(template.copy(pinLength = it)) },
                                    label = { it.toString() },
                                )
                            }
                            if (template.secretType == SecretType.PATTERN) {
                                Spacer(Modifier.height(Tokens.SpacingSm))
                                Text(
                                    text = stringResource(R.string.templates_pattern_size_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                ChoiceButtonGroup(
                                    options = listOf(3, 4, 5, 6),
                                    selected = template.patternSize,
                                    onSelect = { update(template.copy(patternSize = it)) },
                                    label = { "$it" + "x" + "$it" },
                                )
                            }
                        }
                    }
                }
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Dialpad,
                    title = stringResource(R.string.settings_unlock_confirmation_title),
                    summary = stringResource(R.string.settings_unlock_confirmation_summary),
                    checked = template.requireConfirmation,
                    onCheckedChange = { update(template.copy(requireConfirmation = it)) },
                    position = SectionPosition.Middle,
                )
            }
            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Bolt,
                    title = stringResource(R.string.settings_opaque_unlock_prompt_title),
                    summary = stringResource(R.string.settings_opaque_unlock_prompt_summary),
                    checked = template.opaquePrompt,
                    onCheckedChange = { update(template.copy(opaquePrompt = it)) },
                    position = SectionPosition.Bottom,
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.templates_section_wifi)) }
            item {
                SectionCard {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    Tokens.PreferenceRowHorizontalPadding,
                                    Tokens.PreferenceRowVerticalPadding,
                                ),
                        verticalArrangement = Arrangement.spacedBy(Tokens.SpacingSm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newSsid,
                                onValueChange = { newSsid = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Wifi,
                                        contentDescription = null,
                                    )
                                },
                            )
                            TextButton(
                                onClick = {
                                    val ssid = newSsid.trim()
                                    if (ssid.isNotEmpty() && ssid !in template.wifiSsids) {
                                        update(template.copy(wifiSsids = template.wifiSsids + ssid))
                                        newSsid = ""
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.templates_wifi_add))
                            }
                        }
                        template.wifiSsids.forEach { ssid ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ssid,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                IconButton(
                                    onClick = {
                                        update(
                                            template.copy(
                                                wifiSsids = template.wifiSsids - ssid,
                                            ),
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Timer,
                                        contentDescription = stringResource(R.string.templates_wifi_remove),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun secretTypeLabel(type: SecretType): String =
    stringResource(
        when (type) {
            SecretType.SYSTEM -> R.string.templates_secret_system
            SecretType.PIN -> R.string.templates_secret_pin
            SecretType.PASSWORD -> R.string.templates_secret_password
            SecretType.PATTERN -> R.string.templates_secret_pattern
        },
    )

@Composable
private fun lockBehaviorLabel(behavior: LockBehavior): String =
    stringResource(
        when (behavior) {
            LockBehavior.ONLY_THIS -> R.string.templates_behavior_only_this
            LockBehavior.SAME_TEMPLATE -> R.string.templates_behavior_same_template
            LockBehavior.ALL -> R.string.templates_behavior_all
        },
    )

@Composable
private fun unlockModeLabel(mode: UnlockMode): String =
    stringResource(
        when (mode) {
            UnlockMode.SYSTEM -> R.string.unlock_method_system
            UnlockMode.CUSTOM -> R.string.unlock_method_custom
            UnlockMode.BOTH -> R.string.unlock_method_both
        },
    )
