package my.tvpult

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import dadb.AdbKeyPair
import dadb.Dadb
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var tv: Dadb? = null
    private var video: Video? = null
    @Volatile private var session = 0
    private lateinit var status: TextView
    private lateinit var screen: TextureView
    private lateinit var input: EditText
    private var frameW = 0
    private var frameH = 0
    private var lg: Lg? = null
    private var isLg = false
    private val models = listOf("LG (webOS)", "Sony", "Xiaomi", "TCL", "Philips", "Haier",
        "Hisense", "Sharp", "KIVI", "Sber", "Skyworth")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getPreferences(MODE_PRIVATE)
        offerTile(prefs)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 48, 24, 48)
        }
        status = TextView(this).apply { text = "Не подключено"; textSize = 16f }
        val ip = EditText(this).apply {
            hint = "IP телевизора, например 192.168.1.50"
            setText(prefs.getString("ip", ""))
        }
        root.addView(status)
        val pick = Spinner(this)
        pick.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            models.map { if (it.startsWith("LG")) it else "$it (Android TV)" })
        pick.setSelection(prefs.getInt("model", 0))
        pick.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, i: Int, id: Long) {
                val now = i == 0
                if (now != isLg) { disconnect(); say("Не подключено") }
                isLg = now
                prefs.edit().putInt("model", i).apply()
            }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        isLg = prefs.getInt("model", 0) == 0
        root.addView(pick)
        root.addView(ip)
        fun go() {
            val host = ip.text.toString().trim()
            if (host.isEmpty()) return say("Введи IP телевизора")
            prefs.edit().putString("ip", host).apply()
            if (isLg) {
                disconnect()
                say("Подключаюсь… подтверди запрос на телевизоре")
                lg = Lg(host, prefs.getString("lg$host", "")!!, { say(it) },
                    { prefs.edit().putString("lg$host", it).apply() }).also { it.connect() }
            } else connect(host)
        }
        root.addView(row(btn("Подключить", ACCENT) { go() }))

        // Несколько телевизоров: список хранится строкой "ip|номер модели;ip|номер модели"
        fun saved() = (prefs.getString("saved", "") ?: "").split(";").filter { it.contains("|") }.toMutableList()
        val savedSpin = Spinner(this)
        fun refresh() {
            val l = saved()
            savedSpin.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                listOf("Сохранённые ТВ (${l.size}) — выбери, чтобы подключиться") + l.map {
                    val (h, m) = it.split("|"); "${models[m.toInt()]} — $h" })
        }
        refresh()
        savedSpin.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, i: Int, id: Long) {
                if (i == 0) return
                val (h, m) = saved().getOrNull(i - 1)?.split("|") ?: return
                ip.setText(h)
                isLg = m.toInt() == 0
                pick.setSelection(m.toInt())
                go()
                savedSpin.setSelection(0)
            }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        root.addView(savedSpin)
        root.addView(row(btn("Сохранить этот ТВ", icon = "save") {
            val host = ip.text.toString().trim()
            if (host.isEmpty()) return@btn say("Введи IP телевизора")
            val l = saved().filter { !it.startsWith("$host|") }.toMutableList()
            l.add("$host|${pick.selectedItemPosition}")
            prefs.edit().putString("saved", l.joinToString(";")).apply()
            refresh(); say("Сохранено: $host")
        }, btn("Удалить этот ТВ", icon = "trash") {
            val host = ip.text.toString().trim()
            val l = saved().filter { !it.startsWith("$host|") }
            prefs.edit().putString("saved", l.joinToString(";")).apply()
            refresh(); say("Удалено: $host")
        }))
        val auto = CheckBox(this).apply {
            text = "Автоподключение при запуске"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("auto", true)
            setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("auto", c).apply() }
        }
        root.addView(auto)

        root.addView(row(key("Вкл/Выкл", 26, RED, "power"), key("Домой", 3, icon = "home"), btn("Настройки", icon = "settings") {
            if (isLg) lg?.send("system.launcher/launch", org.json.JSONObject().put("id", "com.palm.app.settings"))
            else shell("am start -a android.settings.SETTINGS")
        }))
        root.addView(row(space(), key("Вверх", 19, icon = "up", text = false), space()))
        root.addView(row(key("Влево", 21, icon = "left", text = false), key("OK", 23, ACCENT), key("Вправо", 22, icon = "right", text = false)))
        root.addView(row(space(), key("Вниз", 20, icon = "down", text = false), space()))
        root.addView(row(key("Назад", 4, icon = "back"), key("Меню", 82, icon = "menu"), key("Пауза/Пуск", 85, icon = "play")))
        root.addView(row(key("Тише", 25, icon = "voldown"), key("Без звука", 164, icon = "mute"), key("Громче", 24, icon = "volup")))
        root.addView(row(key("Канал −", 167, icon = "chdown"), key("Назад", 4, icon = "back"), key("Канал +", 166, icon = "chup")))

        "1234567890".chunked(5).forEach { line ->
            root.addView(row(*line.map { c -> key("$c", 7 + (c - '0')) }.toTypedArray()))
        }
        ('a'..'z').chunked(7).forEach { line ->
            val cells = line.map { c -> btn("${c.uppercaseChar()}") {
                if (isLg) lg?.text("$c") else shell("input keyevent ${29 + (c - 'a')}")
            } as View }.toMutableList()
            while (cells.size < 7) cells.add(space())
            root.addView(row(*cells.toTypedArray()))
        }
        input = EditText(this).apply { hint = "Текст (русский только на LG)" }
        root.addView(row(btn("Клавиатура", icon = "keyboard") {
            input.requestFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showSoftInput(input, 0)
        }))
        root.addView(input)
        root.addView(row(btn("Отправить") { sendText() }, key("Стереть", 67, icon = "backspace"), key("Ввод", 66, icon = "enter")))

        root.addView(row(btn("Экран ТВ (не для LG)", icon = "tv") { toggleMirror() }))
        screen = TextureView(this)
        touch()
        var px = 0f
        var py = 0f
        var moved = false
        val pad = TextView(this).apply {
            text = "Тачпад для LG: веди пальцем, коснись для клика"
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(35, 40, 60))
            setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { px = e.x; py = e.y; moved = false
                        v.parent.requestDisallowInterceptTouchEvent(true) }
                    MotionEvent.ACTION_MOVE -> if (moved || hypot(e.x - px, e.y - py) > 12) {
                        lg?.move(e.x - px, e.y - py); px = e.x; py = e.y; moved = true }
                    MotionEvent.ACTION_UP -> if (!moved) lg?.click()
                }
                true
            }
        }
        root.addView(pad, LinearLayout.LayoutParams(-1, 500))
        root.addView(screen, LinearLayout.LayoutParams(-1, (resources.displayMetrics.widthPixels - 48) * 9 / 16))
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.rgb(16, 18, 27))
            addView(root)
        })
        if (auto.isChecked && ip.text.isNotBlank()) go()
    }

    // Один раз предлагаем добавить плитку в шторку быстрых настроек (Android 13+)
    private fun offerTile(prefs: android.content.SharedPreferences) {
        if (android.os.Build.VERSION.SDK_INT < 33 || prefs.getBoolean("tileAsked", false)) return
        prefs.edit().putBoolean("tileAsked", true).apply()
        try {
            getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                android.content.ComponentName(this, TvTile::class.java), "ТВ Пульт",
                TvTile.tvIcon(), mainExecutor) { }
        } catch (_: Exception) {}
    }

    private val BASE = Color.rgb(48, 54, 82)
    private val RED = Color.rgb(170, 52, 62)
    private val ACCENT = Color.rgb(64, 110, 220)

    private fun btn(label: String, color: Int = BASE, icon: String? = null, text: Boolean = true,
                    action: () -> Unit) = Key(this, label, icon, color, text).apply { setOnClickListener { action() } }
    private fun key(label: String, code: Int, color: Int = BASE, icon: String? = null, text: Boolean = true) =
        btn(label, color, icon, text) { press(code) }
    private fun press(code: Int) {
        if (!isLg) return shell("input keyevent $code")
        val t = lg ?: return say("Сначала подключись")
        val names = mapOf(3 to "HOME", 4 to "BACK", 19 to "UP", 20 to "DOWN", 21 to "LEFT", 22 to "RIGHT",
            23 to "ENTER", 82 to "MENU", 85 to "PLAY", 24 to "VOLUMEUP", 25 to "VOLUMEDOWN", 164 to "MUTE", 166 to "CHANNELUP", 167 to "CHANNELDOWN")
        when (code) {
            26 -> t.send("system/turnOff")
            66 -> t.send("com.webos.service.ime/sendEnterKey")
            67 -> t.send("com.webos.service.ime/deleteCharacters", org.json.JSONObject().put("count", 1))
            in 7..16 -> t.button("${code - 7}")
            else -> names[code]?.let { t.button(it) }
        }
    }
    private fun disconnect() {
        session++
        stopVideo()
        lg?.close(); lg = null
        tv?.close(); tv = null
        frameW = 0
    }
    private fun space() = View(this)
    private fun row(vararg v: View) = LinearLayout(this).apply {
        v.forEach { addView(it, LinearLayout.LayoutParams(0, 140, 1f).apply { setMargins(8, 8, 8, 8) }) }
    }
    private fun say(s: String) = runOnUiThread { status.text = s }

    private fun connect(host: String) {
        say("Подключаюсь… если на ТВ появился запрос, нажми «Разрешить всегда»")
        val id = ++session
        stopVideo()
        Thread {
            try {
                val priv = File(filesDir, "adbkey")
                val pub = File(filesDir, "adbkey.pub")
                if (!priv.exists() || !pub.exists()) AdbKeyPair.generate(priv, pub)
                val d = Dadb.create(host, 5555, AdbKeyPair.read(priv, pub))
                d.shell("echo ok")
                if (id != session) { d.close(); return@Thread }
                tv?.close()
                tv = d
                say("Подключено")
            } catch (e: Exception) { say("Ошибка: ${e.message}") }
        }.start()
    }

    private fun shell(cmd: String) {
        io.execute {
            val d = tv ?: return@execute say("Сначала подключись")
            try { d.shell(cmd) } catch (e: Exception) { say("Связь пропала: нажми «Подключить»") }
        }
    }

    private fun sendText() {
        val t = input.text.toString()
        if (t.isEmpty()) return
        if (isLg) { lg?.text(t) ?: return say("Сначала подключись"); input.setText(""); return }
        if (t.any { it.code !in 32..126 }) return say("Русские буквы так не отправить, только латиница и цифры")
        val safe = t.replace(" ", "%s").replace("'", "'\\''")
        shell("input text '$safe'")
        input.setText("")
    }

    private fun stopVideo() { video?.finish(); video = null }

    private fun toggleMirror() {
        if (video?.isAlive == true) return stopVideo()
        val d = tv ?: return say("Сначала подключись")
        val texture = screen.surfaceTexture ?: return say("Прокрути вниз до экрана и нажми ещё раз")
        io.execute {
            try {
                val size = Regex("(\\d+)x(\\d+)").findAll(d.shell("wm size").allOutput).last()
                val (w, h) = size.destructured
                runOnUiThread {
                    if (tv !== d) return@runOnUiThread
                    frameW = w.toInt(); frameH = h.toInt()
                    stopVideo()
                    video = Video(d, Surface(texture)) { say(it) }.also { it.start() }
                }
            } catch (e: Exception) { say("Ошибка экрана: ${e.message}") }
        }
    }

    private fun touch() {
        var x0 = 0f
        var y0 = 0f
        var t0 = 0L
        screen.setOnTouchListener { v, e ->
            if (frameW == 0) return@setOnTouchListener false
            val x = (e.x / v.width * frameW).coerceIn(0f, frameW - 1f)
            val y = (e.y / v.height * frameH).coerceIn(0f, frameH - 1f)
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = x; y0 = y; t0 = e.eventTime
                    v.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_UP -> {
                    val ms = e.eventTime - t0
                    if (hypot(x - x0, y - y0) > 30 || ms > 500)
                        shell("input swipe ${x0.toInt()} ${y0.toInt()} ${x.toInt()} ${y.toInt()} $ms")
                    else shell("input tap ${x.toInt()} ${y.toInt()}")
                }
            }
            true
        }
    }

    // Кнопки громкости телефона управляют громкостью ТВ, пока приложение открыто
    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            press(if (code == KeyEvent.KEYCODE_VOLUME_UP) 24 else 25)
            return true
        }
        return super.onKeyDown(code, e)
    }
    override fun onKeyUp(code: Int, e: KeyEvent): Boolean =
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) true
        else super.onKeyUp(code, e)

    override fun onStop() { super.onStop(); stopVideo() }
}
