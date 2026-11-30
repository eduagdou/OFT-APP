package com.example.oftapp.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.oftapp.MainActivity
import com.example.oftapp.R

object NotificationHelper {
    const val CHANNEL_ID = "oftapp_examenes"

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Exámenes oftalmológicos",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Nuevos resultados y cambios de exámenes clínicos"
                enableVibration(true)
            }
            context.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
    }

    fun mostrarNotificacionExamen(
        context: Context,
        titulo: String,
        mensaje: String,
        examenId: Int
    ) {
        crearCanal(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("examenId", examenId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            examenId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(mensaje)
            .setStyle(NotificationCompat.BigTextStyle().bigText(mensaje))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(examenId, notification)
        } catch (_: SecurityException) {
            // Android 13+: el permiso POST_NOTIFICATIONS puede no estar concedido.
        }
    }
}
