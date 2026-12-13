package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.MonoFontFamily

/**
 * Renders native Material 3 overlays/dialogs for every GeckoView web prompt:
 * - `<select>` single/multi dropdown pickers
 * - `<input type="date|time|datetime-local|month|week">` native Date/Time pickers
 * - `window.alert()`, `window.confirm()`, `window.prompt()`
 * - `<input type="color">`, HTTP Auth, Popup confirmation, and `<input type="file">`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebPromptHostDialog(
    prompt: WebPromptRequest,
    onLaunchFilePicker: (WebPromptRequest.FilePicker) -> Unit,
    onClearPrompt: () -> Unit
) {
    when (prompt) {
        is WebPromptRequest.Alert -> {
            AlertDialog(
                onDismissRequest = {
                    prompt.onDismiss()
                    onClearPrompt()
                },
                title = { Text(prompt.title.ifBlank { "Page Message" }, fontWeight = FontWeight.Bold) },
                text = { Text(prompt.message) },
                confirmButton = {
                    Button(
                        onClick = {
                            prompt.onDismiss()
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_prompt_alert_ok")
                    ) { Text("OK") }
                },
                modifier = Modifier.testTag("web_prompt_alert_dialog")
            )
        }

        is WebPromptRequest.Confirm -> {
            AlertDialog(
                onDismissRequest = {
                    prompt.onResult(false)
                    onClearPrompt()
                },
                title = { Text(prompt.title.ifBlank { "Confirm Action" }, fontWeight = FontWeight.Bold) },
                text = { Text(prompt.message) },
                confirmButton = {
                    Button(
                        onClick = {
                            prompt.onResult(true)
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_prompt_confirm_ok")
                    ) { Text(prompt.positiveLabel) }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            prompt.onResult(false)
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_prompt_confirm_cancel")
                    ) { Text(prompt.negativeLabel) }
                },
                modifier = Modifier.testTag("web_prompt_confirm_dialog")
            )
        }

        is WebPromptRequest.TextInput -> {
            var inputText by remember(prompt.id) { mutableStateOf(prompt.defaultValue) }
            AlertDialog(
                onDismissRequest = {
                    prompt.onDismiss()
                    onClearPrompt()
                },
                title = { Text(prompt.title.ifBlank { "Page Input" }, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prompt.message.isNotBlank()) {
                            Text(prompt.message, style = MaterialTheme.typography.bodyMedium)
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("web_prompt_text_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            prompt.onConfirm(inputText)
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_prompt_text_ok")
                    ) { Text("OK") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            prompt.onDismiss()
                            onClearPrompt()
                        }
                    ) { Text("Cancel") }
                },
                modifier = Modifier.testTag("web_prompt_text_dialog")
            )
        }

        is WebPromptRequest.Choice -> {
            WebChoiceDropdownDialog(
                prompt = prompt,
                onClearPrompt = onClearPrompt
            )
        }

        is WebPromptRequest.DateTime -> {
            WebDateTimePickerDialog(
                prompt = prompt,
                onClearPrompt = onClearPrompt
            )
        }

        is WebPromptRequest.ColorPicker -> {
            WebColorPickerDialog(
                prompt = prompt,
                onClearPrompt = onClearPrompt
            )
        }

        is WebPromptRequest.HttpAuth -> {
            var user by remember(prompt.id) { mutableStateOf(prompt.defaultUsername) }
            var pass by remember(prompt.id) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = {
                    prompt.onDismiss()
                    onClearPrompt()
                },
                title = { Text(prompt.title.ifBlank { "Sign In Required" }, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prompt.message.isNotBlank()) {
                            Text(prompt.message, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!prompt.passwordOnly) {
                            OutlinedTextField(
                                value = user,
                                onValueChange = { user = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            prompt.onConfirm(user, pass)
                            onClearPrompt()
                        }
                    ) { Text("Sign In") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            prompt.onDismiss()
                            onClearPrompt()
                        }
                    ) { Text("Cancel") }
                },
                modifier = Modifier.testTag("web_prompt_auth_dialog")
            )
        }

        is WebPromptRequest.PopupConfirm -> {
            AlertDialog(
                onDismissRequest = {
                    prompt.onDeny()
                    onClearPrompt()
                },
                title = { Text("Allow Popup Window?", fontWeight = FontWeight.Bold) },
                text = {
                    Text("This page wants to open a popup window:\n${prompt.targetUrl.take(120)}")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            prompt.onAllow()
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_prompt_popup_allow")
                    ) { Text("Allow") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            prompt.onDeny()
                            onClearPrompt()
                        }
                    ) { Text("Block") }
                },
                modifier = Modifier.testTag("web_prompt_popup_dialog")
            )
        }

        is WebPromptRequest.FilePicker -> {
            LaunchedEffect(prompt.id) {
                onLaunchFilePicker(prompt)
            }
        }
    }
}

@Composable
private fun WebChoiceDropdownDialog(
    prompt: WebPromptRequest.Choice,
    onClearPrompt: () -> Unit
) {
    val selectedIds = remember(prompt.id) {
        mutableStateListOf<String>().apply {
            addAll(prompt.options.filter { it.selected && !it.isGroupHeader }.map { it.id })
        }
    }
    var searchQuery by remember(prompt.id) { mutableStateOf("") }
    val filteredOptions = remember(prompt.options, searchQuery) {
        if (searchQuery.isBlank()) prompt.options
        else prompt.options.filter { it.isGroupHeader || it.label.contains(searchQuery, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = {
            prompt.onDismiss()
            onClearPrompt()
        },
        title = {
            Text(
                text = prompt.title.ifBlank {
                    if (prompt.mode == WebChoiceMode.MULTIPLE) "Select Options" else "Choose an Option"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (prompt.message.isNotBlank()) {
                    Text(prompt.message, style = MaterialTheme.typography.bodySmall)
                }
                if (prompt.options.size >= 8) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter options…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .testTag("web_choice_options_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredOptions, key = { "${it.isGroupHeader}_${it.id}_${it.label}" }) { opt ->
                        if (opt.isGroupHeader) {
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                            )
                        } else {
                            val isChecked = opt.id in selectedIds
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = !opt.disabled) {
                                        if (prompt.mode == WebChoiceMode.MULTIPLE) {
                                            if (isChecked) selectedIds.remove(opt.id) else selectedIds.add(opt.id)
                                        } else {
                                            prompt.onConfirmSingle(opt.id)
                                            onClearPrompt()
                                        }
                                    }
                                    .testTag("web_choice_option_${opt.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (prompt.mode == WebChoiceMode.MULTIPLE) {
                                        Checkbox(
                                            checked = isChecked,
                                            enabled = !opt.disabled,
                                            onCheckedChange = null
                                        )
                                    } else {
                                        RadioButton(
                                            selected = isChecked,
                                            enabled = !opt.disabled,
                                            onClick = null
                                        )
                                    }
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (opt.disabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (prompt.mode == WebChoiceMode.MULTIPLE) {
                Button(
                    onClick = {
                        prompt.onConfirmMultiple(selectedIds.toList())
                        onClearPrompt()
                    },
                    modifier = Modifier.testTag("web_choice_confirm_multi")
                ) { Text("Apply (${selectedIds.size})") }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    prompt.onDismiss()
                    onClearPrompt()
                },
                modifier = Modifier.testTag("web_choice_cancel")
            ) { Text("Cancel") }
        },
        modifier = Modifier.testTag("web_prompt_choice_dialog")
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebDateTimePickerDialog(
    prompt: WebPromptRequest.DateTime,
    onClearPrompt: () -> Unit
) {
    val initialDateMs = remember(prompt.id) {
        WebDateTimeFormatter.parseInitialUtcDateMillis(prompt.kind, prompt.defaultValue)
    }
    val (initHour, initMinute) = remember(prompt.id) {
        WebDateTimeFormatter.parseInitialHourMinute(prompt.defaultValue)
    }
    var stepShowingTime by remember(prompt.id) {
        mutableStateOf(prompt.kind == WebDateTimeKind.TIME)
    }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDateMs)
    val timePickerState = rememberTimePickerState(initialHour = initHour, initialMinute = initMinute, is24Hour = true)

    if (!stepShowingTime) {
        DatePickerDialog(
            onDismissRequest = {
                prompt.onDismiss()
                onClearPrompt()
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (prompt.kind == WebDateTimeKind.DATETIME_LOCAL) {
                            stepShowingTime = true
                        } else {
                            val selectedMs = datePickerState.selectedDateMillis ?: initialDateMs
                            val formatted = WebDateTimeFormatter.formatValue(prompt.kind, selectedMs)
                            val clamped = WebDateTimeFormatter.clampToBounds(prompt.kind, formatted, prompt.minValue, prompt.maxValue)
                            prompt.onConfirm(clamped)
                            onClearPrompt()
                        }
                    },
                    modifier = Modifier.testTag("web_datetime_confirm_button")
                ) {
                    Text(if (prompt.kind == WebDateTimeKind.DATETIME_LOCAL) "Next: Time" else "Set Date")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            prompt.onConfirm("")
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_datetime_clear_button")
                    ) { Text("Clear") }
                    TextButton(
                        onClick = {
                            prompt.onDismiss()
                            onClearPrompt()
                        },
                        modifier = Modifier.testTag("web_datetime_cancel_button")
                    ) { Text("Cancel") }
                }
            },
            modifier = Modifier.testTag("web_prompt_datetime_dialog")
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = prompt.title.ifBlank { prompt.kind.label },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    } else {
        AlertDialog(
            onDismissRequest = {
                prompt.onDismiss()
                onClearPrompt()
            },
            title = {
                Text(
                    text = prompt.title.ifBlank { "Select Time" },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val selectedMs = datePickerState.selectedDateMillis ?: initialDateMs
                        val formatted = WebDateTimeFormatter.formatValue(
                            kind = prompt.kind,
                            utcDateMillis = selectedMs,
                            hour = timePickerState.hour,
                            minute = timePickerState.minute
                        )
                        val clamped = WebDateTimeFormatter.clampToBounds(prompt.kind, formatted, prompt.minValue, prompt.maxValue)
                        prompt.onConfirm(clamped)
                        onClearPrompt()
                    },
                    modifier = Modifier.testTag("web_datetime_confirm_button")
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        prompt.onDismiss()
                        onClearPrompt()
                    },
                    modifier = Modifier.testTag("web_datetime_cancel_button")
                ) { Text("Cancel") }
            },
            modifier = Modifier.testTag("web_prompt_datetime_dialog")
        )
    }
}

@Composable
private fun WebColorPickerDialog(
    prompt: WebPromptRequest.ColorPicker,
    onClearPrompt: () -> Unit
) {
    val swatches = remember(prompt.id) {
        (prompt.predefinedHexes + listOf(
            "#10B981", "#06B6D4", "#3B82F6", "#8B5CF6",
            "#F59E0B", "#EF4444", "#EC4899", "#F8FAFC", "#0F172A"
        )).map { it.uppercase() }.distinct()
    }
    var hexDraft by remember(prompt.id) { mutableStateOf(prompt.defaultColorHex.ifBlank { "#10B981" }) }

    AlertDialog(
        onDismissRequest = {
            prompt.onDismiss()
            onClearPrompt()
        },
        title = { Text(prompt.title.ifBlank { "Choose Color" }, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    swatches.take(6).forEach { hex ->
                        val colorInt = runCatching { android.graphics.Color.parseColor(hex) }.getOrDefault(android.graphics.Color.GREEN)
                        Surface(
                            shape = CircleShape,
                            color = Color(colorInt),
                            border = BorderStroke(
                                if (hexDraft.equals(hex, true)) 3.dp else 1.dp,
                                if (hexDraft.equals(hex, true)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { hexDraft = hex }
                        ) {}
                    }
                }
                OutlinedTextField(
                    value = hexDraft,
                    onValueChange = { hexDraft = it },
                    label = { Text("Hex Color (#RRGGBB)") },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = if (hexDraft.startsWith("#")) hexDraft else "#$hexDraft"
                    prompt.onConfirm(normalized)
                    onClearPrompt()
                }
            ) { Text("Select") }
        },
        dismissButton = {
            TextButton(onClick = {
                prompt.onDismiss()
                onClearPrompt()
            }) { Text("Cancel") }
        },
        modifier = Modifier.testTag("web_prompt_color_dialog")
    )
}
