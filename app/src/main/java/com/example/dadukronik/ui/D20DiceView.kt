package com.example.dadukronik.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class D20DiceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentValue: Int = 20
    private var spinAngle: Float = 0f
    private var scaleFactor: Float = 1f
    private var state: DiceVisualState = DiceVisualState.IDLE
    private var rollAnimator: ValueAnimator? = null

    enum class DiceVisualState { IDLE, SUCCESS, FAIL, CRIT_SUCCESS, CRIT_FAIL }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val innerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

    private val hexPath = Path()
    private val triPath = Path()

    fun setStaticResult(value: Int, visualState: DiceVisualState) {
        rollAnimator?.cancel()
        currentValue = value.coerceIn(1, 20)
        state = visualState
        spinAngle = 0f
        scaleFactor = 1f
        invalidate()
    }

    fun animateRoll(finalValue: Int, visualState: DiceVisualState, onComplete: () -> Unit = {}) {
        rollAnimator?.cancel()
        state = DiceVisualState.IDLE
        var lastTick = 0
        rollAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 560L
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                spinAngle = f * 360f
                scaleFactor = 0.85f + 0.25f * sin(f * Math.PI).toFloat()
                val tick = (f * 8).toInt()
                if (tick != lastTick && f < 0.88f) {
                    lastTick = tick
                    currentValue = Random.nextInt(1, 21)
                }
                if (f >= 0.88f) {
                    currentValue = finalValue
                    state = visualState
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    currentValue = finalValue
                    state = visualState
                    spinAngle = 0f
                    scaleFactor = 1f
                    invalidate()
                    onComplete()
                }
            })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) * 0.42f) * scaleFactor

        val (fillColor, facetColor, edgeColor, numColor, glowColor) = when (state) {
            DiceVisualState.CRIT_SUCCESS -> Quint(
                Color.parseColor("#4A3514"),
                Color.parseColor("#8A6721"),
                Color.parseColor("#FFE082"),
                Color.parseColor("#FFF4C2"),
                Color.parseColor("#55E4C373")
            )
            DiceVisualState.CRIT_FAIL -> Quint(
                Color.parseColor("#4B1519"),
                Color.parseColor("#7A2329"),
                Color.parseColor("#FF7A7A"),
                Color.parseColor("#FFDADA"),
                Color.parseColor("#55B33939")
            )
            DiceVisualState.SUCCESS -> Quint(
                Color.parseColor("#18382B"),
                Color.parseColor("#245943"),
                Color.parseColor("#43A97C"),
                Color.parseColor("#EDE2CC"),
                Color.parseColor("#332E7D5B")
            )
            DiceVisualState.FAIL -> Quint(
                Color.parseColor("#381B22"),
                Color.parseColor("#54252E"),
                Color.parseColor("#B33939"),
                Color.parseColor("#EDE2CC"),
                Color.parseColor("#33B33939")
            )
            DiceVisualState.IDLE -> Quint(
                Color.parseColor("#241F30"),
                Color.parseColor("#362E46"),
                Color.parseColor("#C9A24B"),
                Color.parseColor("#EDE2CC"),
                Color.parseColor("#22C9A24B")
            )
        }

        // Glow halo
        glowPaint.color = glowColor
        canvas.drawCircle(cx, cy, radius * 1.15f, glowPaint)

        canvas.save()
        canvas.rotate(spinAngle, cx, cy)

        // Outer hexagon (d20 silhouette)
        val pts = Array(6) { i ->
            val angle = Math.toRadians((i * 60 - 90).toDouble())
            Pair(cx + (radius * cos(angle)).toFloat(), cy + (radius * sin(angle)).toFloat())
        }

        hexPath.reset()
        hexPath.moveTo(pts[0].first, pts[0].second)
        for (i in 1 until 6) hexPath.lineTo(pts[i].first, pts[i].second)
        hexPath.close()

        bodyPaint.color = fillColor
        canvas.drawPath(hexPath, bodyPaint)

        // Inner center triangle
        val innerR = radius * 0.56f
        val iPts = Array(3) { i ->
            val angle = Math.toRadians((i * 120 - 90).toDouble())
            Pair(cx + (innerR * cos(angle)).toFloat(), cy + (innerR * sin(angle)).toFloat())
        }
        triPath.reset()
        triPath.moveTo(iPts[0].first, iPts[0].second)
        triPath.lineTo(iPts[1].first, iPts[1].second)
        triPath.lineTo(iPts[2].first, iPts[2].second)
        triPath.close()

        facetPaint.color = facetColor
        canvas.drawPath(triPath, facetPaint)

        innerLinePaint.color = Color.argb(130, Color.red(edgeColor), Color.green(edgeColor), Color.blue(edgeColor))
        // Connect outer vertices to inner triangle
        canvas.drawLine(pts[0].first, pts[0].second, iPts[0].first, iPts[0].second, innerLinePaint)
        canvas.drawLine(pts[1].first, pts[1].second, iPts[0].first, iPts[0].second, innerLinePaint)
        canvas.drawLine(pts[1].first, pts[1].second, iPts[1].first, iPts[1].second, innerLinePaint)
        canvas.drawLine(pts[2].first, pts[2].second, iPts[1].first, iPts[1].second, innerLinePaint)
        canvas.drawLine(pts[3].first, pts[3].second, iPts[1].first, iPts[1].second, innerLinePaint)
        canvas.drawLine(pts[3].first, pts[3].second, iPts[2].first, iPts[2].second, innerLinePaint)
        canvas.drawLine(pts[4].first, pts[4].second, iPts[2].first, iPts[2].second, innerLinePaint)
        canvas.drawLine(pts[5].first, pts[5].second, iPts[2].first, iPts[2].second, innerLinePaint)
        canvas.drawLine(pts[5].first, pts[5].second, iPts[0].first, iPts[0].second, innerLinePaint)
        canvas.drawPath(triPath, innerLinePaint)

        strokePaint.color = edgeColor
        canvas.drawPath(hexPath, strokePaint)

        // Number text
        textPaint.color = numColor
        textPaint.textSize = radius * 0.72f
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(currentValue.toString(), cx, baseline, textPaint)

        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        rollAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private data class Quint(val a: Int, val b: Int, val c: Int, val d: Int, val e: Int)
}
