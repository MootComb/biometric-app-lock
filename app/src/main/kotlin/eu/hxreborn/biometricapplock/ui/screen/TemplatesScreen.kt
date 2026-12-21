@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package eu.hxreborn.biometricapplock.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.hxreborn.biometricapplock.App
import eu.hxreborn.biometricapplock.R
import eu.hxreborn.biometricapplock.ui.component.BackButton
import eu.hxreborn.biometricapplock.ui.component.SectionPosition
import eu.hxreborn.biometricapplock.ui.screen.settings.PreferenceRow
import eu.hxreborn.biometricapplock.ui.screen.settings.SettingsSectionHeader
import eu.hxreborn.biometricapplock.ui.theme.Tokens
import java.util.UUID

@Composable
fun TemplatesScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val app = App.from(context)
    val templates by app.templateRepository.templates.collectAsStateWithLifecycle()
    val defaultId by app.templateRepository.defaultId.collectAsStateWithLifecycle()
    val newName = stringResource(R.string.templates_new_name)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumFlexibleTopAppBar(
                navigationIcon = { BackButton(onClick = onBack) },
                title = { Text(stringResource(R.string.settings_templates_title)) },
                actions = {
                    IconButton(
                        onClick = {
                            val created =
                                app.templateRepository
                                    .defaultTemplate()
                                    .copy(
                                        id = UUID.randomUUID().toString(),
                                        name = newName,
                                    )
                            app.templateRepository.save(created)
                            onEdit(created.id)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.templates_add),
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
            item { SettingsSectionHeader(title = stringResource(R.string.settings_templates_title)) }
            items(templates, key = { it.id }) { template ->
                val index = templates.indexOf(template)
                val position =
                    when {
                        templates.size == 1 -> SectionPosition.Single
                        index == 0 -> SectionPosition.Top
                        index == templates.lastIndex -> SectionPosition.Bottom
                        else -> SectionPosition.Middle
                    }
                PreferenceRow(
                    icon = Icons.Outlined.Edit,
                    title = template.name,
                    summary =
                        if (template.id == defaultId) {
                            stringResource(R.string.templates_default_badge)
                        } else {
                            null
                        },
                    position = position,
                    onClick = { onEdit(template.id) },
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.SpacingXs)) {
                            if (template.id != defaultId) {
                                IconButton(
                                    onClick = { app.templateRepository.setDefault(template.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = stringResource(R.string.templates_set_default),
                                    )
                                }
                            }
                            if (template.id != defaultId) {
                                IconButton(
                                    onClick = { app.templateRepository.delete(template.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = stringResource(R.string.templates_delete),
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}
