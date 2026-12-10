package my.tvpult

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

// Плитка «ТВ Пульт» в шторке быстрых настроек: нажал — открылся пульт
class TvTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            icon = tvIcon()
            label = "ТВ Пульт"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        // Иконка телевизора, нарисованная кодом (ресурсов в проекте нет)
        fun tvIcon(): Icon {
            val s = 96
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
            p.style = Paint.Style.STROKE
            p.strokeWidth = 7f
            c.drawRoundRect(RectF(10f, 20f, 86f, 66f), 10f, 10f, p)
            c.drawLine(32f, 80f, 64f, 80f, p)
            c.drawLine(48f, 66f, 48f, 80f, p)
            return Icon.createWithBitmap(bmp)
        }
    }
}
