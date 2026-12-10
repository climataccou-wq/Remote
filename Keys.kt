package my.tvpult

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View

// Кнопка пульта: фон со скруглением, нарисованная иконка и подпись
class Key(
    ctx: Context,
    private val label: String,
    private val icon: String?,
    private val color: Int,
    private val showText: Boolean,
) : View(ctx) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        this.color = Color.WHITE
    }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.1f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = Color.WHITE
    }

    init {
        isClickable = true
        contentDescription = label
    }

    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        bg.color = if (isPressed) blend(color, Color.WHITE, 0.22f) else color
        c.drawRoundRect(0f, 0f, w, h, h * 0.3f, h * 0.3f, bg)

        val big = icon == null && label == "OK"
        text.typeface = if (big) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        var size = sp(if (icon == null) (if (big) 22f else 16f) else 13f)
        text.textSize = size
        val tw = text.measureText(label)
        if (tw > w - 20f) { size *= (w - 20f) / tw; text.textSize = size }

        if (icon == null) {
            c.drawText(label, w / 2, h / 2 - (text.descent() + text.ascent()) / 2, text)
            return
        }
        if (showText) {
            drawIcon(c, icon, w / 2, h * 0.34f, h * 0.17f)
            c.drawText(label, w / 2, h * 0.84f, text)
        } else {
            drawIcon(c, icon, w / 2, h / 2, h * 0.25f)
        }
    }

    private fun blend(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    // Иконки нарисованы на сетке 24x24
    private fun drawIcon(c: Canvas, kind: String, cx: Float, cy: Float, r: Float) {
        c.save()
        c.translate(cx - r, cy - r)
        c.scale(2 * r / 24f, 2 * r / 24f)
        val p = pen
        fun poly(vararg v: Float, close: Boolean = false) {
            val path = Path().apply {
                moveTo(v[0], v[1])
                var i = 2
                while (i < v.size) { lineTo(v[i], v[i + 1]); i += 2 }
                if (close) close()
            }
            c.drawPath(path, p)
        }
        fun dot(x: Float, y: Float, rad: Float) {
            p.style = Paint.Style.FILL; c.drawCircle(x, y, rad, p); p.style = Paint.Style.STROKE
        }
        fun speaker() = poly(4f, 9f, 8f, 9f, 13f, 5f, 13f, 19f, 8f, 15f, 4f, 15f, close = true)
        when (kind) {
            "power" -> { c.drawArc(RectF(5f, 5f, 19f, 19f), -60f, 300f, false, p); poly(12f, 3f, 12f, 12f) }
            "home" -> { poly(3f, 11f, 12f, 3f, 21f, 11f); poly(5f, 10f, 5f, 20f, 10f, 20f, 10f, 14f, 14f, 14f, 14f, 20f, 19f, 20f, 19f, 10f) }
            "settings" -> {
                poly(4f, 6f, 20f, 6f); poly(4f, 12f, 20f, 12f); poly(4f, 18f, 20f, 18f)
                dot(8f, 6f, 2.6f); dot(16f, 12f, 2.6f); dot(10f, 18f, 2.6f)
            }
            "up" -> poly(5f, 15f, 12f, 8f, 19f, 15f)
            "down" -> poly(5f, 9f, 12f, 16f, 19f, 9f)
            "left" -> poly(15f, 5f, 8f, 12f, 15f, 19f)
            "right" -> poly(9f, 5f, 16f, 12f, 9f, 19f)
            "back" -> {
                poly(9f, 5f, 4f, 10f, 9f, 15f)
                val path = Path().apply { moveTo(4f, 10f); lineTo(14f, 10f); cubicTo(18f, 10f, 20f, 12f, 20f, 16f) }
                c.drawPath(path, p)
            }
            "menu" -> { poly(4f, 6f, 20f, 6f); poly(4f, 12f, 20f, 12f); poly(4f, 18f, 20f, 18f) }
            "play" -> {
                poly(4f, 6f, 13f, 12f, 4f, 18f, close = true)
                poly(17f, 6f, 17f, 18f); poly(21f, 6f, 21f, 18f)
            }
            "voldown" -> { speaker(); c.drawArc(RectF(8f, 7f, 18f, 17f), -45f, 90f, false, p) }
            "volup" -> {
                speaker()
                c.drawArc(RectF(8f, 7f, 18f, 17f), -45f, 90f, false, p)
                c.drawArc(RectF(4f, 3f, 22f, 21f), -45f, 90f, false, p)
            }
            "mute" -> { speaker(); poly(16f, 9f, 21f, 15f); poly(21f, 9f, 16f, 15f) }
            "chup" -> { poly(6f, 5f, 18f, 5f); poly(6f, 17f, 12f, 11f, 18f, 17f) }
            "chdown" -> { poly(6f, 19f, 18f, 19f); poly(6f, 7f, 12f, 13f, 18f, 7f) }
            "keyboard" -> {
                c.drawRoundRect(RectF(3f, 6f, 21f, 18f), 2.5f, 2.5f, p)
                dot(7f, 10f, 1.1f); dot(12f, 10f, 1.1f); dot(17f, 10f, 1.1f)
                poly(7f, 14f, 17f, 14f)
            }
            "backspace" -> {
                poly(9f, 6f, 21f, 6f, 21f, 18f, 9f, 18f, 3f, 12f, close = true)
                poly(12f, 9.5f, 17f, 14.5f); poly(17f, 9.5f, 12f, 14.5f)
            }
            "enter" -> { poly(19f, 5f, 19f, 12f, 6f, 12f); poly(10f, 8f, 6f, 12f, 10f, 16f) }
            "tv" -> {
                c.drawRoundRect(RectF(3f, 5f, 21f, 16f), 2.5f, 2.5f, p)
                poly(8f, 20f, 16f, 20f); poly(12f, 16f, 12f, 20f)
            }
            "save" -> {
                c.drawRoundRect(RectF(4f, 4f, 20f, 20f), 2.5f, 2.5f, p)
                poly(8f, 4f, 8f, 9f, 16f, 9f, 16f, 4f)
                poly(8f, 20f, 8f, 14f, 16f, 14f, 16f, 20f)
            }
            "trash" -> {
                poly(4f, 7f, 20f, 7f); poly(9f, 7f, 9f, 4f, 15f, 4f, 15f, 7f)
                poly(6f, 7f, 7f, 20f, 17f, 20f, 18f, 7f)
                poly(10f, 11f, 10f, 16f); poly(14f, 11f, 14f, 16f)
            }
        }
        c.restore()
    }
}
