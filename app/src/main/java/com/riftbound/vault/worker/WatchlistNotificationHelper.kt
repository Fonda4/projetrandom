package com.riftbound.vault.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.riftbound.vault.MainActivity
import com.riftbound.vault.R
import com.riftbound.vault.data.repository.TriggeredWatchlistAlert
import com.riftbound.vault.domain.model.CurrencyPreference

object WatchlistNotificationHelper {

    private const val CHANNEL_ID = "riftbound_watchlist_alerts"
    private const val CHANNEL_NAME = "Alertes de prix"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyTriggeredAlerts(context: Context, alerts: List<TriggeredWatchlistAlert>) {
        if (alerts.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationManager = NotificationManagerCompat.from(context)
        val first = alerts.first()
        val currency = CurrencyPreference.fromCode(first.currency)
        val title = if (alerts.size == 1) {
            "Alerte prix : ${first.card.name}"
        } else {
            "${alerts.size} alertes prix déclenchées"
        }
        val body = if (alerts.size == 1) {
            "Actuel ${currency.format(first.currentPrice)} (${first.direction.symbol} ${currency.format(first.targetPrice)})"
        } else {
            alerts.take(3).joinToString(", ") {
                val c = CurrencyPreference.fromCode(it.currency)
                "${it.card.name} (${c.format(it.currentPrice)})"
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            notificationManager.notify(ALERT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored if permission was revoked concurrently.
        }
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications lorsque le prix d'une carte surveillée atteint votre seuil."
            }
            manager.createNotificationChannel(channel)
        }
    }

    private const val ALERT_NOTIFICATION_ID = 2042
}
