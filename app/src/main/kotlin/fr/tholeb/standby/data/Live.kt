package fr.tholeb.standby.data

import android.Manifest
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.provider.CalendarContract.Instances
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

data class Battery(val percent: Int, val charging: Boolean, val wireless: Boolean = false)

data class AgendaEvent(val title: String, val start: ZonedDateTime, val allDay: Boolean, val argb: Int)

/** Emits [read] at once, then again on every broadcast of [actions]. */
fun <T> Context.broadcasts(vararg actions: String, read: (Intent?) -> T): Flow<T> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(read(intent))
        }
    }
    val filter = IntentFilter().apply { actions.forEach(::addAction) }
    val sticky = ContextCompat.registerReceiver(this@broadcasts, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(read(sticky))
    awaitClose { unregisterReceiver(receiver) }
}

fun Context.battery(): Flow<Battery> = broadcasts(Intent.ACTION_BATTERY_CHANGED) { intent ->
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val source = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    Battery(level * 100 / scale, charging = source != 0, wireless = source == BatteryManager.BATTERY_PLUGGED_WIRELESS)
}

fun Context.nextAlarm(): Flow<ZonedDateTime?> = broadcasts(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) {
    getSystemService(AlarmManager::class.java).nextAlarmClock
        ?.let { Instant.ofEpochMilli(it.triggerTime).atZone(ZoneId.systemDefault()) }
}

fun Context.ambientLux(): Flow<Float> = callbackFlow {
    val sensors = getSystemService(SensorManager::class.java)
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            trySend(event.values[0])
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }
    sensors.getDefaultSensor(Sensor.TYPE_LIGHT)
        ?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
    awaitClose { sensors.unregisterListener(listener) }
}

fun Context.hasCalendarAccess() = checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/** Events that are not over yet, today and tomorrow. */
fun Context.agenda(): Flow<List<AgendaEvent>> = flow {
    while (true) {
        emit(if (hasCalendarAccess()) readAgenda(ZonedDateTime.now()) else emptyList())
        delay(5.minutes)
    }
}.flowOn(Dispatchers.IO)

private fun Context.readAgenda(now: ZonedDateTime): List<AgendaEvent> {
    val begin = now.toInstant().toEpochMilli()
    val end = now.toLocalDate().plusDays(2).atStartOfDay(now.zone).toInstant().toEpochMilli()
    val uri = Instances.CONTENT_URI.buildUpon().appendPath("$begin").appendPath("$end").build()
    val columns = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.ALL_DAY, Instances.DISPLAY_COLOR)
    return contentResolver.query(uri, columns, "${Instances.VISIBLE} = 1", null, Instances.BEGIN)?.use { rows ->
        buildList {
            while (rows.moveToNext()) {
                val allDay = rows.getInt(2) == 1
                add(AgendaEvent(rows.getString(0).orEmpty(), eventStart(rows.getLong(1), allDay, now.zone), allDay, rows.getInt(3)))
            }
        }
    }.orEmpty()
}

/** The provider stores all-day events at midnight UTC, whatever the local zone. */
internal fun eventStart(millis: Long, allDay: Boolean, zone: ZoneId): ZonedDateTime {
    val instant = Instant.ofEpochMilli(millis)
    return if (allDay) LocalDate.ofInstant(instant, ZoneOffset.UTC).atStartOfDay(zone) else instant.atZone(zone)
}

/** Null when the photo was deleted or can no longer be read. */
suspend fun Context.loadPhoto(uri: String, maxSide: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri.toUri())) { decoder, info, _ ->
            decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / maxSide).coerceAtLeast(1))
        }.asImageBitmap()
    } catch (e: IOException) {
        Log.w("StandBy", "Unreadable photo", e)
        null
    } catch (e: SecurityException) {
        Log.w("StandBy", "Photo access revoked", e)
        null
    }
}
