// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.app.ActivityManager.RunningAppProcessInfo
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SystemBroadcastReceiverTest {
    /** The boot broadcast Android 15+ sends to a freshly started app must not close the screen the user opened. */
    @Test fun processWithAScreenIsNotKilled() {
        assertFalse(SystemBroadcastReceiver.shouldKillProcess(false, RunningAppProcessInfo.IMPORTANCE_FOREGROUND))
        assertFalse(SystemBroadcastReceiver.shouldKillProcess(false, RunningAppProcessInfo.IMPORTANCE_VISIBLE))
        // as before: a background process of a keyboard that is not in use goes away, the current keyboard stays
        assertTrue(SystemBroadcastReceiver.shouldKillProcess(false, RunningAppProcessInfo.IMPORTANCE_CACHED))
        assertTrue(SystemBroadcastReceiver.shouldKillProcess(false, RunningAppProcessInfo.IMPORTANCE_SERVICE))
        assertFalse(SystemBroadcastReceiver.shouldKillProcess(true, RunningAppProcessInfo.IMPORTANCE_CACHED))
    }
}
