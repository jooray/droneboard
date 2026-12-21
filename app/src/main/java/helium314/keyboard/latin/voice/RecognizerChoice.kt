// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionService
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/**
 * Which speech recogniser on the phone the mic key dictates with: Offline Speech to Text, unless the user picked
 * another one in Settings > Dictation.
 *
 * Only recognisers that say they take the caller's audio are offered (the capability entry OSTT declares in its
 * manifest, [OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS]). The keyboard records and the recogniser only
 * transcribes, so no other app opens the microphone, and a recogniser that would record by itself is never used.
 * Another recogniser gets the audio of the dictation and nothing else: the words of the personal dictionary and the
 * file route stay with OSTT. Whether that app keeps the audio on the phone is up to that app, which the setting says.
 */
object RecognizerChoice {
    data class Recognizer(val component: ComponentName, val label: String)

    /** The recognition services besides OSTT that take caller audio, by name. The keyboard's own are left out. */
    @Suppress("DEPRECATION") // the flags overload of queryIntentServices only exists from Android 13
    fun others(context: Context): List<Recognizer> = runCatching {
        val pm = context.packageManager
        pm.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)
            .filter { val s = it.serviceInfo
                s.exported && s.enabled && s.packageName != context.packageName
                    && s.packageName != OsttTranscriber.OSTT_PACKAGE && takesCallerAudio(s.metaData) }
            .map { Recognizer(ComponentName(it.serviceInfo.packageName, it.serviceInfo.name), it.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())

    /** A recognition service's manifest entries say it reads audio the caller sends. */
    fun takesCallerAudio(meta: Bundle?): Boolean = meta?.containsKey(OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS) == true

    /** The setting's value for a recogniser; empty is OSTT. */
    fun value(component: ComponentName): String = component.flattenToString()

    /**
     * The recogniser of the next dictation. [chosen] is the setting, [others] what [others] found now, [ostt] OSTT's
     * service or null. A choice that is gone or no longer takes caller audio falls back to OSTT, so the mic key keeps
     * working when that app is uninstalled.
     */
    fun pick(chosen: String, others: List<ComponentName>, ostt: ComponentName?): ComponentName? {
        val c = ComponentName.unflattenFromString(chosen) ?: return ostt
        return if (c in others) c else ostt
    }

    fun chosen(context: Context): String =
        context.prefs().getString(Settings.PREF_DICTATION_RECOGNIZER, Defaults.PREF_DICTATION_RECOGNIZER)
            ?: Defaults.PREF_DICTATION_RECOGNIZER

    /** The recogniser for the next dictation, or null when neither the chosen one nor OSTT is there. */
    fun component(context: Context): ComponentName? {
        val chosen = chosen(context)
        val others = if (chosen.isEmpty()) emptyList() else others(context).map { it.component }
        return pick(chosen, others, OsttTranscriber.component(context))
    }

    fun isOstt(component: ComponentName?): Boolean = component?.packageName == OsttTranscriber.OSTT_PACKAGE

    /** What the keyboard uses of what [component] [declared]: personal dictionary words only ever go to OSTT. */
    fun usable(component: ComponentName?, declared: OsttTranscriber.Capabilities): OsttTranscriber.Capabilities =
        if (isOstt(component)) declared else declared.copy(biasingMaxCount = 0)
}
