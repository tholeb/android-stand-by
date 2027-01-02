package fr.tholeb.standby.data

import android.content.Context
import fr.tholeb.standby.core.Update
import fr.tholeb.standby.core.isNewer
import org.json.JSONObject

private const val PROJECT = "tholeb/android-stand-by"

/** A published version and its APK, if it is there already. */
internal data class Release(val version: String, val apk: String?)

fun Context.installedVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

internal suspend fun checkUpdate(
    installed: String,
    latest: suspend () -> Release? = { fetch("https://api.github.com/repos/$PROJECT/releases/latest", ::parseRelease) },
): Update {
    val release = latest() ?: return Update.Unreachable
    return if (release.apk != null && isNewer(release.version, installed)) Update.Available(release.version, release.apk) else Update.UpToDate
}

internal fun parseRelease(json: String): Release {
    val release = JSONObject(json)
    val files = release.getJSONArray("assets")
    val links = (0 until files.length()).map { files.getJSONObject(it).getString("browser_download_url") }
    return Release(
        version = release.getString("tag_name").removePrefix("v"),
        apk = links.find { it.startsWith("https://github.com/$PROJECT/releases/download/") && it.endsWith(".apk") },
    )
}
