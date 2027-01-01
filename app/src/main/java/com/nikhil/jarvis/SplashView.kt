package com.nikhil.jarvis

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.sin

class SplashView(
    context: Context,
    private val onEnter: (View) -> Unit
) : View(context) {

    private val bg = Color.parseColor("#050505")
    private val goldBright = Color.parseColor("#E8C36A")
    private val goldMid = Color.parseColor("#B8913A")
    private val goldDim = Color.parseColor("#6B5420")
    private val goldText = Color.parseColor("#8C6F2E")

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var startMs = 0L
    private var radius = 0f
    private var exiting = false

    private var fxTicks: DashPathEffect? = null
    private var fxB: DashPathEffect? = null
    private var fxC: DashPathEffect? = null
    private var fxD: DashPathEffect? = null

    private val bootLines = listOf(
        "01  QUANTUM CORE ONLINE" to 1.0f,
        "02  NEURAL LINK SYNCED" to 1.7f,
        "03  VOICE MATRIX ACTIVE" to 2.4f,
        "04  WELCOME" to 3.1f
    )

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    private fun ramp(t: Float, start: Float, dur: Float): Float =
        ((t - start) / dur).coerceIn(0f, 1f)

    private fun withAlpha(base: Int, a: Float): Int =
        Color.argb(
            (a.coerceIn(0f, 1f) * 255).toInt(),
            Color.red(base), Color.green(base), Color.blue(base)
        )

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startMs = SystemClock.uptimeMillis()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        radius = minOf(w * 0.36f, h * 0.19f)

        fun circ(r: Float): Float = (2.0 * Math.PI * r).toFloat()

        val c1 = circ(radius)
        fxTicks = DashPathEffect(
            floatArrayOf(dp(1.2f), c1 / 120f - dp(1.2f)), 0f
        )

        val c3 = circ(radius * 0.72f)
        fxB = DashPathEffect(
            floatArrayOf(c3 * 0.30f, c3 * 0.08f, c3 * 0.08f, c3 * 0.04f), 0f
        )

        val c4 = circ(radius * 0.54f)
        fxC = DashPathEffect(
            floatArrayOf(dp(1f), c4 / 60f - dp(1f)), 0f
        )

        val c5 = circ(radius * 0.40f)
        fxD = DashPathEffect(
            floatArrayOf(c5 / 6f * 0.55f, c5 / 6f * 0.45f), 0f
        )
    }

    private fun ring(
        canvas: Canvas, cx: Float, cy: Float, r: Float,
        color: Int, width: Float, fx: DashPathEffect?, deg: Float
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
        paint.pathEffect = fx
        canvas.save()
        canvas.rotate(deg, cx, cy)
        canvas.drawCircle(cx, cy, r, paint)
        canvas.restore()
        paint.pathEffect = null
    }

    private fun text(
        canvas: Canvas, s: String, x: Float, y: Float, size: Float,
        color: Int, spacing: Float, center: Boolean, tf: Typeface
    ) {
        paint.style = Paint.Style.FILL
        paint.pathEffect = null
        paint.typeface = tf
        paint.textSize = size
        paint.letterSpacing = spacing
        paint.color = color
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText(s, x, y, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        val t = (SystemClock.uptimeMillis() - startMs) / 1000f

        canvas.drawColor(bg)

        val cx = w / 2f
        val cy = h * 0.29f
        val fade = ramp(t, 0f, 0.8f)

        // upar se neeche jaati patli line
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        paint.color = withAlpha(goldBright, 0.22f)
        val sy = ((t * 0.2f) % 1f) * h
        canvas.drawLine(0f, sy, w, sy, paint)

        // ghoomte hue rings
        ring(canvas, cx, cy, radius, withAlpha(goldMid, fade * 0.8f), dp(5f), fxTicks, t * 9f)
        ring(canvas, cx, cy, radius * 0.85f, withAlpha(goldDim, fade), dp(0.8f), null, 0f)
        ring(canvas, cx, cy, radius * 0.72f, withAlpha(goldBright, fade), dp(2f), fxB, -t * 16f)
        ring(canvas, cx, cy, radius * 0.54f, withAlpha(goldMid, fade), dp(1f), fxC, t * 30f)
        ring(canvas, cx, cy, radius * 0.40f, withAlpha(goldBright, fade), dp(1.5f), fxD, -t * 50f)
        ring(canvas, cx, cy, radius * 0.23f, withAlpha(goldBright, fade), dp(1.5f), null, 0f)

        // dhadakta core
        val pulse = 1f + 0.4f * sin(t * 3.14f)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(goldBright, fade)
        canvas.drawCircle(cx, cy, radius * 0.09f * pulse, paint)

        // title
        val titleY = h * 0.58f
        text(
            canvas, "J.A.R.V.I.S", cx, titleY, w * 0.075f,
            withAlpha(goldBright, ramp(t, 0.3f, 1.2f)), 0.25f, true,
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        )

        // title ke neeche line + diamond
        val lineY = h * 0.605f
        val prog = ramp(t, 0.6f, 1.2f)
        val len = w * 0.30f * prog
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(0.8f)
        paint.color = goldMid
        canvas.drawLine(cx - dp(14f), lineY, cx - dp(14f) - len, lineY, paint)
        canvas.drawLine(cx + dp(14f), lineY, cx + dp(14f) + len, lineY, paint)
        paint.color = withAlpha(goldBright, prog)
        paint.strokeWidth = dp(1f)
        canvas.save()
        canvas.rotate(45f, cx, lineY)
        rect.set(cx - dp(4f), lineY - dp(4f), cx + dp(4f), lineY + dp(4f))
        canvas.drawRect(rect, paint)
        canvas.restore()

        text(
            canvas, "ADVANCED AI INTERFACE", cx, h * 0.635f, w * 0.028f,
            withAlpha(goldText, ramp(t, 0.8f, 1f)), 0.35f, true, Typeface.MONOSPACE
        )

        // boot lines
        val mono = Typeface.MONOSPACE
        val lineStep = h * 0.03f
        bootLines.forEachIndexed { i, (s, start) ->
            val c = if (i == bootLines.lastIndex) goldBright else goldMid
            text(
                canvas, s, w * 0.22f, h * 0.69f + i * lineStep, w * 0.032f,
                withAlpha(c, ramp(t, start, 0.3f)), 0.05f, false, mono
            )
        }

        // TAP TO ENTER
        val ba = ramp(t, 3.9f, 0.5f)
        if (ba > 0f) {
            val breathe = 0.7f + 0.3f * sin(t * 3f)
            val bw = w * 0.5f
            val bh = dp(44f)
            val by = h * 0.83f
            rect.set(cx - bw / 2f, by - bh / 2f, cx + bw / 2f, by + bh / 2f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1f)
            paint.color = withAlpha(goldBright, ba * breathe)
            canvas.drawRoundRect(rect, bh / 2f, bh / 2f, paint)
            text(
                canvas, "TAP TO ENTER", cx, by + w * 0.012f, w * 0.032f,
                withAlpha(goldBright, ba * breathe), 0.3f, true, mono
            )
        }

        // credit
        text(
            canvas, "DEVELOPED BY NIKHIL SHUKLA", cx, h * 0.955f, w * 0.024f,
            withAlpha(goldDim, fade), 0.3f, true, mono
        )

        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && !exiting) {
            val t = (SystemClock.uptimeMillis() - startMs) / 1000f
            if (t > 1.5f) {
                exiting = true
                animate().alpha(0f).setDuration(400).withEndAction {
                    onEnter(this)
                }.start()
            }
        }
        return true
    }
}