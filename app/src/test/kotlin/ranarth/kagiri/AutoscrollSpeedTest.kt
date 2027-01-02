package ranarth.kagiri

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.MAX_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.MIN_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.autoscrollDeltaPx
import ranarth.kagiri.core.normalizeAutoscrollSpeedDpPerSec

@RunWith(RobolectricTestRunner::class)
class AutoscrollSpeedTest {
    @Test
    fun speedsDefaultTo40AndClampToRange() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)
            .edit()
            .remove("novel_autoscroll_speed_dp_per_sec")
            .remove("manga_autoscroll_speed_dp_per_sec")
            .commit()

        val store = KagiriSettingsStore(context)
        assertEquals(40, DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC)
        assertEquals(40, store.novelAutoscrollSpeedDpPerSec)
        assertEquals(40, store.mangaAutoscrollSpeedDpPerSec)

        store.novelAutoscrollSpeedDpPerSec = 1
        store.mangaAutoscrollSpeedDpPerSec = 10_000
        val reopened = KagiriSettingsStore(context)
        assertEquals(MIN_AUTOSCROLL_SPEED_DP_PER_SEC, reopened.novelAutoscrollSpeedDpPerSec)
        assertEquals(MAX_AUTOSCROLL_SPEED_DP_PER_SEC, reopened.mangaAutoscrollSpeedDpPerSec)

        assertEquals(10, normalizeAutoscrollSpeedDpPerSec(-5))
        assertEquals(40, normalizeAutoscrollSpeedDpPerSec(40))
        assertEquals(200, normalizeAutoscrollSpeedDpPerSec(201))
    }

    @Test
    fun deltaScalesWithDensityAndElapsedTime() {
        assertEquals(110f, autoscrollDeltaPx(40, 2.75f, 1_000_000_000L), 0.001f)
        assertEquals(55f, autoscrollDeltaPx(40, 2.75f, 500_000_000L), 0.001f)
        assertEquals(0f, autoscrollDeltaPx(40, 2.75f, 0L), 0.001f)
        assertEquals(0f, autoscrollDeltaPx(40, 0f, 1_000_000_000L), 0.001f)
        assertEquals(
            MAX_AUTOSCROLL_SPEED_DP_PER_SEC * 2f,
            autoscrollDeltaPx(10_000, 2f, 1_000_000_000L),
            0.001f,
        )
    }
}
