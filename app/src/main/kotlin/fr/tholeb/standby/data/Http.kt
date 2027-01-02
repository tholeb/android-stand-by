package fr.tholeb.standby.data

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException

/** What [parse] reads at [url], or null if there is no answer or none that makes sense. */
internal suspend fun <T> fetch(url: String, parse: (json: String) -> T): T? = withContext(Dispatchers.IO) {
    try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "StandBy") // Android's own tells the phone's model
        try {
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        Log.w("StandBy", "No answer from ${URL(url).host}", e)
        null
    } catch (e: JSONException) {
        Log.w("StandBy", "Unreadable answer from ${URL(url).host}", e)
        null
    }
}
