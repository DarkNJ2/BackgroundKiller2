package com.example.backgroundkiller

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private val selected = linkedSetOf<String>()
    private val protected = setOf(
        "com.android.systemui", "com.android.phone", "com.android.server.telecom",
        "com.android.providers.telephony", "com.android.providers.contacts",
        "com.android.settings", "com.google.android.gms", "com.google.android.gsf",
        "com.android.permissioncontroller", "com.miui.securitycenter",
        "com.miui.home", "com.android.launcher3"
    )
    private val permissionRequest = 71

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 32, 28, 24) }
        root.addView(TextView(this).apply { text = "Background Killer"; textSize = 26f })
        root.addView(TextView(this).apply {
            text = "Выбирай только приложения, которые не должны работать в фоне. Системные пакеты исключены."
            textSize = 14f; setPadding(0, 10, 0, 18)
        })
        val status = TextView(this).apply { text = shizukuStatus(); textSize = 14f }
        root.addView(status)
        val ask = Button(this).apply { text = "Подключить Shizuku"; setOnClickListener { requestShizuku(); status.text = shizukuStatus() } }
        root.addView(ask)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != packageName && (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }
        val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
        selected.addAll(prefs.getStringSet("selected", emptySet()).orEmpty())
        for (app in apps) {
            val pkg = app.packageName
            val cb = CheckBox(this).apply {
                text = "${packageManager.getApplicationLabel(app)}\n$pkg"
                textSize = 14f
                isEnabled = pkg !in protected
                isChecked = pkg in selected
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(pkg) else selected.remove(pkg)
                    prefs.edit().putStringSet("selected", selected.toSet()).apply()
                }
            }
            list.addView(cb)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Button(this).apply { text = "Остановить выбранные"; setOnClickListener {
            if (selected.isEmpty()) Toast.makeText(this@MainActivity, "Сначала выбери приложения", Toast.LENGTH_SHORT).show()
            else stopSelected()
        } })
        root.addView(Button(this).apply { text = "Автостоп при выключении экрана: ВКЛ/ВЫКЛ"; setOnClickListener {
            val i = Intent(this@MainActivity, AutoStopService::class.java)
            if (getSharedPreferences("prefs", MODE_PRIVATE).getBoolean("auto", false)) {
                stopService(i); getSharedPreferences("prefs", MODE_PRIVATE).edit().putBoolean("auto", false).apply()
                text = "Включить автостоп при выключении экрана"
            } else {
                startForegroundService(i); getSharedPreferences("prefs", MODE_PRIVATE).edit().putBoolean("auto", true).apply()
                text = "Выключить автостоп при выключении экрана"
            }
        } })
        setContentView(root)
    }

    private fun shizukuStatus() = when {
        !Shizuku.pingBinder() -> "Shizuku не запущен"
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> "Shizuku подключён · UID ${Shizuku.getUid()}"
        else -> "Shizuku найден, требуется разрешение"
    }

    private fun requestShizuku() {
        if (!Shizuku.pingBinder()) { Toast.makeText(this, "Запусти Shizuku", Toast.LENGTH_LONG).show(); return }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(permissionRequest)
    }

    private fun stopSelected() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            requestShizuku(); return
        }
        try {
            val args = Shizuku.UserServiceArgs(ComponentName(this, ShizukuUserService::class.java))
                .daemon(false).processNameSuffix("backgroundkiller").debuggable(BuildConfig.DEBUG).version(1)
            val conn = object : android.content.ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: android.os.IBinder?) {
                    try {
                        val api = IBackgroundService.Stub.asInterface(binder)
                        val result = api.forceStopPackages(selected.toTypedArray())
                        runOnUiThread { Toast.makeText(this@MainActivity, result, Toast.LENGTH_LONG).show() }
                    } catch (t: Throwable) { runOnUiThread { Toast.makeText(this@MainActivity, t.message, Toast.LENGTH_LONG).show() } }
                    Shizuku.unbindUserService(args, this, true)
                }
                override fun onServiceDisconnected(name: ComponentName?) {}
            }
            Shizuku.bindUserService(args, conn)
        } catch (t: Throwable) { Toast.makeText(this, "Ошибка Shizuku: ${t.message}", Toast.LENGTH_LONG).show() }
    }
}
