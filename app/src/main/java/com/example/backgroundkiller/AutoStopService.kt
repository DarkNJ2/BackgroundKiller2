package com.example.backgroundkiller

import android.app.*
import android.content.*
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import rikka.shizuku.Shizuku

/** Keeps a user-visible foreground service to receive screen-off events while enabled. */
class AutoStopService : Service() {
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                // Screen-off mode uses the same user-selected package list stored by a future settings UI.
                // This alpha intentionally does not guess packages or stop apps without explicit selection.
                val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
                val packages = prefs.getStringSet("selected", emptySet()).orEmpty().toTypedArray()
                if (packages.isNotEmpty()) forceStop(packages)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val channel = "bk_auto"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel, "Background Killer", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, channel)
            .setContentTitle("Background Killer активен")
            .setContentText("Автостоп выбранных приложений при выключении экрана")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1001, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1001, notification)
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, filter)
    }

    private fun forceStop(packages: Array<String>) {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        try {
            val args = Shizuku.UserServiceArgs(ComponentName(this, ShizukuUserService::class.java))
                .daemon(false).processNameSuffix("backgroundkiller").debuggable(BuildConfig.DEBUG).version(1)
            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                    try { IBackgroundService.Stub.asInterface(binder).forceStopPackages(packages) } catch (_: Throwable) {}
                    Shizuku.unbindUserService(args, this, true)
                }
                override fun onServiceDisconnected(name: ComponentName?) {}
            }
            Shizuku.bindUserService(args, conn)
        } catch (_: Throwable) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { try { unregisterReceiver(receiver) } catch (_: Throwable) {}; super.onDestroy() }
}
