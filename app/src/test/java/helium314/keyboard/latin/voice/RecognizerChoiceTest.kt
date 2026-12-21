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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RecognizerChoiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val ostt = ComponentName(OsttTranscriber.OSTT_PACKAGE, "app.offlinespeechtotext.Recognizer")
    private val other = ComponentName("org.example.stt", "org.example.stt.Service")

    @AfterTest
    fun tearDown() = context.prefs().edit(commit = true) { remove(Settings.PREF_DICTATION_RECOGNIZER) }

    /** A recognition service in its own package; [callerAudio] puts the capability entry in its manifest. */
    private fun install(component: ComponentName, callerAudio: Boolean, label: String = component.packageName) {
        val service = ServiceInfo().apply {
            packageName = component.packageName
            name = component.className
            exported = true
            enabled = true
            nonLocalizedLabel = label
            metaData = if (callerAudio) Bundle().apply { putInt(OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS, 3600) } else null
            applicationInfo = ApplicationInfo().apply { packageName = component.packageName; enabled = true }
        }
        val pm = shadowOf(context.packageManager)
        pm.installPackage(PackageInfo().apply {
            packageName = component.packageName
            applicationInfo = service.applicationInfo
        })
        pm.addOrUpdateService(service)
        pm.addIntentFilterForService(component, IntentFilter(RecognitionService.SERVICE_INTERFACE))
    }

    @Test fun pickFallsBackToOstt() {
        assertEquals(ostt, RecognizerChoice.pick("", listOf(other), ostt))
        assertEquals(other, RecognizerChoice.pick(other.flattenToString(), listOf(other), ostt))
        // the chosen app was uninstalled, or stopped taking caller audio
        assertEquals(ostt, RecognizerChoice.pick(other.flattenToString(), emptyList(), ostt))
        assertEquals(ostt, RecognizerChoice.pick("not a component", listOf(other), ostt))
        assertNull(RecognizerChoice.pick("", listOf(other), null))
    }

    @Test fun personalWordsOnlyForOstt() {
        val declared = OsttTranscriber.Capabilities(callerAudioMaxSeconds = 3600, biasingMaxCount = 500)
        assertEquals(declared, RecognizerChoice.usable(ostt, declared))
        assertEquals(OsttTranscriber.Capabilities(3600, 0), RecognizerChoice.usable(other, declared))
    }

    @Test fun callerAudioCapability() {
        assertFalse(RecognizerChoice.takesCallerAudio(null))
        assertFalse(RecognizerChoice.takesCallerAudio(Bundle()))
        assertTrue(RecognizerChoice.takesCallerAudio(Bundle().apply { putInt(OsttTranscriber.META_CALLER_AUDIO_MAX_SECONDS, 60) }))
    }

    @Test fun onlyRecognisersThatTakeTheRecordingAreOffered() {
        install(ostt, callerAudio = true)
        install(other, callerAudio = true, label = "Example STT")
        install(ComponentName("com.example.records.itself", "com.example.records.itself.Service"), callerAudio = false)
        val offered = RecognizerChoice.others(context)
        // OSTT is the default entry of its own, not part of this list
        assertEquals(listOf(other), offered.map { it.component })
        assertEquals("Example STT", offered.single().label)
    }

    @Test fun defaultIsOsttAndAChoiceIsUsedWhileItIsThere() {
        install(ostt, callerAudio = true)
        install(other, callerAudio = true)
        assertEquals(ostt, RecognizerChoice.component(context))
        context.prefs().edit(commit = true) { putString(Settings.PREF_DICTATION_RECOGNIZER, RecognizerChoice.value(other)) }
        assertEquals(other, RecognizerChoice.component(context))
        shadowOf(context.packageManager).removePackage(other.packageName)
        assertEquals(ostt, RecognizerChoice.component(context))
    }
}
