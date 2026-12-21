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
import com.example.dadukronik.engine.DiceSkinDef
import com.example.dadukronik.engine.SkinCatalog
import com.example.dadukronik.model.RollMode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class D20DiceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentValue: Int = 20
    private var secondValue: Int? = null
    private var rollMode: RollMode = RollMode.NORMAL
    private var skin: DiceSkinDef = SkinCatalog.getDiceSkin("klasik_emas")
    private var spinAngle: Float = 0f
    private var scaleFactor: Float = 1f
    private var state: DiceVisualState = DiceVisualState.IDLE
    private var rollAnimator: ValueAnimator? = null

    enum class DiceVisualState { IDLE, SUCCESS, FAIL, CRIT_SUCCESS, CRIT_FAIL }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.2f }
    private val innerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    private val hexPath = Path()
    private val triPath = Path()

    fun setSkin(skinId: String?) {
        skin = SkinCatalog.getDiceSkin(skinId)
        invalidate()
    }

    fun setStaticResult(value: Int, visualState: DiceVisualState, second: Int? = null, mode: RollMode = RollMode.NORMAL) {
        rollAnimator?.cancel()
        currentValue = value.coerceIn(1, 20)
        secondValue = second?.coerceIn(1, 20)
        rollMode = mode
        state = visualState
        spinAngle = 0f
        scaleFactor = 1f
        invalidate()
    }

    fun animateRoll(
        finalValue: Int,
        visualState: DiceVisualState,
        durationMs: Long = 560L,
        secondFinal: Int? = null,
        mode: RollMode = RollMode.NORMAL,
        onComplete: () -> Unit = {}
    ) {
        rollAnimator?.cancel()
        state = DiceVisualState.IDLE
        rollMode = mode
        var lastTick = 0
        rollAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs.coerceAtLeast(180L)
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                spinAngle = f * 360f
                scaleFactor = 0.85f + 0.22f * sin(f * Math.PI).toFloat()
                val tick = (f * 8).toInt()
                if (tick != lastTick && f < 0.88f) {
                    lastTick = tick
                    currentValue = Random.nextInt(1, 21)
                    if (secondFinal != null) secondValue = Random.nextInt(1, 21)
                }
                if (f >= 0.88f) {
                    currentValue = finalValue
                    secondValue = secondFinal
                    state = visualState
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    currentValue = finalValue
                    secondValue = secondFinal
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
        val dual = secondValue != null && rollMode != RollMode.NORMAL
        if (!dual) {
            drawDie(canvas, width / 2f, height / 2f, minOf(width, height) * 0.42f * scaleFactor, currentValue, dimmed = false)
        } else {
            val r = minOf(width * 0.24f, height * 0.34f) * scaleFactor
            val cy = height / 2f
            // Highlight chosen die on left (Adv = gold/emerald, Dis = crimson) and dimmed discarded die on right
            drawDie(canvas, width * 0.34f, cy, r, currentValue, dimmed = false)
            drawDie(canvas, width * 0.72f, cy + 4f, r * 0.82f, secondValue!!, dimmed = true)
        }
    }

    private fun drawDie(canvas: Canvas, cx: Float, cy: Float, radius: Float, value: Int, dimmed: Boolean) {
        val (fillColor, facetColor, edgeColor, numColor, glowColor) = when {
            dimmed -> Quint(
                Color.parseColor("#1D1A26"), Color.parseColor("#2A2535"),
                Color.parseColor("#5B5368"), Color.parseColor("#8A8198"), Color.TRANSPARENT
            )
            state == DiceVisualState.CRIT_SUCCESS -> Quint(
                Color.parseColor("#4A3514"), Color.parseColor("#8A6721"),
                Color.parseColor("#FFE082"), Color.parseColor("#FFF4C2"), Color.parseColor("#55E4C373")
            )
            state == DiceVisualState.CRIT_FAIL -> Quint(
                Color.parseColor("#4B1519"), Color.parseColor("#7A2329"),
                Color.parseColor("#FF7A7A"), Color.parseColor("#FFDADA"), Color.parseColor("#55B33939")
            )
            state == DiceVisualState.SUCCESS -> Quint(
                Color.parseColor("#18382B"), Color.parseColor("#245943"),
                Color.parseColor("#43A97C"), Color.parseColor("#EDE2CC"), Color.parseColor("#332E7D5B")
            )
            state == DiceVisualState.FAIL -> Quint(
                Color.parseColor("#381B22"), Color.parseColor("#54252E"),
                Color.parseColor("#B33939"), Color.parseColor("#EDE2CC"), Color.parseColor("#33B33939")
            )
            else -> Quint(
                Color.parseColor(skin.fillHex), Color.parseColor(skin.facetHex),
                Color.parseColor(skin.edgeHex), Color.parseColor(skin.textHex), Color.parseColor(skin.glowHex)
            )
        }

        if (glowColor != Color.TRANSPARENT) {
            glowPaint.color = glowColor
            canvas.drawCircle(cx, cy, radius * 1.15f, glowPaint)
        }
        canvas.save()
        canvas.rotate(if (dimmed) -spinAngle * 0.7f else spinAngle, cx, cy)

        val pts = Array(6) { i ->
            val a = Math.toRadians((i * 60 - 90).toDouble())
            Pair(cx + (radius * cos(a)).toFloat(), cy + (radius * sin(a)).toFloat())
        }
        hexPath.reset(); hexPath.moveTo(pts[0].first, pts[0].second)
        for (i in 1 until 6) hexPath.lineTo(pts[i].first, pts[i].second)
        hexPath.close()
        bodyPaint.color = fillColor
        canvas.drawPath(hexPath, bodyPaint)

        val ir = radius * 0.56f
        val ip = Array(3) { i ->
            val a = Math.toRadians((i * 120 - 90).toDouble())
            Pair(cx + (ir * cos(a)).toFloat(), cy + (ir * sin(a)).toFloat())
        }
        triPath.reset(); triPath.moveTo(ip[0].first, ip[0].second)
        triPath.lineTo(ip[1].first, ip[1].second); triPath.lineTo(ip[2].first, ip[2].second)
        triPath.close()
        facetPaint.color = facetColor
        canvas.drawPath(triPath, facetPaint)

        innerLinePaint.color = Color.argb(125, Color.red(edgeColor), Color.green(edgeColor), Color.blue(edgeColor))
        canvas.drawLine(pts[0].first, pts[0].second, ip[0].first, ip[0].second, innerLinePaint)
        canvas.drawLine(pts[2].first, pts[2].second, ip[1].first, ip[1].second, innerLinePaint)
        canvas.drawLine(pts[4].first, pts[4].second, ip[2].first, ip[2].second, innerLinePaint)
        canvas.drawPath(triPath, innerLinePaint)

        strokePaint.color = edgeColor
        canvas.drawPath(hexPath, strokePaint)

        textPaint.color = numColor
        textPaint.textSize = radius * 0.72f
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(value.toString(), cx, baseline, textPaint)
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        rollAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private data class Quint(val a: Int, val b: Int, val c: Int, val d: Int, val e: Int)
}
