package fr.tholeb.standby

import android.content.Context
import androidx.core.content.edit
import fr.tholeb.standby.core.NightMode
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.LeftWidget
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.SettingsStore
import fr.tholeb.standby.data.eventStart
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DataTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test fun `settings survive a restart`() {
        val custom = Settings(
            true, NightMode.Always, Accent.Mint, Page.Clocks, ClockStyle.World, LeftWidget.Battery, RightWidget.Media,
            listOf("content://a", "content://b"),
        )
        SettingsStore(context).update { custom }
        assertEquals(custom, SettingsStore(context).state.value)
    }

    @Test fun `first launch and unknown values fall back to the defaults`() {
        assertEquals(Settings(), SettingsStore(context).state.value)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putString("Accent", "Removed") }
        assertEquals(Accent.Orange, SettingsStore(context).state.value.accent)
    }

    @Test fun `an all-day event keeps its date west of Greenwich`() {
        val newYork = ZoneId.of("America/New_York")
        val millis = Instant.parse("2027-01-02T00:00:00Z").toEpochMilli()
        assertEquals(ZonedDateTime.of(2027, 1, 2, 0, 0, 0, 0, newYork), eventStart(millis, allDay = true, newYork))
        assertEquals(ZonedDateTime.of(2027, 1, 1, 19, 0, 0, 0, newYork), eventStart(millis, allDay = false, newYork))
    }
}
