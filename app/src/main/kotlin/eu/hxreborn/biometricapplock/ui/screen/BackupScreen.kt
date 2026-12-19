@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package eu.hxreborn.biometricapplock.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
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
import androidx.compose.ui.unit.dp
import eu.hxreborn.biometricapplock.R
import eu.hxreborn.biometricapplock.prefs.BackupOptions
import eu.hxreborn.biometricapplock.prefs.Prefs
import eu.hxreborn.biometricapplock.prefs.SettingsBackup
import eu.hxreborn.biometricapplock.ui.component.BackButton
import eu.hxreborn.biometricapplock.ui.component.LockSwitch
import eu.hxreborn.biometricapplock.ui.component.SectionCard
import eu.hxreborn.biometricapplock.ui.component.SectionPosition
import eu.hxreborn.biometricapplock.ui.theme.Tokens
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var pendingImport by remember { mutableStateOf<String?>(null) }
    var importOptions by remember { mutableStateOf(BackupOptions()) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pickPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var pickTemplates by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectPackages by remember { mutableStateOf(false) }
    var selectTemplates by remember { mutableStateOf(false) }

    val saveLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(SettingsBackup.export(context).toByteArray())
                }
            }.onSuccess {
                Toast.makeText(context, R.string.backup_saved, Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, R.string.backup_save_failed, Toast.LENGTH_SHORT).show()
            }
        }

    val openLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val text =
                runCatching {
                    context.contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull() ?: return@rememberLauncherForActivityResult
            pendingImport = text
            importOptions = BackupOptions()
            pickPackages = parsePackageKeys(text)
            pickTemplates = parseTemplateIds(text)
            showImportDialog = true
        }

    if (showImportDialog && pendingImport != null) {
        ImportDialog(
            text = pendingImport ?: "",
            options = importOptions,
            onOptionsChange = { importOptions = it },
            packageCount = pickPackages.size,
            templateCount = pickTemplates.size,
            onEditPackages = { selectPackages = true },
            onEditTemplates = { selectTemplates = true },
            onDismiss = {
                showImportDialog = false
                pendingImport = null
            },
            onConfirm = { replaceAll ->
                val result =
                    runCatching {
                        SettingsBackup.import(
                            context,
                            pendingImport ?: "",
                            importOptions.copy(replaceAll = replaceAll),
                        )
                    }.getOrNull()
                showImportDialog = false
                pendingImport = null
                if (result != null) {
                    Toast.makeText(context, R.string.backup_restored, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, R.string.backup_restore_failed, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (selectPackages) {
        SelectionDialog(
            title = stringResource(R.string.backup_edit_packages),
            items = pickPackages,
            selected = importOptions.selectedPackages,
            onSelectionChange = { importOptions = importOptions.copy(selectedPackages = it) },
            onDismiss = { selectPackages = false },
        )
    }

    if (selectTemplates) {
        SelectionDialog(
            title = stringResource(R.string.backup_edit_templates),
            items = pickTemplates,
            selected = importOptions.selectedTemplates,
            onSelectionChange = { importOptions = importOptions.copy(selectedTemplates = it) },
            onDismiss = { selectTemplates = false },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumFlexibleTopAppBar(
                navigationIcon = { BackButton(onClick = onBack) },
                title = { Text(stringResource(R.string.settings_backup_title)) },
                actions = {
                    IconButton(onClick = { saveLauncher.launch("biometric-app-lock-backup.json") }) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = stringResource(R.string.backup_export),
                        )
                    }
                    IconButton(onClick = { openLauncher.launch(arrayOf("application/json")) }) {
                        Icon(
                            imageVector = Icons.Outlined.FileOpen,
                            contentDescription = stringResource(R.string.backup_import),
                        )
                    }
                },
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
            item {
                Text(
                    text = stringResource(R.string.backup_description),
                    modifier =
                        Modifier.padding(
                            horizontal = Tokens.SectionHorizontalMargin + Tokens.PreferenceRowHorizontalPadding,
                            vertical = Tokens.SpacingSm,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun parsePackageKeys(json: String): List<String> =
    runCatching {
        val root = JSONObject(json)
        Prefs.parseLockedPackages(root.optString("locked_packages", "")).toList()
    }.getOrDefault(emptyList())

private fun parseTemplateIds(json: String): List<String> =
    runCatching {
        val arr = JSONObject(json).optJSONArray("templates") ?: return@runCatching emptyList()
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotEmpty() }
        }
    }.getOrDefault(emptyList())

@Composable
private fun ImportDialog(
    text: String,
    options: BackupOptions,
    onOptionsChange: (BackupOptions) -> Unit,
    packageCount: Int,
    templateCount: Int,
    onEditPackages: () -> Unit,
    onEditTemplates: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (replaceAll: Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.SpacingSm)) {
                ToggleRow(
                    title = stringResource(R.string.backup_restore_settings),
                    checked = options.restoreSettings,
                    onCheckedChange = { onOptionsChange(options.copy(restoreSettings = it)) },
                )
                ToggleRow(
                    title = stringResource(R.string.backup_skip_missing),
                    checked = options.skipMissingPackages,
                    onCheckedChange = { onOptionsChange(options.copy(skipMissingPackages = it)) },
                )
                SectionRow(
                    title = stringResource(R.string.backup_app_configs, packageCount),
                    checked = options.importAppConfigs,
                    onCheckedChange = { onOptionsChange(options.copy(importAppConfigs = it)) },
                    onEdit = onEditPackages,
                )
                ToggleRow(
                    title = stringResource(R.string.backup_overwrite),
                    checked = options.overwriteAppConfigs,
                    onCheckedChange = { onOptionsChange(options.copy(overwriteAppConfigs = it)) },
                )
                SectionRow(
                    title = stringResource(R.string.backup_templates, templateCount),
                    checked = options.importTemplates,
                    onCheckedChange = { onOptionsChange(options.copy(importTemplates = it)) },
                    onEdit = onEditTemplates,
                )
                ToggleRow(
                    title = stringResource(R.string.backup_overwrite),
                    checked = options.overwriteTemplates,
                    onCheckedChange = { onOptionsChange(options.copy(overwriteTemplates = it)) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(true) }) {
                Text(stringResource(R.string.backup_replace))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
                TextButton(onClick = { onConfirm(false) }) {
                    Text(stringResource(R.string.backup_merge))
                }
            }
        },
    )
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        LockSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SectionRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    Column {
        ToggleRow(title = title, checked = checked, onCheckedChange = onCheckedChange)
        TextButton(onClick = onEdit) {
            Text(stringResource(R.string.backup_edit_list))
        }
    }
}

@Composable
private fun SelectionDialog(
    title: String,
    items: List<String>,
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var local by remember {
        mutableStateOf(
            selected.ifEmpty { items.toSet() },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.height(300.dp)) {
                items(items) { item ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    local = if (item in local) local - item else local + item
                                },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = item in local, onCheckedChange = null)
                        Text(text = item, modifier = Modifier.padding(start = Tokens.SpacingSm))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelectionChange(local)
                onDismiss()
            }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
