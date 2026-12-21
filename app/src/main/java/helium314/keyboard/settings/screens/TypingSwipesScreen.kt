// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Intent
import android.text.format.DateUtils
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Alignment
import helium314.keyboard.settings.preferences.SettingsCard
import helium314.keyboard.settings.preferences.settingsCard
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.swipe.TypingSwipePolicy
import helium314.keyboard.latin.swipe.TypingSwipeRecorder
import helium314.keyboard.latin.utils.IntentUtils
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.filePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything [TypingSwipeRecorder] has stored, as the user should see it: the swiped words with the
 * words before them and what happened next, newest first; with "Delete all" and "Export".
 */
@Composable
fun TypingSwipesScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val stats by TypingSwipeRecorder.stats.collectAsState()
    var entries by remember { mutableStateOf<List<TypingSwipeRecorder.Entry>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmExport by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { TypingSwipeRecorder.refresh(ctx) }
    // read again when the stored data changes (deleted, or a swipe was written meanwhile)
    LaunchedEffect(stats.count, stats.bytes) {
        entries = withContext(Dispatchers.IO) { TypingSwipeRecorder.entries(ctx) }
    }
    val exportLauncher = filePicker { uri ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) { TypingSwipeRecorder.export(ctx, uri) }
            Toast.makeText(ctx, if (ok) R.string.typing_swipes_exported else R.string.typing_swipes_export_failed, Toast.LENGTH_LONG).show()
        }
    }

    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.typing_swipes_data_title),
        settings = emptyList(),
    ) {
        // cards like the preference screens (DESIGN.md, "App settings"); the whole page scrolls as one list
        val list = entries
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
        ) {
            item {
                Column(
                    Modifier.settingsCard(null),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.typing_swipes_count, stats.count, Formatter.formatShortFileSize(ctx, stats.bytes)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.typing_swipes_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.typing_swipes_limit, TypingSwipeRecorder.MAX_RECORDS, (TypingSwipeRecorder.MAX_BYTES shr 20).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (stats.full)
                        Text(stringResource(R.string.typing_swipes_full), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                ActionCard(stringResource(R.string.typing_swipes_export), enabled = stats.count > 0) { confirmExport = true }
            }
            item {
                ActionCard(stringResource(R.string.typing_swipes_delete_all), enabled = stats.count > 0, destructive = true) { confirmDelete = true }
            }
            if (list != null && list.isEmpty())
                item {
                    Text(
                        stringResource(R.string.typing_swipes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = SettingsCard.horizontalMargin + 8.dp, vertical = 16.dp)
                    )
                }
            else if (list != null)
                item { Spacer(Modifier.height(12.dp)) }
            items(list ?: emptyList()) { EntryRow(it) }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (confirmDelete) {
        ConfirmationDialog(
            onDismissRequest = { confirmDelete = false },
            onConfirmed = { TypingSwipeRecorder.deleteAll(ctx) },
            content = { Text(stringResource(R.string.typing_swipes_delete_confirm, stats.count)) },
            confirmButtonText = stringResource(R.string.typing_swipes_delete_all),
        )
    }
    if (confirmExport) {
        ConfirmationDialog(
            onDismissRequest = { confirmExport = false },
            onConfirmed = {
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportLauncher.launch(
                    IntentUtils.getResolvableTypeIntent(ctx, "application/octet-stream")
                        .setAction(Intent.ACTION_CREATE_DOCUMENT)
                        .putExtra(Intent.EXTRA_TITLE, "droneboard-typing-swipes-$date.jsonl")
                )
            },
            title = { Text(stringResource(R.string.typing_swipes_export)) },
            content = { Text(stringResource(R.string.typing_swipes_export_message, stats.count, TypingSwipeRecorder.PREV_WORDS)) },
            confirmButtonText = stringResource(R.string.typing_swipes_export_choose),
        )
    }
}

@Composable
private fun EntryRow(entry: TypingSwipeRecorder.Entry) {
    val ctx = LocalContext.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val deleted = entry.outcome == TypingSwipePolicy.DELETED
    Column(Modifier.settingsCard(null), verticalArrangement = Arrangement.Center) {
        Text(buildAnnotatedString {
            if (entry.prevWords.isNotEmpty())
                withStyle(SpanStyle(color = dim)) { append(entry.prevWords.joinToString(" ") + " ") }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, textDecoration = if (deleted) TextDecoration.LineThrough else null)) {
                append(entry.committed)
            }
        }, style = MaterialTheme.typography.bodyLarge)
        val label = when (entry.outcome) {
            TypingSwipePolicy.DELETED -> stringResource(R.string.typing_swipes_deleted)
            TypingSwipePolicy.REPLACED -> stringResource(R.string.typing_swipes_replaced, entry.chosen ?: "")
            else -> stringResource(R.string.typing_swipes_accepted)
        }
        val time = DateUtils.formatDateTime(ctx, entry.time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)
        Text("$label · $time", style = MaterialTheme.typography.bodyMedium, color = dim, modifier = Modifier.padding(top = 2.dp))
    }
}

/** an action of this screen as a card, like the file actions of the personal dictionaries; red if it deletes */
@Composable
private fun ActionCard(label: String, enabled: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.settingsCard(if (enabled) onClick else null), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    }
}
