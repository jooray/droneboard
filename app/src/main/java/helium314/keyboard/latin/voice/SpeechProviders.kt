// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.speech.RecognitionService
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/**
 * The app that turns a dictation into text. Offline Speech to Text unless the user picked another installed
 * recognition service in the settings. The keyboard records either way and hands the audio over through the
 * caller-audio contract, so the other app needs no microphone of its own. Only a service that declares OSTT's
 * caller-audio capability in its manifest is offered: the others would open a microphone of their own or ignore
 * the keyboard's audio.
 *
 * The choice is stored as a flattened [ComponentName]; empty means Offline Speech to Text. A chosen app that is
 * gone (uninstalled, disabled) falls back to Offline Speech to Text. The user may also pick a [VoiceKeyboard]
 * instead, which takes over the whole dictation.
 */
object SpeechProviders {

    data class Provider(val component: ComponentName, val label: String)

    /** Every recognition service dictation can use, Offline Speech to Text first, the rest by name. */
    fun installed(context: Context): List<Provider> = runCatching {
        val pm = context.packageManager
        pm.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)
            .filter { usable(it.serviceInfo) }
            .map { Provider(ComponentName(it.serviceInfo.packageName, it.serviceInfo.name), it.loadLabel(pm).toString()) }
            .distinctBy { it.component }
            .sortedWith(compareBy({ !isOstt(it.component) }, { it.label.lowercase() }))
    }.getOrDefault(emptyList())

    /** The recognition service dictation uses now, or null when neither the chosen app nor OSTT is usable. */
    fun chosen(context: Context): ComponentName? {
        val stored = context.prefs().getString(Settings.PREF_DICTATION_PROVIDER, Defaults.PREF_DICTATION_PROVIDER)
        val wanted = choice(stored)
        if (wanted != null && available(context, wanted)) return wanted
        return OsttTranscriber.component(context)
    }

    /**
     * A voice keyboard: another input method with a voice subtype (the system's "shortcut" input methods). Picking
     * one makes the mic key switch to it, so the user sees that app's own dictation screen; it records itself and
     * switches back when done. Stored as [VOICE_KEYBOARD_PREFIX] + the input method id.
     */
    data class VoiceKeyboard(val id: String, val subtype: InputMethodSubtype, val label: String) {
        val value get() = VOICE_KEYBOARD_PREFIX + id
    }

    const val VOICE_KEYBOARD_PREFIX = "ime:"

    /** The enabled voice keyboards of other apps. */
    fun voiceKeyboards(context: Context): List<VoiceKeyboard> = runCatching {
        val pm = context.packageManager
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.shortcutInputMethodsAndSubtypes.entries
            .filter { (imi, subtypes) -> imi.packageName != context.packageName && subtypes.isNotEmpty() }
            .map { (imi, subtypes) -> VoiceKeyboard(imi.id, subtypes.first(), imi.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())

    /** The voice keyboard the user picked, while it is still enabled; null when dictation stays in the keyboard. */
    fun chosenVoiceKeyboard(context: Context): VoiceKeyboard? {
        val id = voiceKeyboardId(context.prefs().getString(Settings.PREF_DICTATION_PROVIDER, Defaults.PREF_DICTATION_PROVIDER))
            ?: return null
        return voiceKeyboards(context).firstOrNull { it.id == id }
    }

    /** The input method id the stored [value] names, or null when it names a recognition service or the default. */
    fun voiceKeyboardId(value: String?): String? =
        value?.takeIf { it.startsWith(VOICE_KEYBOARD_PREFIX) }?.removePrefix(VOICE_KEYBOARD_PREFIX)?.takeIf { it.isNotBlank() }

    /** The component the stored [value] names; null for the default (Offline Speech to Text) or garbage. */
    fun choice(value: String?): ComponentName? {
        if (value.isNullOrBlank() || value.startsWith(VOICE_KEYBOARD_PREFIX)) return null
        val c = ComponentName.unflattenFromString(value) ?: return null
        return c.takeUnless { isOstt(it) }
    }

    fun isOstt(component: ComponentName) = component.packageName == OsttTranscriber.OSTT_PACKAGE

    /** Whether [component] is an installed, enabled recognition service dictation can use. */
    fun available(context: Context, component: ComponentName): Boolean = runCatching {
        context.packageManager.queryIntentServices(
            Intent(RecognitionService.SERVICE_INTERFACE).setComponent(component), PackageManager.GET_META_DATA)
            .any { usable(it.serviceInfo) }
    }.getOrDefault(false)

    /**
     * Exported, enabled, and able to take the keyboard's audio: Offline Speech to Text always (an old one reads the
     * first minute), another app only when it declares how long it reads caller audio.
     */
    private fun usable(service: ServiceInfo) = service.exported && service.enabled &&
        (service.packageName == OsttTranscriber.OSTT_PACKAGE ||
            service.metaData?.containsKey(OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS) == true)

    /** The name the user knows [component] by: its app's label, else the package. */
    fun label(context: Context, component: ComponentName): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationInfo(component.packageName, 0).loadLabel(pm).toString()
    }.getOrDefault(component.packageName)
}
