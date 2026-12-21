@file:Suppress("AssignedValueIsNeverRead")
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package eu.hxreborn.biometricapplock.ui.screen

import android.content.Context
import android.content.pm.LauncherApps
import android.hardware.biometrics.BiometricManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.hxreborn.biometricapplock.App
import eu.hxreborn.biometricapplock.R
import eu.hxreborn.biometricapplock.prefs.AppOverrides
import eu.hxreborn.biometricapplock.prefs.Prefs
import eu.hxreborn.biometricapplock.ui.component.BackButton
import eu.hxreborn.biometricapplock.ui.component.SectionPosition
import eu.hxreborn.biometricapplock.ui.screen.settings.Chevron
import eu.hxreborn.biometricapplock.ui.screen.settings.ChoicePreferenceRow
import eu.hxreborn.biometricapplock.ui.screen.settings.PreferenceRow
import eu.hxreborn.biometricapplock.ui.screen.settings.SettingsSectionHeader
import eu.hxreborn.biometricapplock.ui.screen.settings.SwitchPreferenceRow
import eu.hxreborn.biometricapplock.ui.theme.Tokens
import eu.hxreborn.biometricapplock.ui.util.openAppInfo
import eu.hxreborn.biometricapplock.ui.util.rememberAppIcon
import eu.hxreborn.biometricapplock.util.METHOD_BIOMETRIC
import eu.hxreborn.biometricapplock.util.METHOD_CREDENTIAL
import eu.hxreborn.biometricapplock.util.biometricChoice
import eu.hxreborn.biometricapplock.util.getUserHandle
import eu.hxreborn.biometricapplock.util.methodAuthenticators
import eu.hxreborn.biometricapplock.util.normalizeMethods
import eu.hxreborn.biometricapplock.util.withBiometricChoice
import eu.hxreborn.biometricapplock.util.withCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppDetailScreen(
    packageKey: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    onNavigateToActivities: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = App.from(context)

    val packageName = remember(packageKey) { packageKey.substringBeforeLast(':') }
    val userId = remember(packageKey) { packageKey.substringAfterLast(':').toIntOrNull() ?: 0 }

    val appName by produceState(initialValue = packageName, key1 = packageKey) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                    val userHandle = getUserHandle(userId)
                    val info = launcherApps.getActivityList(packageName, userHandle).firstOrNull()
                    val pm = context.packageManager
                    info?.label?.toString() ?: pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString()
                }.getOrDefault(packageName)
            }
    }

    val icon = rememberAppIcon(packageName, userId)

    val versionName by produceState<String?>(initialValue = null, key1 = packageKey) {
        value =
            withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
            }
    }

    val overrides by app.appOverridesRepository.observe(packageKey).collectAsStateWithLifecycle(initialValue = AppOverrides(null, null))

    val hasOverrides =
        overrides.relockDelaySeconds != null ||
            overrides.blockScreenshots != null ||
            overrides.templateId != null
    val templates by app.templateRepository.templates.collectAsStateWithLifecycle()
    val defaultTemplateId by app.templateRepository.defaultId.collectAsStateWithLifecycle()
    var showTemplateDialog by rememberSaveable { mutableStateOf(false) }

    val bm = remember { context.getSystemService(BiometricManager::class.java) }
    val defaultMethods = remember { normalizeMethods(app.prefsRepository.read(Prefs.UNLOCK_METHODS)) }
    val methods = overrides.authMethods ?: defaultMethods
    val credentialAvailable = remember { bm.canAuthenticate(methodAuthenticators(METHOD_CREDENTIAL)) == BiometricManager.BIOMETRIC_SUCCESS }
    val credentialToggleable = credentialAvailable && methods and METHOD_BIOMETRIC != 0

    var showRelockDialog by rememberSaveable { mutableStateOf(false) }

    if (showTemplateDialog) {
        val defaultName =
            templates.firstOrNull { it.id == defaultTemplateId }?.name
                ?: stringResource(R.string.app_detail_template_default)
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text(stringResource(R.string.app_detail_template_dialog_title)) },
            text = {
                Column {
                    TemplateChoiceRow(
                        name = defaultName,
                        selected = overrides.templateId == null,
                        onClick = {
                            app.appOverridesRepository.setTemplateId(packageKey, null)
                            showTemplateDialog = false
                        },
                    )
                    templates.forEach { template ->
                        TemplateChoiceRow(
                            name = template.name,
                            selected = overrides.templateId == template.id,
                            onClick = {
                                app.appOverridesRepository.setTemplateId(packageKey, template.id)
                                showTemplateDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplateDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showRelockDialog) {
        RelockDelayDialog(
            currentSeconds = overrides.relockDelaySeconds ?: 0,
            onSelect = { seconds ->
                app.appOverridesRepository.setRelockDelaySeconds(packageKey, seconds)
                showRelockDialog = false
            },
            onDismiss = { showRelockDialog = false },
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumFlexibleTopAppBar(
                navigationIcon = { BackButton(onClick = onBack) },
                title = { Text(stringResource(R.string.app_detail_title)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding() + Tokens.SpacingLg,
                ),
        ) {
            item {
                AppHeaderCard(
                    appName = appName,
                    packageName = if (userId == 0) packageName else "$packageName (${stringResource(R.string.apps_user_id, userId)})",
                    versionName = versionName,
                    icon = icon,
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.unlock_section)) }

            item {
                val choice = overrides.authMethods?.let(::biometricChoice)
                ChoicePreferenceRow(
                    icon = Icons.Outlined.Fingerprint,
                    title = stringResource(R.string.unlock_biometrics_title),
                    summary =
                        if (choice == null) {
                            stringResource(
                                R.string.unlock_biometrics_default_resolved,
                                biometricChoiceLabel(biometricChoice(defaultMethods)),
                            )
                        } else {
                            biometricChoiceSummary(choice)
                        },
                    options = listOf(null) + biometricChoices,
                    selected = choice,
                    onSelect = { app.appOverridesRepository.setAuthMethods(packageKey, it?.let { c -> withBiometricChoice(methods, c) }) },
                    label = { biometricChoiceLabel(it) },
                    position = SectionPosition.Top,
                )
            }

            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Dialpad,
                    title = stringResource(R.string.unlock_screen_lock_title),
                    summary =
                        stringResource(
                            if (credentialAvailable) R.string.unlock_screen_lock_summary else R.string.unlock_screen_lock_unset,
                        ),
                    checked = methods and METHOD_CREDENTIAL != 0,
                    onCheckedChange = { app.appOverridesRepository.setAuthMethods(packageKey, withCredential(methods, it)) },
                    position = SectionPosition.Bottom,
                    switchEnabled = credentialToggleable,
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.settings_lock)) }

            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.app_detail_override_title),
                    summary = stringResource(R.string.app_detail_override_summary),
                    checked = hasOverrides,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            app.appOverridesRepository.setRelockDelaySeconds(packageKey, 0)
                        } else {
                            app.appOverridesRepository.reset(packageKey)
                        }
                    },
                    position = SectionPosition.Top,
                )
            }

            item {
                PreferenceRow(
                    icon = Icons.Outlined.Timer,
                    title = stringResource(R.string.app_detail_relock_delay_title),
                    summary = relockDelaySummary(overrides.relockDelaySeconds ?: 0),
                    position = SectionPosition.Middle,
                    enabled = hasOverrides,
                    onClick = { showRelockDialog = true },
                )
            }

            item {
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Screenshot,
                    title = stringResource(R.string.app_detail_block_screenshots_title),
                    summary = stringResource(R.string.app_detail_block_screenshots_summary),
                    checked = overrides.blockScreenshots == true,
                    onCheckedChange = { app.appOverridesRepository.setBlockScreenshots(packageKey, it) },
                    position = SectionPosition.Middle,
                    enabled = hasOverrides,
                )
            }

            item {
                val templateName =
                    overrides.templateId?.let { id -> templates.firstOrNull { it.id == id }?.name }
                PreferenceRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.app_detail_template_title),
                    summary = templateName ?: stringResource(R.string.app_detail_template_default),
                    position = SectionPosition.Middle,
                    onClick = { showTemplateDialog = true },
                )
            }

            item {
                val templateProtectHide =
                    overrides.templateId
                        ?.let { id -> templates.firstOrNull { it.id == id }?.protectHide }
                        ?: templates.firstOrNull { it.id == defaultTemplateId }?.protectHide
                        ?: false
                SwitchPreferenceRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.app_detail_hide_title),
                    summary = stringResource(R.string.app_detail_hide_summary),
                    checked = overrides.protectHide ?: templateProtectHide,
                    onCheckedChange = { app.appOverridesRepository.setProtectHide(packageKey, it) },
                    position = SectionPosition.Middle,
                )
            }

            item {
                val templateProtectHideLauncher =
                    overrides.templateId
                        ?.let { id -> templates.firstOrNull { it.id == id }?.protectHideLauncher }
                        ?: templates.firstOrNull { it.id == defaultTemplateId }?.protectHideLauncher
                        ?: false
                SwitchPreferenceRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.app_detail_hide_launcher_title),
                    summary = stringResource(R.string.app_detail_hide_launcher_summary),
                    checked = overrides.protectHideLauncher ?: templateProtectHideLauncher,
                    onCheckedChange = {
                        app.appOverridesRepository.setProtectHideLauncher(packageKey, it)
                    },
                    position = SectionPosition.Middle,
                )
            }

            item {
                val templateProtectClearData =
                    overrides.templateId
                        ?.let { id -> templates.firstOrNull { it.id == id }?.protectClearData }
                        ?: templates.firstOrNull { it.id == defaultTemplateId }?.protectClearData
                        ?: false
                SwitchPreferenceRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = stringResource(R.string.app_detail_protect_clear_data_title),
                    summary = stringResource(R.string.app_detail_protect_clear_data_summary),
                    checked = overrides.protectClearData ?: templateProtectClearData,
                    onCheckedChange = {
                        app.appOverridesRepository.setProtectClearData(packageKey, it)
                    },
                    position = SectionPosition.Middle,
                )
            }

            item {
                val templateProtectForceStop =
                    overrides.templateId
                        ?.let { id -> templates.firstOrNull { it.id == id }?.protectForceStop }
                        ?: templates.firstOrNull { it.id == defaultTemplateId }?.protectForceStop
                        ?: false
                SwitchPreferenceRow(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.app_detail_protect_force_stop_title),
                    summary = stringResource(R.string.app_detail_protect_force_stop_summary),
                    checked = overrides.protectForceStop ?: templateProtectForceStop,
                    onCheckedChange = {
                        app.appOverridesRepository.setProtectForceStop(packageKey, it)
                    },
                    position = SectionPosition.Middle,
                )
            }

            item {
                PreferenceRow(
                    icon = Icons.Outlined.Apps,
                    title = stringResource(R.string.app_detail_activities_section),
                    summary =
                        when {
                            overrides.listedActivities.isEmpty() -> {
                                stringResource(
                                    if (overrides.lockListedActivities) {
                                        R.string.app_detail_locked_row_empty
                                    } else {
                                        R.string.app_detail_allowed_row_empty
                                    },
                                )
                            }

                            overrides.lockListedActivities -> {
                                stringResource(
                                    R.string.app_detail_locked_count,
                                    overrides.listedActivities.size,
                                )
                            }

                            else -> {
                                stringResource(
                                    R.string.app_detail_allowed_count,
                                    overrides.listedActivities.size,
                                )
                            }
                        },
                    position = SectionPosition.Bottom,
                    onClick = { onNavigateToActivities(packageKey) },
                    trailing = { Chevron() },
                )
            }

            item { SettingsSectionHeader(title = stringResource(R.string.app_detail_section_advanced)) }

            item {
                PreferenceRow(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    title = stringResource(R.string.app_detail_open_app_info_title),
                    summary = stringResource(R.string.app_detail_open_app_info_summary),
                    onClick = { openAppInfo(context, packageName) },
                )
            }
        }
    }
}

@Composable
private fun AppHeaderCard(
    appName: String,
    packageName: String,
    versionName: String?,
    icon: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier.fillMaxWidth().padding(
                horizontal = Tokens.DetailHeaderCardPadding,
                vertical = Tokens.DetailHeaderCardPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DetailAppIcon(icon = icon, modifier = Modifier.size(Tokens.DetailHeaderIconSize))
        Spacer(Modifier.width(Tokens.DetailHeaderIconTextSpacing))
        Column {
            Text(appName, style = MaterialTheme.typography.titleMedium)
            Text(
                text = packageName,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (versionName != null) {
                Text(
                    text = versionName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailAppIcon(
    icon: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Tokens.AppIconCornerRadius),
        color = if (icon != null) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (icon != null) {
            Image(icon, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(modifier = Modifier.size(Tokens.LoadingIndicatorSize))
            }
        }
    }
}

@Composable
private fun TemplateChoiceRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = Tokens.SpacingSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (selected) {
            Text(
                text = stringResource(R.string.app_detail_template_selected),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
