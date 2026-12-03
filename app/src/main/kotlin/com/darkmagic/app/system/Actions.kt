package com.darkmagic.app.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import com.darkmagic.core.Orientation
import com.darkmagic.app.MainActivity
import com.darkmagic.app.R

object Actions {
    fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    /** Abre una pantalla de Ajustes; si el fabricante no la tiene, abre Ajustes general. */
    fun openSettings(context: Context, action: String, ownPackage: Boolean = false) {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (ownPackage) intent.data = Uri.parse("package:${context.packageName}")
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { toast(context, "No se pudo abrir Ajustes") }
        }
    }

    fun canWriteSettings(context: Context) = Settings.System.canWrite(context)

    fun requestWriteSettings(context: Context) =
        openSettings(context, Settings.ACTION_MANAGE_WRITE_SETTINGS, ownPackage = true)

    fun canControlDnd(context: Context) =
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun requestDnd(context: Context) = openSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    fun autoRotate(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1

    fun userRotation(context: Context): Int =
        Settings.System.getInt(context.contentResolver, Settings.System.USER_ROTATION, 0)

    fun setRotation(context: Context, auto: Boolean, rotation: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            val r = context.contentResolver
            Settings.System.putInt(r, Settings.System.USER_ROTATION, rotation)
            Settings.System.putInt(r, Settings.System.ACCELEROMETER_ROTATION, if (auto) 1 else 0)
        }.isSuccess
    }

    fun lockOrientation(context: Context, orientation: Orientation): Boolean = when (orientation) {
        Orientation.SYSTEM -> true
        Orientation.PORTRAIT -> setRotation(context, false, 0)
        Orientation.LANDSCAPE -> setRotation(context, false, 1)
    }

    private fun reminderIntent(context: Context) = PendingIntent.getBroadcast(
        context, 7, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Alarma inexacta: no necesita permiso de alarmas exactas ni servicio en segundo plano. */
    fun scheduleReminder(context: Context, minutes: Int) {
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + minutes * 60_000L,
            reminderIntent(context),
        )
    }

    fun cancelReminder(context: Context) =
        context.getSystemService(AlarmManager::class.java).cancel(reminderIntent(context))
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("reminders", "Recordatorios de juego", NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = android.app.Notification.Builder(context, "reminders")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Dark Magic: toma un descanso")
            .setContentText("Se cumplió el tiempo de tu recordatorio.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(1, notification) }
    }
}
