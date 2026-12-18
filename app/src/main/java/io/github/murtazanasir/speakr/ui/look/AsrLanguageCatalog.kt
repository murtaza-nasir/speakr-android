package io.github.murtazanasir.speakr.ui.look

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp

data class LanguageOption(
    val code: String,
    val name: String,
)

/**
 * Curated ASR / Whisper language catalog matching Speakr Web's language selector,
 * plus common AI output languages.
 */
object AsrLanguageCatalog {
    val transcriptionLanguages: List<LanguageOption> = listOf(
        LanguageOption("", "Server default"),
        LanguageOption("auto", "Auto-detect"),
        LanguageOption("en", "English"),
        LanguageOption("es", "Spanish"),
        LanguageOption("fr", "French"),
        LanguageOption("de", "German"),
        LanguageOption("it", "Italian"),
        LanguageOption("pt", "Portuguese"),
        LanguageOption("nl", "Dutch"),
        LanguageOption("ru", "Russian"),
        LanguageOption("zh", "Chinese"),
        LanguageOption("ja", "Japanese"),
        LanguageOption("ko", "Korean"),
        LanguageOption("ar", "Arabic"),
        LanguageOption("hi", "Hindi"),
        LanguageOption("ur", "Urdu"),
        LanguageOption("tr", "Turkish"),
        LanguageOption("pl", "Polish"),
        LanguageOption("uk", "Ukrainian"),
        LanguageOption("sv", "Swedish"),
        LanguageOption("no", "Norwegian"),
        LanguageOption("da", "Danish"),
        LanguageOption("fi", "Finnish"),
        LanguageOption("el", "Greek"),
        LanguageOption("he", "Hebrew"),
        LanguageOption("cs", "Czech"),
        LanguageOption("ro", "Romanian"),
        LanguageOption("hu", "Hungarian"),
        LanguageOption("vi", "Vietnamese"),
        LanguageOption("th", "Thai"),
        LanguageOption("id", "Indonesian"),
        LanguageOption("ms", "Malay"),
        LanguageOption("fa", "Persian"),
        LanguageOption("bn", "Bengali"),
    )

    val outputLanguages: List<LanguageOption> = listOf(
        LanguageOption("", "Same as transcript / server default"),
        LanguageOption("English", "English"),
        LanguageOption("Spanish", "Spanish"),
        LanguageOption("French", "French"),
        LanguageOption("German", "German"),
        LanguageOption("Italian", "Italian"),
        LanguageOption("Portuguese", "Portuguese"),
        LanguageOption("Dutch", "Dutch"),
        LanguageOption("Russian", "Russian"),
        LanguageOption("Chinese", "Chinese"),
        LanguageOption("Japanese", "Japanese"),
        LanguageOption("Korean", "Korean"),
        LanguageOption("Arabic", "Arabic"),
        LanguageOption("Hindi", "Hindi"),
        LanguageOption("Urdu", "Urdu"),
        LanguageOption("Turkish", "Turkish"),
        LanguageOption("Polish", "Polish"),
        LanguageOption("Ukrainian", "Ukrainian"),
        LanguageOption("Swedish", "Swedish"),
    )

    fun labelForTranscriptionCode(code: String): String {
        val clean = code.trim()
        if (clean.isEmpty()) return "Server default"
        val match = transcriptionLanguages.firstOrNull { it.code.equals(clean, ignoreCase = true) }
        return if (match != null) {
            if (match.code == "auto") match.name else "${match.name} (${match.code})"
        } else {
            clean
        }
    }

    fun labelForOutputLanguage(value: String): String {
        val clean = value.trim()
        if (clean.isEmpty()) return "Server default"
        return outputLanguages.firstOrNull { it.code.equals(clean, ignoreCase = true) }?.name ?: clean
    }
}

@Composable
fun LanguagePickerDialog(
    title: String,
    options: List<LanguageOption>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    allowCustomCode: Boolean = true,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) options
        else options.filter { it.name.lowercase().contains(q) || it.code.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Language, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search language or code...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(filtered, key = { it.code }) { opt ->
                        val isSelected = opt.code.equals(selectedCode.trim(), ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(opt.code)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    opt.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                if (opt.code.isNotBlank() && !opt.code.equals(opt.name, ignoreCase = true)) {
                                    Text(
                                        opt.code,
                                        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (allowCustomCode && query.trim().isNotEmpty() && filtered.none { it.code.equals(query.trim(), ignoreCase = true) }) {
                        item(key = "__custom") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelect(query.trim())
                                        onDismiss()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Use custom value: \"${query.trim()}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
