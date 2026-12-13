package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * UI-friendly representation of all GeckoView `GeckoSession.PromptDelegate` prompts
 * so `<input type="date">`, `<input type="time">`, `<select>` dropdowns, `alert()`,
 * `confirm()`, `prompt()`, `<input type="color">`, `<input type="file">`, HTTP Auth,
 * and popup confirmation dialogs render natively in Material 3 Compose.
 */
enum class WebDateTimeKind(val label: String) {
    DATE("Select Date"),
    TIME("Select Time"),
    DATETIME_LOCAL("Select Date & Time"),
    MONTH("Select Month"),
    WEEK("Select Week")
}

enum class WebChoiceMode {
    SINGLE,
    MENU,
    MULTIPLE
}

data class WebChoiceOption(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    val disabled: Boolean = false,
    val isGroupHeader: Boolean = false,
    val groupLabel: String = ""
)

sealed class WebPromptRequest(open val id: String = UUID.randomUUID().toString()) {
    data class Alert(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val message: String,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class Confirm(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val message: String,
        val positiveLabel: String = "OK",
        val negativeLabel: String = "Cancel",
        val onResult: (Boolean) -> Unit
    ) : WebPromptRequest(id)

    data class TextInput(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val message: String,
        val defaultValue: String,
        val onConfirm: (String) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class Choice(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val message: String,
        val mode: WebChoiceMode,
        val options: List<WebChoiceOption>,
        val onConfirmSingle: (String) -> Unit,
        val onConfirmMultiple: (List<String>) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class DateTime(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val kind: WebDateTimeKind,
        val defaultValue: String,
        val minValue: String,
        val maxValue: String,
        val onConfirm: (String) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class ColorPicker(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val defaultColorHex: String,
        val predefinedHexes: List<String>,
        val onConfirm: (String) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class HttpAuth(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val message: String,
        val defaultUsername: String,
        val passwordOnly: Boolean,
        val onConfirm: (username: String, password: String) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)

    data class PopupConfirm(
        override val id: String = UUID.randomUUID().toString(),
        val targetUrl: String,
        val onAllow: () -> Unit,
        val onDeny: () -> Unit
    ) : WebPromptRequest(id)

    data class FilePicker(
        override val id: String = UUID.randomUUID().toString(),
        val title: String,
        val mimeTypes: List<String>,
        val allowMultiple: Boolean,
        val onConfirmUris: (List<android.net.Uri>) -> Unit,
        val onDismiss: () -> Unit
    ) : WebPromptRequest(id)
}

/**
 * Pure Kotlin ISO-8601 formatter & parser for HTML5 `<input type="date|time|datetime-local|month|week">`
 * values returned to GeckoView's `DateTimePrompt.confirm(String)`.
 */
object WebDateTimeFormatter {
    fun parseInitialUtcDateMillis(kind: WebDateTimeKind, raw: String): Long {
        val clean = raw.trim()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        if (clean.isBlank()) return cal.timeInMillis

        val datePart = clean.substringBefore("T").substringBefore(" ")
        return when (kind) {
            WebDateTimeKind.DATE, WebDateTimeKind.DATETIME_LOCAL -> {
                val p = datePart.split("-")
                val y = p.getOrNull(0)?.toIntOrNull()
                val m = p.getOrNull(1)?.toIntOrNull()
                val d = p.getOrNull(2)?.toIntOrNull()
                if (y != null && m != null && d != null) {
                    cal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
                }
                cal.timeInMillis
            }
            WebDateTimeKind.MONTH -> {
                val p = datePart.split("-")
                val y = p.getOrNull(0)?.toIntOrNull()
                val m = p.getOrNull(1)?.toIntOrNull()
                if (y != null && m != null) {
                    cal.set(y, (m - 1).coerceIn(0, 11), 1)
                }
                cal.timeInMillis
            }
            WebDateTimeKind.WEEK -> {
                val match = Regex("^(\\d{4})-W(\\d{2})$").find(datePart)
                if (match != null) {
                    val y = match.groupValues[1].toInt()
                    val w = match.groupValues[2].toInt()
                    cal.minimalDaysInFirstWeek = 4
                    cal.firstDayOfWeek = Calendar.MONDAY
                    cal.setWeekDate(y, w.coerceIn(1, 53), Calendar.MONDAY)
                }
                cal.timeInMillis
            }
            WebDateTimeKind.TIME -> cal.timeInMillis
        }
    }

    fun parseInitialHourMinute(raw: String): Pair<Int, Int> {
        val clean = raw.trim()
        val timePart = if (clean.contains("T")) clean.substringAfter("T") else clean
        val parts = timePart.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 12
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h to m
    }

    fun formatValue(
        kind: WebDateTimeKind,
        utcDateMillis: Long,
        hour: Int = 12,
        minute: Int = 0
    ): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMillis
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)

        return when (kind) {
            WebDateTimeKind.DATE -> String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            WebDateTimeKind.TIME -> String.format(Locale.US, "%02d:%02d", h, m)
            WebDateTimeKind.DATETIME_LOCAL -> String.format(Locale.US, "%04d-%02d-%02dT%02d:%02d", year, month, day, h, m)
            WebDateTimeKind.MONTH -> String.format(Locale.US, "%04d-%02d", year, month)
            WebDateTimeKind.WEEK -> {
                cal.minimalDaysInFirstWeek = 4
                cal.firstDayOfWeek = Calendar.MONDAY
                val weekYear = cal.weekYear
                val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
                String.format(Locale.US, "%04d-W%02d", weekYear, weekOfYear)
            }
        }
    }

    fun clampToBounds(kind: WebDateTimeKind, value: String, minValue: String, maxValue: String): String {
        if (value.isBlank()) return value
        val fmt = when (kind) {
            WebDateTimeKind.DATE -> "yyyy-MM-dd"
            WebDateTimeKind.TIME -> "HH:mm"
            WebDateTimeKind.DATETIME_LOCAL -> "yyyy-MM-dd'T'HH:mm"
            WebDateTimeKind.MONTH -> "yyyy-MM"
            WebDateTimeKind.WEEK -> return value
        }
        val sdf = SimpleDateFormat(fmt, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val parsed = runCatching { sdf.parse(value.take(fmt.length))?.time }.getOrNull() ?: return value
        val minT = minValue.trim().takeIf { it.isNotBlank() }?.let { runCatching { sdf.parse(it.take(fmt.length))?.time }.getOrNull() }
        val maxT = maxValue.trim().takeIf { it.isNotBlank() }?.let { runCatching { sdf.parse(it.take(fmt.length))?.time }.getOrNull() }

        if (minT != null && parsed < minT) return minValue.trim()
        if (maxT != null && parsed > maxT) return maxValue.trim()
        return value
    }
}
