package io.github.murtazanasir.speakr.ui.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.SpeakrApp
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.data.recorder.RecordPreset
import io.github.murtazanasir.speakr.data.recorder.WidgetPresets
import io.github.murtazanasir.speakr.data.widget.RecordWidget
import io.github.murtazanasir.speakr.ui.look.AsrLanguageCatalog
import io.github.murtazanasir.speakr.ui.look.LanguagePickerDialog
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrSelectorRow
import io.github.murtazanasir.speakr.ui.look.SpeakrTheme
import io.github.murtazanasir.speakr.ui.look.SpeakrTopBar

/** The settings of one recording widget, shown when it is placed and from its reconfigure button. */
class RecordWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val graph = (application as SpeakrApp).graph
        val presets = WidgetPresets(this)
        setContent {
            val prefs by graph.prefs.prefs.collectAsState(initial = null)
            val folders by graph.repository.folders.collectAsState(initial = emptyList())
            val tags by graph.repository.tags.collectAsState(initial = emptyList())
            prefs?.let { p ->
                SpeakrTheme(p.themeMode, p.colorScheme, p.lookStyle, p.dynamicColor) {
                    RecordPresetForm(
                        initial = presets[id] ?: RecordPreset(folderId = p.defaultFolderId),
                        folders = folders,
                        tags = tags,
                        onSave = { preset ->
                            presets[id] = preset
                            RecordWidget.update(this, AppWidgetManager.getInstance(this), id)
                            setResult(Activity.RESULT_OK, result)
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun RecordPresetForm(
    initial: RecordPreset,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    onSave: (RecordPreset) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var tagIds by rememberSaveable { mutableStateOf(initial.tagIds) }
    var folderId by rememberSaveable { mutableStateOf(initial.folderId) }
    var language by rememberSaveable { mutableStateOf(initial.language) }
    var uploadOnStop by rememberSaveable { mutableStateOf(initial.uploadOnStop) }
    var pickLanguage by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        SpeakrTopBar(title = "Recording widget")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                label = { Text("Name on the widget") },
                placeholder = { Text("Record") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel("Folder")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(folderId == null, { folderId = null }, { Text("No folder") })
                        folders.forEach { f -> FilterChip(folderId == f.id, { folderId = f.id }, { Text(f.name) }) }
                    }
                }
            }
            if (tags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel("Tags")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { t ->
                            FilterChip(
                                t.id in tagIds,
                                { tagIds = if (t.id in tagIds) tagIds - t.id else tagIds + t.id },
                                { Text(t.name) },
                            )
                        }
                    }
                }
            }
            SpeakrSelectorRow(
                label = "Spoken language",
                value = AsrLanguageCatalog.labelForTranscriptionCode(language),
                leadingIcon = Icons.Outlined.Language,
                onClick = { pickLanguage = true },
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(uploadOnStop, role = Role.Switch, onValueChange = { uploadOnStop = it }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Upload when stopped", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (uploadOnStop) "The recording is uploaded without a review."
                        else "The recording is kept in the Record tab for review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = uploadOnStop, onCheckedChange = null)
            }
        }
        Button(
            onClick = { onSave(RecordPreset(name.trim(), tagIds, folderId, language, uploadOnStop)) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("Save") }
    }
    if (pickLanguage) {
        LanguagePickerDialog(
            title = "Spoken language",
            options = AsrLanguageCatalog.transcriptionLanguages,
            selectedCode = language,
            onSelect = { language = it; pickLanguage = false },
            onDismiss = { pickLanguage = false },
        )
    }
}
