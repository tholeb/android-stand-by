package fr.tholeb.standby

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri

private const val GOOGLE_HOME = "com.google.android.apps.chromecast.app"
private const val CONFIGURE = 1

/** Google Home's own widget, filling the page. Null once its app is gone. */
fun Context.homePage(widget: Int): (@Composable () -> Unit)? {
    val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widget) ?: return null
    return {
        BoxWithConstraints(Modifier.fillMaxSize().padding(24.dp)) {
            val size = SizeF(maxWidth.value, maxHeight.value)
            AndroidView(
                factory = { context ->
                    app.widgetHost.createView(context, widget, info).apply { updateAppWidgetSize(Bundle.EMPTY, listOf(size)) }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Lets the user pick one of Google Home's widgets. Create it with the activity. */
class HomeWidgetPicker(private val activity: ComponentActivity) {
    private val widgets = AppWidgetManager.getInstance(activity)
    private val host = activity.app.widgetHost
    private val askToBind = activity.registerForActivityResult(StartActivityForResult()) { result ->
        val widget = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0) ?: 0
        if (result.resultCode == Activity.RESULT_OK && widget != 0) keep(widget)
    }

    fun choose() {
        val offered = widgets.getInstalledProvidersForPackage(GOOGLE_HOME, null)
        if (offered.isEmpty()) return openStore()
        val none = activity.getString(R.string.home_remove)
        AlertDialog.Builder(activity)
            .setTitle(R.string.home)
            .setItems((offered.map { it.loadLabel(activity.packageManager) } + none).toTypedArray()) { _, index ->
                save(null)
                offered.getOrNull(index)?.let(::bind)
            }
            .show()
    }

    private fun openStore() = try {
        activity.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$GOOGLE_HOME".toUri()))
    } catch (_: ActivityNotFoundException) {
        activity.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$GOOGLE_HOME".toUri()))
    }

    private fun bind(provider: AppWidgetProviderInfo) {
        val widget = host.allocateAppWidgetId()
        if (widgets.bindAppWidgetIdIfAllowed(widget, provider.provider)) return keep(widget)
        askToBind.launch(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider),
        )
    }

    private fun keep(widget: Int) {
        save(widget)
        if (widgets.getAppWidgetInfo(widget)?.configure != null) {
            host.startAppWidgetConfigureActivityForResult(activity, widget, 0, CONFIGURE, null)
        }
    }

    /** Call from onActivityResult: giving up a required configuration gives up the widget. */
    fun onConfigured(requestCode: Int, resultCode: Int) {
        val widget = activity.app.settings.state.value.homeWidget
        if (requestCode != CONFIGURE || resultCode == Activity.RESULT_OK || widget == null) return
        val features = widgets.getAppWidgetInfo(widget)?.widgetFeatures ?: 0
        if (features and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0) save(null)
    }

    /** The saved widget is the only one the host keeps, which also clears whatever was abandoned halfway. */
    private fun save(widget: Int?) {
        activity.app.settings.update { it.copy(homeWidget = widget) }
        host.appWidgetIds.filter { it != widget }.forEach(host::deleteAppWidgetId)
    }
}
