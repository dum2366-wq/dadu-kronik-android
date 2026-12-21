package com.example.dadukronik.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.dadukronik.engine.EndingCardMeta
import com.example.dadukronik.engine.SkinCatalog
import java.io.File
import java.io.FileOutputStream

object EndingCardRenderer {

    fun renderAndShare(context: Context, meta: EndingCardMeta) {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val theme = SkinCatalog.getFrameTheme(meta.frameThemeId)

        // Background
        c.drawColor(Color.parseColor("#110F16"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(theme.bgHex) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(theme.borderHex); style = Paint.Style.STROKE; strokeWidth = 10f
        }
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(theme.accentHex); style = Paint.Style.STROKE; strokeWidth = 3f
        }
        val cardRect = RectF(64f, 80f, w - 64f, h - 80f)
        c.drawRoundRect(cardRect, 42f, 42f, cardPaint)
        c.drawRoundRect(cardRect, 42f, 42f, borderPaint)
        c.drawRoundRect(RectF(88f, 104f, w - 88f, h - 104f), 32f, 32f, innerBorder)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(theme.accentHex); textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textSize = 68f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B4A68E"); textAlign = Paint.Align.CENTER; textSize = 36f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDE2CC"); textSize = 40f
        }

        c.drawText("DADU KRONIK", w / 2f, 220f, titlePaint)
        c.drawText(meta.badge, w / 2f, 300f, subPaint)

        titlePaint.textSize = 60f
        val endTitleLayout = StaticLayout.Builder.obtain(
            meta.title, 0, meta.title.length, TextPaint(titlePaint).apply { textAlign = Paint.Align.LEFT }, w - 240
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        c.save(); c.translate(120f, 420f); endTitleLayout.draw(c); c.restore()

        val summaryLayout = StaticLayout.Builder.obtain(
            meta.summary, 0, meta.summary.length, bodyPaint, w - 240
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(12f, 1.15f).build()
        c.save(); c.translate(120f, 680f); summaryLayout.draw(c); c.restore()

        val statPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDE2CC"); textAlign = Paint.Align.CENTER; textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("${meta.roleLabel} • Lv ${meta.level} • Skor ${meta.score}", w / 2f, 1220f, statPaint)
        c.drawText("Natural 20: ${meta.crits}   •   Kode: ${meta.destinyCode}", w / 2f, 1295f, subPaint)
        c.drawText("Rekan: ${meta.companionsLine}", w / 2f, 1375f, subPaint)

        val tags = buildList {
            if (meta.oathCount > 0) add("☠ Sumpah Kutukan ×${meta.oathCount}")
            if (meta.isDaily) add("📅 Daily Seed")
            if (meta.isBossRush) add("⚔ Boss Rush")
        }.joinToString("  •  ")
        if (tags.isNotEmpty()) {
            subPaint.color = Color.parseColor("#D9822B")
            c.drawText(tags, w / 2f, 1480f, subPaint)
        }

        subPaint.color = Color.parseColor("#8A7E6E")
        c.drawText("Kronik abu, takdir di ujung d20.", w / 2f, 1740f, subPaint)

        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(shareDir, "dadu_kronik_${meta.destinyCode}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Dadu Kronik — ${meta.title} (${meta.destinyCode})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Kronik"))
    }
}
