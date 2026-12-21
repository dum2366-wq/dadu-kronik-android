package com.example.dadukronik.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeDef

class ParchmentMapView(
    context: Context,
    private val repo: ContentRepository,
    private val state: GameState
) : View(context) {

    private val nodes: List<NodeDef> = repo.allNodes
    private val dp = context.resources.displayMetrics.density
    private val rowH = 52f * dp

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#181421") }
    private val chapterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D9822B"); textSize = 12f * dp
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    private val lineDonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C9A24B"); strokeWidth = 2.6f * dp; style = Paint.Style.STROKE
    }
    private val lineFuturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4C435E"); strokeWidth = 1.8f * dp; style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(8f * dp, 6f * dp), 0f)
    }
    private val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val circleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * dp }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f * dp }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val totalH = (nodes.size * rowH + 64f * dp).toInt()
        setMeasuredDimension(w, totalH)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val xTrack = 36f * dp
        var prevChapter = -1
        for (i in nodes.indices) {
            val n = nodes[i]
            val cy = 36f * dp + i * rowH
            val isCurrent = n.id == state.currentNodeId
            val isVisited = state.visitedNodeIds.contains(n.id)

            if (i < nodes.lastIndex) {
                val p = if (isVisited) lineDonePaint else lineFuturePaint
                canvas.drawLine(xTrack, cy + 9f * dp, xTrack, cy + rowH - 9f * dp, p)
            }

            if (n.chapter != prevChapter) {
                prevChapter = n.chapter
                canvas.drawText(
                    repo.chapterTitles[n.chapter] ?: "Bab ${n.chapter}",
                    xTrack + 26f * dp,
                    cy - 14f * dp,
                    chapterPaint
                )
            }

            val r = if (isCurrent) 11f * dp else 8f * dp
            circleFill.color = when {
                isCurrent -> Color.parseColor("#E4C373")
                isVisited -> Color.parseColor("#2E7D5B")
                else -> Color.parseColor("#292338")
            }
            circleStroke.color = when {
                isCurrent -> Color.parseColor("#FFF4C2")
                isVisited -> Color.parseColor("#C9A24B")
                else -> Color.parseColor("#5E4C28")
            }
            canvas.drawCircle(xTrack, cy, r, circleFill)
            canvas.drawCircle(xTrack, cy, r, circleStroke)

            labelPaint.color = when {
                isCurrent -> Color.parseColor("#E4C373")
                isVisited -> Color.parseColor("#EDE2CC")
                else -> Color.parseColor("#8A7E6E")
            }
            labelPaint.typeface = if (isCurrent) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val suffix = if (isCurrent) "  ● [DI SINI]" else if (isVisited) "  ✓" else ""
            val titleText = if (isVisited || isCurrent) "${n.stepIndex}. ${n.title}$suffix" else "${n.stepIndex}. ${n.title}"
            canvas.drawText(titleText, xTrack + 26f * dp, cy + 4f * dp, labelPaint)
        }
    }
}
