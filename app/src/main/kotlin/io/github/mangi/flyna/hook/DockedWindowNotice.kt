package io.github.mangi.flyna.hook

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import io.github.mangi.flyna.BuildConfig

/** 由 system_server 使用系统上下文发布。所有通知操作都在窗口管理锁之外执行。 */
internal class DockedWindowNotice(
    private val context: Context,
    onStop: (Int) -> Unit,
) {
    private val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
    private val posted = mutableSetOf<Int>()

    init {
        context.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action != STOP) return
                    val session = intent.identifier?.toIntOrNull() ?: return
                    if (session in posted) onStop(session)
                }
            },
            IntentFilter(STOP),
            Context.RECEIVER_NOT_EXPORTED,
        )
    }

    // 通知由系统框架的 NotificationManager 发布，Flyna 设置应用不发送通知。
    @SuppressLint("NotificationPermission", "MissingPermission")
    fun show(session: Int, packageName: String): Boolean {
        if (session in posted) return true
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Flyna 贴边小窗", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false

        val stop = PendingIntent.getBroadcast(
            context, session,
            Intent(STOP).setPackage(context.packageName).setIdentifier(session.toString()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val action = Notification.Action.Builder(null, "停止前台运行", stop)
            .setAuthenticationRequired(false)
            .build()
        val label = try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString().lineSequence().first().take(40)
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            "贴边小窗"
        }
        fun notice(name: String) = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Flyna · ${name}正在前台运行")
            .setContentText("锁屏后继续运行，点按下方按钮可停止本次运行")
            .setCategory(Notification.CATEGORY_STATUS)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setDeleteIntent(stop)
            .addAction(action)

        val notification = notice(label)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(notice("贴边小窗").build())
            .build()
        manager.notify(CHANNEL, session, notification)
        posted += session
        return true
    }

    fun dismissExcept(active: Set<Int>) {
        for (session in posted - active) {
            manager.cancel(CHANNEL, session)
            posted.remove(session)
        }
    }

    private companion object {
        const val CHANNEL = "${BuildConfig.APPLICATION_ID}.docked"
        const val STOP = "${BuildConfig.APPLICATION_ID}.action.STOP_DOCKED"
    }
}
