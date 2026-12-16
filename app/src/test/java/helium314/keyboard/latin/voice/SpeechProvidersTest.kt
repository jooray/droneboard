// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.speech.RecognitionService
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class SpeechProvidersTest {
    private val ostt = ComponentName(OsttTranscriber.OSTT_PACKAGE, "app.offlinespeechtotext.RecognitionService")
    private val other = ComponentName("com.example.stt", "com.example.stt.Recognizer")
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // the keyboard's preferences outlive a single test
        context.prefs().edit(commit = true) { remove(Settings.PREF_DICTATION_PROVIDER) }
    }

    private fun install(component: ComponentName, label: String, callerAudio: Boolean = true) {
        val app = ApplicationInfo().apply { packageName = component.packageName; nonLocalizedLabel = label }
        val service = ServiceInfo().apply {
            packageName = component.packageName
            name = component.className
            exported = true
            enabled = true
            applicationInfo = app
            if (callerAudio) metaData = Bundle().apply { putInt(OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS, 3600) }
        }
        val pm = shadowOf(context.packageManager)
        pm.installPackage(PackageInfo().apply {
            packageName = component.packageName
            applicationInfo = app
        })
        pm.addOrUpdateService(service)
        pm.addIntentFilterForService(component, IntentFilter(RecognitionService.SERVICE_INTERFACE))
    }

    private fun choose(value: String) = context.prefs().edit(commit = true) { putString(Settings.PREF_DICTATION_PROVIDER, value) }

    @Test fun `the stored value names another app, never OSTT`() {
        assertNull(SpeechProviders.choice(""))
        assertNull(SpeechProviders.choice(null))
        assertNull(SpeechProviders.choice("not a component"))
        assertNull(SpeechProviders.choice(ostt.flattenToString()))
        assertEquals(other, SpeechProviders.choice(other.flattenToString()))
    }

    @Test fun `a voice keyboard is stored apart from recognition services`() {
        val ime = "com.example.stt/.VoiceIme"
        assertEquals(ime, SpeechProviders.voiceKeyboardId(SpeechProviders.VOICE_KEYBOARD_PREFIX + ime))
        assertNull(SpeechProviders.voiceKeyboardId(SpeechProviders.VOICE_KEYBOARD_PREFIX))
        assertNull(SpeechProviders.voiceKeyboardId(other.flattenToString()))
        assertNull(SpeechProviders.voiceKeyboardId(""))
        assertNull(SpeechProviders.choice(SpeechProviders.VOICE_KEYBOARD_PREFIX + ime))
    }

    @Test fun `a chosen voice keyboard that is gone leaves dictation in the keyboard`() {
        install(ostt, "Offline Speech to Text")
        choose(SpeechProviders.VOICE_KEYBOARD_PREFIX + "com.example.stt/.VoiceIme")
        assertNull(SpeechProviders.chosenVoiceKeyboard(context))
        assertEquals(ostt, SpeechProviders.chosen(context))
    }

    @Test fun `offline speech to text is the default`() {
        install(ostt, "Offline Speech to Text")
        install(other, "Example STT")
        assertEquals(ostt, SpeechProviders.chosen(context))
    }

    @Test fun `the chosen app is used while it is installed`() {
        install(ostt, "Offline Speech to Text")
        install(other, "Example STT")
        choose(other.flattenToString())
        assertEquals(other, SpeechProviders.chosen(context))
        assertEquals("Example STT", SpeechProviders.label(context, other))
    }

    @Test fun `a chosen app that is gone falls back to offline speech to text`() {
        install(ostt, "Offline Speech to Text")
        choose(other.flattenToString())
        assertEquals(ostt, SpeechProviders.chosen(context))
    }

    @Test fun `nothing usable when the chosen app and offline speech to text are gone`() {
        choose(other.flattenToString())
        assertNull(SpeechProviders.chosen(context))
    }

    @Test fun `only apps that take the keyboard's audio are offered`() {
        val mic = ComponentName("com.example.mic", "com.example.mic.Recognizer")
        install(ostt, "Offline Speech to Text", callerAudio = false)
        install(other, "Example STT")
        install(mic, "Own Microphone", callerAudio = false)
        assertEquals(listOf(ostt, other), SpeechProviders.installed(context).map { it.component })
        choose(mic.flattenToString())
        assertEquals(ostt, SpeechProviders.chosen(context))
    }

    @Test fun `offline speech to text is listed first`() {
        install(other, "Another STT")
        install(ostt, "Offline Speech to Text")
        assertEquals(listOf(ostt, other), SpeechProviders.installed(context).map { it.component })
    }
}
