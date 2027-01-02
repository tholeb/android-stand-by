package fr.tholeb.standby.watch

import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import fr.tholeb.standby.IncomingNotice
import fr.tholeb.standby.app
import fr.tholeb.standby.core.Notice
import kotlinx.coroutines.flow.update

/** Also what entitles the app to read the active media sessions. */
class NoticeListener : NotificationListenerService() {
    override fun onListenerConnected() {
        activeNotifications.orEmpty().forEach(::follow)
    }

    override fun onListenerDisconnected() {
        app.timers.value = emptyMap()
    }

    private fun follow(sbn: StatusBarNotification) {
        val timer = phoneTimer(sbn)
        app.timers.update { if (timer == null) it - sbn.key else it + (sbn.key to timer) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankings: RankingMap) {
        follow(sbn)
        if (isWorthShowing(sbn, rankings)) app.incoming.value = sbn.toIncoming()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        app.timers.update { it - sbn.key }
        app.incoming.update { shown -> shown?.takeIf { it.notice.key != sbn.key } }
    }

    /** Skips ongoing, silent and grouped-summary notifications, and whatever Do Not Disturb holds back. */
    private fun isWorthShowing(sbn: StatusBarNotification, rankings: RankingMap): Boolean {
        val ranking = Ranking()
        return sbn.isClearable &&
            sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 &&
            rankings.getRanking(sbn.key, ranking) &&
            ranking.importance >= NotificationManager.IMPORTANCE_DEFAULT &&
            ranking.matchesInterruptionFilter()
    }

    private fun StatusBarNotification.toIncoming(): IncomingNotice {
        val info = try {
            packageManager.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null // posted from another profile
        }
        val extras = notification.extras
        return IncomingNotice(
            Notice(
                key = key,
                app = info?.loadLabel(packageManager)?.toString() ?: packageName,
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                public = notification.visibility == Notification.VISIBILITY_PUBLIC,
            ),
            icon = info?.loadIcon(packageManager)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap(),
        )
    }

    private companion object {
        const val ICON_PX = 256
    }
}
