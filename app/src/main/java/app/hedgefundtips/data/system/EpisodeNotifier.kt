package app.hedgefundtips.data.system

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.hedgefundtips.MainActivity
import app.hedgefundtips.R
import app.hedgefundtips.domain.episodes.EpisodeNotice
import app.hedgefundtips.domain.insights.HeadwindNotice
import app.hedgefundtips.ui.navigation.EPISODE_DEEP_LINK_BASE
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Shows local notifications. Behind an interface so the logic around it is testable without Android. */
interface EpisodeNotifier {
    fun showNewEpisode(notice: EpisodeNotice)

    fun showHeadwind(notice: HeadwindNotice)
}

class AndroidEpisodeNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : EpisodeNotifier {
    override fun showNewEpisode(notice: EpisodeNotice) {
        val text = if (notice.heldTickers.isEmpty()) {
            context.getString(R.string.notification_new_episode_text)
        } else {
            context.getString(R.string.notification_tom_mentioned, notice.heldTickers.joinToString(", "))
        }
        post(
            channel = CHANNEL_NEW_EPISODES to R.string.channel_new_episodes,
            id = NOTIFICATION_ID_BASE + notice.number,
            episode = notice.number,
            content = Content(title = notice.title, text = text, lockScreenTitle = notice.title),
        )
    }

    override fun showHeadwind(notice: HeadwindNotice) {
        // Reports what Tom said, never advice: "Tom was negative on AAA" / "on semiconductors (BBB)".
        val lines = notice.headwinds.map {
            if (it.sector == null) {
                context.getString(R.string.notification_headwind_ticker, it.ticker)
            } else {
                context.getString(R.string.notification_headwind_sector, it.sector, it.ticker)
            }
        }
        post(
            channel = CHANNEL_HEADWINDS to R.string.channel_headwinds,
            id = HEADWIND_ID_BASE + notice.number,
            episode = notice.number,
            content = Content(
                title = context.getString(
                    R.string.notification_headwind_title,
                    notice.headwinds.joinToString { it.ticker },
                ),
                text = lines.joinToString("\n"),
                lockScreenTitle = context.getString(R.string.channel_headwinds),
            ),
        )
    }

    /** The lock screen shows only [Content.lockScreenTitle]: held tickers stay behind the unlock. */
    private data class Content(val title: String, val text: String, val lockScreenTitle: String)

    private fun post(channel: Pair<String, Int>, id: Int, episode: Int, content: Content) {
        // The app works without the permission; then there is simply no notification.
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(channel.first, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(channel.second))
                .build(),
        )
        val lockScreenVersion = NotificationCompat.Builder(context, channel.first)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.lockScreenTitle)
            .build()
        val notification = NotificationCompat.Builder(context, channel.first)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.text))
            .setContentIntent(openEpisode(context, episode))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(lockScreenVersion)
            .build()
        manager.notify(id, notification)
    }

    companion object {
        const val CHANNEL_NEW_EPISODES = "new_episodes"
        const val CHANNEL_HEADWINDS = "headwind_alerts"
        private const val NOTIFICATION_ID_BASE = 10_000
        private const val HEADWIND_ID_BASE = 20_000

        /** An explicit intent to MainActivity, so no other app can use this link (see spec). */
        fun openEpisode(context: Context, number: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("$EPISODE_DEEP_LINK_BASE/$number"))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            return PendingIntent.getActivity(
                context,
                number,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
