package com.v2plus.app.handler

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.v2plus.app.AppConfig
import com.v2plus.app.R
import com.v2plus.app.dto.SubscriptionUpdateResult
import com.v2plus.app.util.MessageUtil

object SubscriptionUpdater {

    class UpdateTask(context: Context, params: WorkerParameters) :
        CoroutineWorker(context, params) {

        private val notificationManager = NotificationManagerCompat.from(applicationContext)
        private val notification =
            NotificationCompat.Builder(applicationContext, AppConfig.SUBSCRIPTION_UPDATE_CHANNEL)
                .setWhen(0)
                .setTicker("Update")
                .setContentTitle(context.getString(R.string.title_pref_auto_update_subscription))
                .setSmallIcon(R.drawable.ic_stat_name)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        /**
         * Performs the subscription update work.
         * @return The result of the work.
         */
        @SuppressLint("MissingPermission")
        override suspend fun doWork(): Result {
            Log.i(AppConfig.TAG, "subscription automatic update starting")

            val subs = MmkvManager.decodeSubscriptions().filter { it.subscription.autoUpdate }

            var loadedProfiles = 0
            var aggregate = SubscriptionUpdateResult()
            for (sub in subs) {
                val subItem = sub.subscription

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    notification.setChannelId(AppConfig.SUBSCRIPTION_UPDATE_CHANNEL)
                    val channel =
                        NotificationChannel(
                            AppConfig.SUBSCRIPTION_UPDATE_CHANNEL,
                            AppConfig.SUBSCRIPTION_UPDATE_CHANNEL_NAME,
                            NotificationManager.IMPORTANCE_MIN
                        )
                    notificationManager.createNotificationChannel(channel)
                }
                notificationManager.notify(3, notification.build())
                Log.i(AppConfig.TAG, "subscription automatic update: ---${subItem.remarks}")
                val update = AngConfigManager.updateConfigViaSub(sub)
                aggregate += update
                loadedProfiles += update.configCount
                notification.setContentText("Updating ${subItem.remarks}")
            }
            notificationManager.cancel(3)
            if (loadedProfiles > 0) {
                MmkvManager.ensureValidSelectedServer()
                MessageUtil.sendMsg2UI(applicationContext, AppConfig.MSG_RELOAD_SERVER_LIST, "")
            }
            return if (aggregate.failureCount > 0 && aggregate.successCount == 0) {
                Result.retry()
            } else {
                Result.success()
            }
        }
    }
}