package fr.tholeb.standby

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.canDrawOverlays
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import fr.tholeb.standby.core.Update
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.checkUpdate
import fr.tholeb.standby.data.hasCalendarAccess
import fr.tholeb.standby.data.hasNoticeAccess
import fr.tholeb.standby.data.hasWeatherAccess
import fr.tholeb.standby.data.installedVersion
import fr.tholeb.standby.ui.Access
import fr.tholeb.standby.ui.SettingsActions
import fr.tholeb.standby.ui.SettingsScreen
import fr.tholeb.standby.watch.WatcherService
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    private var access by mutableStateOf(emptySet<Access>())
    private var update by mutableStateOf<Update>(Update.Checking)
    private val version by lazy { installedVersion() }

    private val askPermission = registerForActivityResult(RequestPermission()) { access = granted() }
    private val pickPhotos = registerForActivityResult(PickMultipleVisualMedia(MAX_PHOTOS), ::keepPhotos)

    private val homeWidget by lazy { HomeWidgetPicker(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        homeWidget // registers for its result before the activity starts
        val actions = SettingsActions(
            start = { startActivity(StandbyActivity.manual(this)) },
            change = ::change,
            ask = ::ask,
            pickPhotos = { pickPhotos.launch(PickVisualMediaRequest(ImageOnly)) },
            chooseHome = { homeWidget.choose() },
            checkUpdate = ::checkUpdate,
            download = { startActivity(Intent(Intent.ACTION_VIEW, it.toUri())) }, // the browser downloads and installs it
        )
        setContent {
            val settings by app.settings.state.collectAsStateWithLifecycle()
            SettingsScreen(settings, access, actions, version, update)
        }
    }

    override fun onStart() {
        super.onStart()
        if (update !is Update.Available) checkUpdate()
    }

    private fun checkUpdate() {
        update = Update.Checking
        lifecycleScope.launch { update = checkUpdate(version) }
    }

    /** Most of these are granted in system screens, so look again on the way back. */
    override fun onResume() {
        super.onResume()
        access = granted()
        WatcherService.sync(this)
    }

    @Deprecated("AppWidgetHost reports its configuration only this way")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        homeWidget.onConfigured(requestCode, resultCode)
    }

    private fun change(change: Settings.() -> Settings) {
        val before = app.settings.state.value
        app.settings.update(change)
        if (before.autoStart == app.settings.state.value.autoStart) return
        WatcherService.sync(this)
        if (!before.autoStart) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @SuppressLint("BatteryLife") // the watcher must outlive One UI's app sleeping
    private fun ask(access: Access) {
        val self = "package:$packageName".toUri()
        when (access) {
            Access.Overlay -> startActivity(Intent(ACTION_MANAGE_OVERLAY_PERMISSION, self))
            Access.Battery -> startActivity(Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, self))
            Access.Notices -> startActivity(Intent(ACTION_NOTIFICATION_LISTENER_SETTINGS))
            Access.Weather -> askPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            Access.Calendar -> askPermission.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    /** Takes lasting access to the new photos and gives back the old ones. */
    private fun keepPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return // cancelled
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        uris.forEach { contentResolver.takePersistableUriPermission(it, read) }
        contentResolver.persistedUriPermissions.map { it.uri }.filter { it !in uris }
            .forEach { contentResolver.releasePersistableUriPermission(it, read) }
        app.settings.update { it.copy(photos = uris.map(Uri::toString)) }
    }

    private companion object {
        const val MAX_PHOTOS = 100
    }
}

private fun Context.granted(): Set<Access> = Access.entries.filterTo(mutableSetOf()) {
    when (it) {
        Access.Overlay -> canDrawOverlays(this)
        Access.Battery -> getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        Access.Notices -> hasNoticeAccess()
        Access.Weather -> hasWeatherAccess()
        Access.Calendar -> hasCalendarAccess()
    }
}
