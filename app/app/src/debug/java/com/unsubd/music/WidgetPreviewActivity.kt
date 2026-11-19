package com.unsubd.music

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

/** Debug-only preview that renders the real widget RemoteViews layouts. */
class WidgetPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        // ---- big 4x2 widget preview ----
        val big = layoutInflater.inflate(R.layout.widget_player, null)
        fill(big, "Yumain O Leila", "Jadal")
        val bigParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(110)
        ).apply {
            topMargin = dp(48)
            leftMargin = dp(16)
            rightMargin = dp(16)
        }
        root.addView(big, bigParams)

        // ---- small 4x1 widget preview ----
        val small = layoutInflater.inflate(R.layout.widget_player_small, null)
        fill(small, "Yumain O Leila", "Jadal")
        val smallParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(62)
        ).apply {
            topMargin = dp(48) + dp(110) + dp(24)
            leftMargin = dp(16)
            rightMargin = dp(16)
        }
        root.addView(small, smallParams)

        setContentView(root)
    }

    private fun fill(view: View, title: String, artist: String) {
        view.findViewById<TextView>(R.id.widget_title)?.text =
            com.unsubd.music.widget.UnsubdWidgetProvider.combinedTitle(title, artist)
        view.findViewById<ImageView>(R.id.widget_cover)
            ?.setImageBitmap(roundLeft(fakeCover()))
    }

    /** Mirrors the corner rounding the widget provider applies. */
    private fun roundLeft(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = src.width / 4f
        val path = android.graphics.Path().apply {
            addRoundRect(
                android.graphics.RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()),
                floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r),
                android.graphics.Path.Direction.CW,
            )
        }
        c.drawPath(path, p)
        p.xfermode = android.graphics.PorterDuffXfermode(
            android.graphics.PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    /** Placeholder cover art so the preview shows real proportions. */
    private fun fakeCover(): Bitmap {
        val size = 300
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            Color.parseColor("#2E5E7E"), Color.parseColor("#7A4A2E"),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        p.color = Color.parseColor("#EEE7D7")
        p.textSize = 130f
        p.textAlign = Paint.Align.CENTER
        c.drawText("♪", size / 2f, size / 2f + 45f, p)
        return bmp
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()
}
