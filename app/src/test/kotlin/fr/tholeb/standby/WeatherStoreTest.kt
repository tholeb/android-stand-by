package fr.tholeb.standby

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.core.WeatherGap
import fr.tholeb.standby.data.WeatherStore
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock

/** What the weather page has to show, from what the phone and the service answer. */
@RunWith(RobolectricTestRunner::class)
class WeatherStoreTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val locations = shadowOf(context.getSystemService(LocationManager::class.java))
    private val sunny = listOf(HourForecast(Instant.now(), 20, Sky.Clear, day = true))
    private var answer: List<HourForecast>? = sunny
    private var requests = 0
    private val store = WeatherStore(context) { requests++; answer }

    @Before fun somewhere() {
        shadowOf(context).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        locations.setLocationEnabled(true)
        locations.setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
        locations.simulateLocation(Location(LocationManager.FUSED_PROVIDER).apply {
            latitude = 48.9
            longitude = 2.3
            accuracy = 2_000f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        })
    }

    private fun refresh() = runBlocking { store.refresh() }

    private fun assertGap(gap: WeatherGap, requests: Int) {
        assertEquals(gap, store.state.value.gap)
        assertEquals(requests, this.requests)
    }

    @Test fun `it starts out searching`() = assertGap(WeatherGap.Searching, requests = 0)

    @Test fun `it finds the forecast`() {
        refresh()
        assertEquals(sunny, store.state.value.hours)
    }

    @Test fun `it says when it is not allowed, and sends nothing`() {
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        refresh()
        assertGap(WeatherGap.NotAllowed, requests = 0)
    }

    @Test fun `it says when the location is off`() {
        locations.setLocationEnabled(false)
        refresh()
        assertGap(WeatherGap.LocationOff, requests = 0)
    }

    @Test fun `it says when the phone does not know where it is`() {
        locations.removeProvider(LocationManager.FUSED_PROVIDER)
        refresh()
        assertGap(WeatherGap.NoLocation, requests = 0)
    }

    @Test fun `it says when the service does not answer`() {
        answer = null
        refresh()
        assertGap(WeatherGap.Unreachable, requests = 1)
    }

    @Test fun `a failure keeps the last forecast`() {
        refresh()
        answer = null
        refresh()
        assertEquals(sunny, store.state.value.hours)
    }

    private fun open() = runBlocking { withTimeoutOrNull(300) { store.keepFresh() } }

    @Test fun `opening again soon reuses the forecast, later it asks anew`() {
        open()
        open()
        assertEquals(1, requests)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(31))
        open()
        assertEquals(2, requests)
    }

    @Test fun `opening again after a failure asks at once`() {
        answer = null
        open()
        answer = sunny
        open()
        assertEquals(sunny, store.state.value.hours)
    }
}
