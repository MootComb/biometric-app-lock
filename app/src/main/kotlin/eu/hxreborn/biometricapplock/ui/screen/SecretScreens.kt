@file:OptIn(ExperimentalMaterial3Api::class)

package eu.hxreborn.biometricapplock.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import eu.hxreborn.biometricapplock.R
import eu.hxreborn.biometricapplock.prefs.SecretType
import eu.hxreborn.biometricapplock.prefs.Template
import eu.hxreborn.biometricapplock.util.SecretHasher

@Composable
fun SecretPrompt(
    template: Template,
    onSuccess: () -> Unit,
    onCancel: () -> Unit,
) {
    when (template.secretType) {
        SecretType.PIN -> {
            PinScreen(
                pinLength = template.pinLength,
                onSuccess = { input ->
                    if (verifySecret(template, input)) {
                        onSuccess()
                        true
                    } else {
                        false
                    }
                },
                onCancel = onCancel,
            )
        }

        SecretType.PASSWORD -> {
            PasswordScreen(
                minLength = 4,
                maxLength = 64,
                onSuccess = { input ->
                    if (verifySecret(template, input)) {
                        onSuccess()
                        true
                    } else {
                        false
                    }
                },
                onCancel = onCancel,
            )
        }

        SecretType.PATTERN -> {
            PatternScreen(
                gridSize = template.patternSize,
                minPoints = 4,
                onSuccess = { input ->
                    if (verifySecret(template, input)) {
                        onSuccess()
                        true
                    } else {
                        false
                    }
                },
                onCancel = onCancel,
            )
        }

        SecretType.NONE -> {
            onSuccess()
        }
    }
}

private fun verifySecret(
    template: Template,
    input: String,
): Boolean {
    val hash = template.secretHash ?: return false
    val salt = template.secretSalt ?: return false
    return SecretHasher.verify(input, hash, salt)
}

@Composable
fun PinScreen(
    pinLength: Int,
    onSuccess: (String) -> Boolean,
    onCancel: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.secret_pin_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(pinLength) { index ->
                val filled = index < input.length
                Box(
                    modifier =
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                if (error) {
                                    MaterialTheme.colorScheme.error
                                } else if (filled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(Modifier.size(64.dp))
                    } else {
                        TextButton(
                            onClick = {
                                error = false
                                if (key == "⌫") {
                                    input = input.dropLast(1)
                                } else if (input.length < pinLength) {
                                    input += key
                                    if (input.length == pinLength) {
                                        if (onSuccess(input)) {
                                            input = ""
                                        } else {
                                            error = true
                                            input = ""
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.size(64.dp),
                        ) {
                            if (key == "⌫") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = null,
                                )
                            } else {
                                Text(key, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onCancel) {
            Text(stringResource(android.R.string.cancel))
        }
    }
}

@Composable
fun PasswordScreen(
    minLength: Int,
    maxLength: Int,
    onSuccess: (String) -> Boolean,
    onCancel: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.secret_password_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                error = false
                if (it.length <= maxLength) input = it
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = error,
            visualTransformation =
                if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null,
                    )
                }
            },
            supportingText = {
                if (error) {
                    Text(
                        text = stringResource(R.string.secret_wrong),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (input.length >= minLength) {
                    if (onSuccess(input)) {
                        input = ""
                    } else {
                        error = true
                        input = ""
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = input.length >= minLength,
        ) {
            Text(stringResource(android.R.string.ok))
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onCancel) {
            Text(stringResource(android.R.string.cancel))
        }
    }
}

@Composable
fun PatternScreen(
    gridSize: Int,
    minPoints: Int,
    onSuccess: (String) -> Boolean,
    onCancel: () -> Unit,
) {
    var selected by remember { mutableStateOf(listOf<Int>()) }
    var error by remember { mutableStateOf(false) }
    val cellSize = 56.dp
    val gap = 12.dp

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.secret_pattern_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(16.dp)
                    .pointerInput(gridSize, minPoints) {
                        val cellPx = cellSize.toPx()
                        val gapPx = gap.toPx()
                        detectDragGestures(
                            onDragStart = { offset ->
                                error = false
                                selected = emptyList()
                                val idx = pointAt(offset, gridSize, cellPx, gapPx)
                                if (idx != null) selected = listOf(idx)
                            },
                            onDrag = { change, _ ->
                                val idx = pointAt(change.position, gridSize, cellPx, gapPx)
                                if (idx != null && idx !in selected) {
                                    selected = selected + idx
                                }
                            },
                            onDragEnd = {
                                if (selected.size >= minPoints) {
                                    val code = selected.joinToString("-")
                                    if (onSuccess(code)) {
                                        selected = emptyList()
                                    } else {
                                        error = true
                                        selected = emptyList()
                                    }
                                } else {
                                    selected = emptyList()
                                }
                            },
                            onDragCancel = {
                                selected = emptyList()
                            },
                        )
                    },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                repeat(gridSize) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(gridSize) { col ->
                            val idx = row * gridSize + col
                            val isSelected = idx in selected
                            Box(
                                modifier =
                                    Modifier
                                        .size(cellSize)
                                        .clip(CircleShape)
                                        .background(
                                            if (error) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                        ),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (error) {
            Text(
                text = stringResource(R.string.secret_wrong),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onCancel) {
            Text(stringResource(android.R.string.cancel))
        }
    }
}

private fun pointAt(
    offset: Offset,
    gridSize: Int,
    cell: Float,
    spacing: Float,
): Int? {
    val total = cell * gridSize + spacing * (gridSize - 1)
    if (offset.x < 0 || offset.y < 0 || offset.x > total || offset.y > total) return null
    val col = (offset.x / (cell + spacing)).toInt().coerceIn(0, gridSize - 1)
    val row = (offset.y / (cell + spacing)).toInt().coerceIn(0, gridSize - 1)
    return row * gridSize + col
}

@Composable
fun SecretSetupDialog(
    secretType: SecretType,
    minLength: Int,
    maxLength: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val isPassword = secretType == SecretType.PASSWORD
    val tooShort = first.length < minLength
    val mismatch = second.isNotEmpty() && first != second
    val canConfirm = !tooShort && first == second && first.isNotEmpty()

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text =
                    stringResource(
                        when (secretType) {
                            SecretType.PIN -> R.string.secret_setup_pin
                            SecretType.PASSWORD -> R.string.secret_setup_password
                            SecretType.PATTERN -> R.string.secret_setup_pattern
                            SecretType.NONE -> R.string.secret_setup_password
                        },
                    ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = first,
                    onValueChange = { if (it.length <= maxLength) first = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.secret_setup_first)) },
                    visualTransformation =
                        if (isPassword && !visible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                    trailingIcon =
                        if (isPassword) {
                            {
                                IconButton(onClick = { visible = !visible }) {
                                    Icon(
                                        imageVector =
                                            if (visible) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                        contentDescription = null,
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    isError = tooShort && first.isNotEmpty(),
                )
                OutlinedTextField(
                    value = second,
                    onValueChange = { if (it.length <= maxLength) second = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.secret_setup_confirm)) },
                    visualTransformation =
                        if (isPassword && !visible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                    isError = mismatch,
                )
                if (mismatch) {
                    Text(
                        text = stringResource(R.string.secret_setup_mismatch),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(first) },
                enabled = canConfirm,
            ) {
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
