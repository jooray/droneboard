// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import helium314.keyboard.compat.locale
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.latin.voice.DictationController
import helium314.keyboard.latin.voice.OsttTranscriber
import helium314.keyboard.latin.voice.SpeechProviders
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.ListPreference
import helium314.keyboard.settings.preferences.SwitchPreference

enum class OsttStatus {
    READY,
    /** the user picked another recognition service and it is there */
    OTHER_READY,
    UNAVAILABLE,
    NOT_INSTALLED,
    UNSUPPORTED,
}

fun checkOsttStatus(context: Context): OsttStatus {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return OsttStatus.UNSUPPORTED
    if (SpeechProviders.chosenVoiceKeyboard(context) != null) return OsttStatus.OTHER_READY
    val chosen = SpeechProviders.chosen(context)
    return when {
        chosen != null && !SpeechProviders.isOstt(chosen) -> OsttStatus.OTHER_READY
        chosen != null -> OsttStatus.READY
        OsttTranscriber.installed(context) -> OsttStatus.UNAVAILABLE
        else -> OsttStatus.NOT_INSTALLED
    }
}

@SuppressLint("NewApi")
fun openOsttInstall(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, OsttTranscriber.ZAPSTORE_URL.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@SuppressLint("NewApi")
fun openOsttApp(context: Context) {
    val other = SpeechProviders.chosenVoiceKeyboard(context)?.id?.substringBefore('/')
        ?: SpeechProviders.chosen(context)?.takeUnless { SpeechProviders.isOstt(it) }?.packageName
    val launch = context.packageManager.getLaunchIntentForPackage(other ?: OsttTranscriber.OSTT_PACKAGE)
    val intent = launch ?: Intent(Intent.ACTION_VIEW, OsttTranscriber.ZAPSTORE_URL.toUri())
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun openDictationHelp(context: Context) {
    val helpLanguages = setOf("sk", "cs", "de", "es")
    val lang = context.resources.configuration.locale().language
    val url = if (lang in helpLanguages) {
        "https://cypherpunk.today/droneboard/$lang/dictation/"
    } else {
        "https://cypherpunk.today/droneboard/dictation/"
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** The name of the app other than OSTT the user picked; only asked for [OsttStatus.OTHER_READY]. */
@Composable
private fun chosenProviderName(): String {
    val ctx = LocalContext.current
    SpeechProviders.chosenVoiceKeyboard(ctx)?.let { return it.label }
    return SpeechProviders.chosen(ctx)?.let { SpeechProviders.label(ctx, it) }.orEmpty()
}

@Composable
fun osttShortSummary(status: OsttStatus): String = when (status) {
    OsttStatus.READY -> stringResource(R.string.dictation_status_ready_short)
    OsttStatus.OTHER_READY -> stringResource(R.string.dictation_provider_ready_short, chosenProviderName())
    OsttStatus.UNAVAILABLE -> stringResource(R.string.dictation_status_unavailable_short)
    OsttStatus.NOT_INSTALLED -> stringResource(R.string.dictation_status_missing_short)
    OsttStatus.UNSUPPORTED -> stringResource(R.string.dictation_status_unsupported_short)
}

@Composable
fun VoiceDictationScreen(
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var osttStatus by remember { mutableStateOf(checkOsttStatus(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        osttStatus = checkOsttStatus(ctx)
    }
    // picking another speech app changes what the card says
    val prefChanged = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    LaunchedEffect(prefChanged?.value) {
        osttStatus = checkOsttStatus(ctx)
    }
    val prefKeys = listOf(
        Settings.PREF_DICTATION_PROVIDER,
        Settings.PREF_DICTATION_USE_BLUETOOTH_MIC,
        Settings.PREF_DICTATION_BACKSPACE_UNDO,
        Settings.PREF_DICTATION_SEND_PERSONAL_WORDS,
    )
    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.settings_screen_voice_dictation),
        settings = emptyList(),
    ) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) { innerPadding ->
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
            ) {
                OsttStatusCard(
                    status = osttStatus,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                prefKeys.forEach { key ->
                    SettingsActivity.settingsContainer[key]?.Preference()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OsttStatusCard(
    status: OsttStatus,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val ready = status == OsttStatus.READY || status == OsttStatus.OTHER_READY
    val containerColor = when (status) {
        OsttStatus.READY, OsttStatus.OTHER_READY -> colors.secondaryContainer
        OsttStatus.UNSUPPORTED -> colors.surfaceContainerLow
        OsttStatus.UNAVAILABLE, OsttStatus.NOT_INSTALLED -> colors.surfaceContainer
    }
    val contentColor = when (status) {
        OsttStatus.READY, OsttStatus.OTHER_READY -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    val title = when (status) {
        OsttStatus.READY -> stringResource(R.string.dictation_status_ready_title)
        OsttStatus.OTHER_READY -> stringResource(R.string.dictation_provider_ready_title)
        OsttStatus.UNAVAILABLE -> stringResource(R.string.voice_ostt_unavailable)
        OsttStatus.NOT_INSTALLED -> stringResource(R.string.voice_ostt_missing)
        OsttStatus.UNSUPPORTED -> stringResource(R.string.dictation_status_unsupported_short)
    }
    val detail = when (status) {
        OsttStatus.READY -> stringResource(R.string.dictation_status_ready_summary)
        OsttStatus.OTHER_READY -> stringResource(R.string.dictation_provider_ready_summary, chosenProviderName())
        OsttStatus.UNAVAILABLE -> stringResource(R.string.voice_ostt_unavailable_detail)
        OsttStatus.NOT_INSTALLED -> stringResource(R.string.voice_ostt_missing_detail)
        OsttStatus.UNSUPPORTED -> stringResource(R.string.dictation_status_unsupported_detail)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        border = if (ready) null else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (ready) contentColor else colors.onSurfaceVariant
            )
            if (status != OsttStatus.UNSUPPORTED) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (status) {
                        OsttStatus.READY, OsttStatus.OTHER_READY -> {
                            OutlinedButton(
                                onClick = { openOsttApp(ctx) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.voice_open_ostt))
                            }
                        }
                        OsttStatus.UNAVAILABLE -> {
                            Button(
                                onClick = { openOsttApp(ctx) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.voice_open_ostt))
                            }
                            OutlinedButton(
                                onClick = { openOsttInstall(ctx) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.voice_install_ostt))
                            }
                        }
                        OsttStatus.NOT_INSTALLED -> {
                            Button(
                                onClick = { openOsttInstall(ctx) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.voice_install_ostt))
                            }
                        }
                        OsttStatus.UNSUPPORTED -> Unit
                    }
                    TextButton(
                        onClick = { openDictationHelp(ctx) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.voice_dictation_help))
                    }
                }
            }
        }
    }
}

fun createVoiceDictationSettings(context: Context) = listOf(
    Setting(context, Settings.PREF_DICTATION_PROVIDER, R.string.dictation_provider) { setting ->
        val ctx = LocalContext.current
        val ostt = stringResource(R.string.dictation_provider_ostt)
        // Offline Speech to Text stays the first and default entry, installed or not; then the recognition
        // services the keyboard records for, then the voice keyboards that show their own screen
        val items = remember {
            listOf(ostt to Defaults.PREF_DICTATION_PROVIDER) + SpeechProviders.installed(ctx)
                .filterNot { SpeechProviders.isOstt(it.component) }
                .map { it.label to it.component.flattenToString() } +
                SpeechProviders.voiceKeyboards(ctx)
                    .map { ctx.getString(R.string.dictation_provider_voice_keyboard, it.label) to it.value }
        }
        ListPreference(
            setting, items, Defaults.PREF_DICTATION_PROVIDER,
            description = stringResource(R.string.dictation_provider_description),
        )
    },
    Setting(
        context, Settings.PREF_DICTATION_USE_BLUETOOTH_MIC,
        R.string.dictation_use_bluetooth_mic, R.string.dictation_use_bluetooth_mic_summary
    ) {
        SwitchPreference(it, Defaults.PREF_DICTATION_USE_BLUETOOTH_MIC)
    },
    Setting(
        context, Settings.PREF_DICTATION_BACKSPACE_UNDO,
        R.string.dictation_backspace_undo, R.string.dictation_backspace_undo_summary
    ) {
        SwitchPreference(it, Defaults.PREF_DICTATION_BACKSPACE_UNDO)
    },
    Setting(
        context, Settings.PREF_DICTATION_SEND_PERSONAL_WORDS,
        R.string.dictation_send_personal_words, R.string.dictation_send_personal_words_summary
    ) {
        SwitchPreference(it, Defaults.PREF_DICTATION_SEND_PERSONAL_WORDS)
    },
)

@Preview
@Composable
private fun Preview() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            VoiceDictationScreen { }
        }
    }
}
