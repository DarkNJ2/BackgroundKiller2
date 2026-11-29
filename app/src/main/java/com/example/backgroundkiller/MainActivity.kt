
package com.example.backgroundkiller

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private val selected = linkedSetOf<String>()

    private val protected = setOf(
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.providers.contacts",
        "com.android.settings",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.permissioncontroller",
        "com.miui.securitycenter",
        "com.miui.home",
        "com.android.launcher3"
    )

    private val permissionRequest = 71

    private lateinit var appList: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var selectedText: TextView
    private lateinit var autoSwitch: Switch
    private lateinit var search: EditText

    private val apps by lazy {
        packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter {
                it.packageName != packageName &&
                (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0
            }
            .sortedBy {
                packageManager.getApplicationLabel(it).toString().lowercase()
            }
    }

    private val blue = Color.rgb(0, 122, 255)
    private val backgroundColor = Color.rgb(245, 245, 250)
    private val cardColor = Color.WHITE
    private val mainText = Color.rgb(28, 28, 30)
    private val secondaryText = Color.rgb(142, 142, 147)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        selected.addAll(
            getSharedPreferences("prefs", MODE_PRIVATE)
                .getStringSet("selected", emptySet()).orEmpty()
        )

        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
            setPadding(dp(18), dp(14), dp(18), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(8), dp(4), dp(16))
        }

        header.addView(label("Background Killer", 29f, mainText, true))
        header.addView(label(
            "Управление фоновыми приложениями",
            14f,
            secondaryText
        ).apply {
            setPadding(0, dp(5), 0, 0)
        })

        root.addView(header)

        val statusCard = card()
        statusCard.addView(label(
            "СОСТОЯНИЕ SHIZUKU", 12f, secondaryText, true
        ))

        statusText = label(shizukuStatus(), 16f, mainText, true).apply {
            setPadding(0, dp(8), 0, dp(12))
        }
        statusCard.addView(statusText)

        statusCard.addView(actionButton("Подключить Shizuku") {
            requestShizuku()
            refreshStatus()
        })

        root.addView(statusCard)

        val appHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(20), dp(4), dp(10))
        }

        appHeader.addView(
            label("Приложения", 21f, mainText, true),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        selectedText = label("Выбрано: ${selected.size}", 13f, blue, true)
        appHeader.addView(selectedText)
        root.addView(appHeader)

        search = EditText(this).apply {
            hint = "Поиск приложений"
            textSize = 15f
            setSingleLine(true)
            setTextColor(mainText)
            setHintTextColor(secondaryText)
            setPadding(dp(15), 0, dp(15), 0)
            background = rounded(Color.WHITE, 15)
        }

        root.addView(
            search,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                bottomMargin = dp(12)
            }
        )

        appList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(appList)
        }

        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        bottom.addView(actionButton("Остановить выбранные приложения") {
            if (selected.isEmpty()) {
                Toast.makeText(
                    this@MainActivity,
                    "Сначала выбери приложения",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                stopSelected()
            }
        })

        autoSwitch = Switch(this).apply {
            text = "Автостоп при выключении экрана"
            textSize = 14f
            setTextColor(mainText)
            isChecked = getSharedPreferences("prefs", MODE_PRIVATE)
                .getBoolean("auto", false)

            setOnCheckedChangeListener { _, checked ->
                val intent = Intent(
                    this@MainActivity,
                    AutoStopService::class.java
                )

                if (checked) {
                    try {
                        startForegroundService(intent)
                        getSharedPreferences("prefs", MODE_PRIVATE)
                            .edit().putBoolean("auto", true).apply()
                    } catch (t: Throwable) {
                        isChecked = false
                        Toast.makeText(
                            this@MainActivity,
                            "Не удалось включить автостоп: ${t.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    stopService(intent)
                    getSharedPreferences("prefs", MODE_PRIVATE)
                        .edit().putBoolean("auto", false).apply()
                }
            }
        }

        val autoCard = card()
        autoCard.addView(autoSwitch)
        autoCard.addView(label(
            "Выбранные приложения будут останавливаться при выключении экрана.",
            12f,
            secondaryText
        ).apply {
            setPadding(0, dp(5), 0, 0)
        })

        bottom.addView(autoCard, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(10)
        })

        root.addView(bottom)
        setContentView(root)

        renderApps()

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                renderApps(s?.toString().orEmpty())
            }

            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun renderApps(query: String = "") {
        appList.removeAllViews()

        val filtered = apps.filter {
            packageManager.getApplicationLabel(it).toString()
                .contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
        }

        for (app in filtered) {
            val pkg = app.packageName
            val name = packageManager.getApplicationLabel(app).toString()

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(cardColor, 14)
            }

            val icon = ImageView(this).apply {
                try {
                    setImageDrawable(packageManager.getApplicationIcon(app))
                } catch (_: Exception) {
                    setImageResource(android.R.drawable.sym_def_app_icon)
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }

            row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))

            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(5), 0)
            }

            texts.addView(label(name, 15f, mainText, true))
            texts.addView(label(pkg, 10f, secondaryText))

            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))

            val check = CheckBox(this).apply {
                buttonTintList =
                    android.content.res.ColorStateList.valueOf(blue)
                isEnabled = pkg !in protected
                isChecked = pkg in selected

                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(pkg)
                    else selected.remove(pkg)

                    getSharedPreferences("prefs", MODE_PRIVATE)
                        .edit()
                        .putStringSet("selected", selected.toSet())
                        .apply()

                    updateSelectedCount()
                }
            }

            row.addView(check)

            appList.addView(
                row,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(7)
                }
            )
        }

        if (filtered.isEmpty()) {
            appList.addView(
                label("Приложения не найдены", 14f, secondaryText).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(25), 0, dp(25))
                }
            )
        }
    }

    private fun updateSelectedCount() {
        selectedText.text = "Выбрано: ${selected.size}"
    }

    private fun refreshStatus() {
        statusText.text = shizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    private fun shizukuStatus(): String {
        return when {
            !Shizuku.pingBinder() -> "Shizuku не запущен"
            Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED ->
                "Подключение активно"
            else -> "Нужно разрешение Shizuku"
        }
    }

    private fun requestShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(
                this,
                "Сначала запусти Shizuku",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (Shizuku.checkSelfPermission() !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Shizuku.requestPermission(permissionRequest)
        }
    }

    private fun stopSelected() {
        if (!Shizuku.pingBinder() ||
            Shizuku.checkSelfPermission() !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestShizuku()
            return
        }

        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(this, ShizukuUserService::class.java)
            )
                .daemon(false)
                .processNameSuffix("backgroundkiller")
                .debuggable(BuildConfig.DEBUG)
                .version(1)

            val connection = object : android.content.ServiceConnection {
                override fun onServiceConnected(
                    name: ComponentName?,
                    binder: android.os.IBinder?
                ) {
                    try {
                        val api = IBackgroundService.Stub.asInterface(binder)
                        val result = api.forceStopPackages(
                            selected.toTypedArray()
                        )

                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                result,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (t: Throwable) {
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                t.message ?: "Ошибка остановки",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                    Shizuku.unbindUserService(args, this, true)
                }

                override fun onServiceDisconnected(name: ComponentName?) {}
            }

            Shizuku.bindUserService(args, connection)

        } catch (t: Throwable) {
            Toast.makeText(
                this,
                "Ошибка Shizuku: ${t.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(cardColor, 18)
        }
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun actionButton(
        title: String,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = title
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(blue, 14)
            setOnClickListener { action() }
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
VATE)
                        .edit()
                        .putStringSet("selected", selected.toSet())
                        .apply()

                    updateSelectedCount()
                }
            }

            row.addView(check)

            appList.addView(
                row,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(7)
                }
            )
        }

        if (filtered.isEmpty()) {
            appList.addView(
                label("Приложения не найдены", 14f, secondaryText)
                    .apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(25), 0, dp(25))
                    }
            )
        }
    }

    private fun updateSelectedCount() {
        selectedText.text = "Выбрано: ${selected.size}"
    }

    private fun refreshStatus() {
        statusText.text = shizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    private fun shizukuStatus(): String {
        return when {
            !Shizuku.pingBinder() -> "Shizuku не запущен"
            Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED ->
                "Подключение активно"
            else -> "Нужно разрешение Shizuku"
        }
    }

    private fun requestShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(
                this,
                "Сначала запусти Shizuku",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (Shizuku.checkSelfPermission() !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Shizuku.requestPermission(permissionRequest)
        }
    }

    private fun stopSelected() {
        if (!Shizuku.pingBinder() ||
            Shizuku.checkSelfPermission() !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestShizuku()
            return
        }

        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(this, ShizukuUserService::class.java)
            )
                .daemon(false)
                .processNameSuffix("backgroundkiller")
                .debuggable(BuildConfig.DEBUG)
                .version(1)

            val connection = object : android.content.ServiceConnection {

                override fun onServiceConnected(
                    name: ComponentName?,
                    binder: android.os.IBinder?
                ) {
                    try {
                        val api = IBackgroundService.Stub.asInterface(binder)
                        val result = api.forceStopPackages(
                            selected.toTypedArray()
                        )

                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                result,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (t: Throwable) {
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                t.message ?: "Ошибка остановки",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                    Shizuku.unbindUserService(args, this, true)
                }

                override fun onServiceDisconnected(name: ComponentName?) {}
            }

            Shizuku.bindUserService(args, connection)

        } catch (t: Throwable) {
            Toast.makeText(
                this,
                "Ошибка Shizuku: ${t.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(cardColor, 18)
        }
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun actionButton(
        title: String,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = title
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(blue, 14)
            setOnClickListener { action() }
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
