package com.nikhil.jarvis

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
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
    private val tfTitle = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private var startMs = 0L
    private var radius = 0f

    private var tapped = false
    private var tapMs = 0L
    private var fading = false

    // tap ke baad rings itne second me tez ghoom kar "lock" ho jaate hain
    private val lockDur = 1.3f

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

    // ring ka angle: tap se pehle dheere ghoomta hai,
    // tap ke baad tez ghoom kar dheema hota hai aur 0 degree par ruk jaata hai
    private fun ringAngle(v: Float, t: Float, e: Float, spins: Int): Float {
        if (!tapped) return v * t
        val tTap = (tapMs - startMs) / 1000f
        val a0 = v * tTap
        val a0m = ((a0 % 360f) + 360f) % 360f
        val dir = if (v >= 0f) 1f else -1f
        val extra = if (dir > 0f) (360f - a0m) % 360f else a0m
        val total = spins * 360f + extra
        val p = (e / lockDur).coerceIn(0f, 1f)
        val ease = 1f - (1f - p) * (1f - p) * (1f - p)
        return a0 + dir * total * ease
    }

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

    // sirf digital beep-beep
    private fun beepSound() {
        Thread {
            try {
                val sr = 22050
                val total = (sr * 0.26f).toInt()
                val buf = ShortArray(total)

                fun addBeep(startSec: Float, freq: Double) {
                    val s0 = (startSec * sr).toInt()
                    val len = (0.075f * sr).toInt()
                    val attack = (0.005f * sr).toInt()
                    val release = (0.015f * sr).toInt()
                    for (i in 0 until len) {
                        val idx = s0 + i
                        if (idx >= total) break
                        val sq = if (sin(2.0 * Math.PI * freq * i / sr) >= 0) 1.0 else -1.0
                        var env = 1.0
                        if (i < attack) env = i / attack.toDouble()
                        if (i > len - release) env = (len - i) / release.toDouble()
                        buf[idx] = (sq * 0.18 * 32767 * env).toInt().toShort()
                    }
                }

                addBeep(0f, 1500.0)
                addBeep(0.13f, 2100.0)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(total * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, total)
                track.play()
                Thread.sleep(500)
                track.release()
            } catch (e: Exception) {
            }
        }.start()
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
        val now = SystemClock.uptimeMillis()
        val t = (now - startMs) / 1000f
        val e = if (tapped) (now - tapMs) / 1000f else 0f

        canvas.drawColor(bg)

        val cx = w / 2f
        val cy = h * 0.29f
        val fade = ramp(t, 0f, 0.8f)
        val maxR = hypot(w, h)

        // upar se neeche jaati patli line
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        paint.color = withAlpha(goldBright, 0.22f)
        val sy = ((t * 0.2f) % 1f) * h
        canvas.drawLine(0f, sy, w, sy, paint)

        // rings: tap ke baad tez ghoom kar lock
        ring(canvas, cx, cy, radius, withAlpha(goldMid, fade * 0.8f), dp(5f), fxTicks, ringAngle(9f, t, e, 2))
        ring(canvas, cx, cy, radius * 0.85f, withAlpha(goldDim, fade), dp(0.8f), null, 0f)
        ring(canvas, cx, cy, radius * 0.72f, withAlpha(goldBright, fade), dp(2f), fxB, ringAngle(-16f, t, e, 3))
        ring(canvas, cx, cy, radius * 0.54f, withAlpha(goldMid, fade), dp(1f), fxC, ringAngle(30f, t, e, 4))
        ring(canvas, cx, cy, radius * 0.40f, withAlpha(goldBright, fade), dp(1.5f), fxD, ringAngle(-50f, t, e, 5))
        ring(canvas, cx, cy, radius * 0.23f, withAlpha(goldBright, fade), dp(1.5f), null, 0f)

        // lock hote hi chamak
        if (tapped && e >= lockDur && e < lockDur + 0.35f) {
            val k = 1f - ramp(e, lockDur, 0.35f)
            ring(canvas, cx, cy, radius * 0.85f, withAlpha(goldBright, k), dp(3f), null, 0f)
            ring(canvas, cx, cy, radius * 0.72f, withAlpha(goldBright, k), dp(3f), fxB, 0f)
            ring(canvas, cx, cy, radius * 0.40f, withAlpha(goldBright, k), dp(3f), fxD, 0f)
        }

        // core (button ke samne ke baad bada hota hai)
        val coreBoost = 1f + 3f * ramp(e, 0.5f, 0.9f)
        val pulse = 1f + 0.4f * sin(t * 3.14f)
        paint.style = Paint.Style.FILL
        if (tapped) {
            paint.color = withAlpha(goldBright, 0.25f)
            canvas.drawCircle(cx, cy, radius * 0.16f * coreBoost, paint)
        }
        paint.color = withAlpha(goldBright, fade)
        canvas.drawCircle(cx, cy, radius * 0.09f * pulse * coreBoost, paint)

        // shockwaves
        if (tapped) {
            for (k in 0..2) {
                val s = ramp(e, 0.6f + 0.3f * k, 1.0f)
                if (s > 0f && s < 1f) {
                    val r0 = radius * 0.2f
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = dp(2.5f) * (1f - s) + dp(0.5f)
                    paint.color = withAlpha(goldBright, (1f - s) * 0.9f)
                    canvas.drawCircle(cx, cy, r0 + (maxR * 0.6f - r0) * s, paint)
                }
            }
        }

        // title (tap ke baad glitch)
        val titleY = h * 0.58f
        val titleSize = w * 0.075f
        if (tapped && e > 0.6f && e < 1.7f) {
            val j = (Math.random().toFloat() - 0.5f) * 2f * dp(5f)
            text(canvas, "J.A.R.V.I.S", cx + j, titleY, titleSize, withAlpha(goldMid, 0.55f), 0.25f, true, tfTitle)
            text(canvas, "J.A.R.V.I.S", cx - j, titleY, titleSize, withAlpha(goldDim, 0.55f), 0.25f, true, tfTitle)
        }
        text(
            canvas, "J.A.R.V.I.S", cx, titleY, titleSize,
            withAlpha(goldBright, ramp(t, 0.3f, 1.2f)), 0.25f, true, tfTitle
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

        // boot lines (tap ke baad gayab)
        val mono = Typeface.MONOSPACE
        val lineStep = h * 0.03f
        val bootFade = 1f - ramp(e, 0f, 0.4f)
        bootLines.forEachIndexed { i, (s, start) ->
            val c = if (i == bootLines.lastIndex) goldBright else goldMid
            text(
                canvas, s, w * 0.22f, h * 0.69f + i * lineStep, w * 0.032f,
                withAlpha(c, ramp(t, start, 0.3f) * bootFade), 0.05f, false, mono
            )
        }

        // TAP TO ENTER button: tap par sikudkar core me sama jata hai
        val ba = ramp(t, 3.9f, 0.5f)
        val bw = w * 0.5f
        val bh = dp(44f)
        val by = h * 0.83f
        if (ba > 0f) {
            if (!tapped) {
                val breathe = 0.7f + 0.3f * sin(t * 3f)
                rect.set(cx - bw / 2f, by - bh / 2f, cx + bw / 2f, by + bh / 2f)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(1f)
                paint.color = withAlpha(goldBright, ba * breathe)
                canvas.drawRoundRect(rect, bh / 2f, bh / 2f, paint)
                text(
                    canvas, "TAP TO ENTER", cx, by + w * 0.012f, w * 0.032f,
                    withAlpha(goldBright, ba * breathe), 0.3f, true, mono
                )
            } else if (e < 0.6f) {
                val s = ramp(e, 0f, 0.6f)
                val ease = s * s
                val curW = bw * (1f - ease) + dp(6f) * ease
                val curH = bh * (1f - ease) + dp(6f) * ease
                val curY = by + (cy - by) * ease
                rect.set(cx - curW / 2f, curY - curH / 2f, cx + curW / 2f, curY + curH / 2f)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(1.5f)
                paint.color = withAlpha(goldBright, 1f - 0.4f * s)
                canvas.drawRoundRect(rect, curH / 2f, curH / 2f, paint)
            }
        }

        // credit
        text(
            canvas, "DEVELOPED BY NIKHIL SHUKLA", cx, h * 0.955f, w * 0.024f,
            withAlpha(goldDim, fade), 0.3f, true, mono
        )

        // sunehri roshni poori screen par fail jaati hai
        if (tapped && e > 1.8f) {
            val f = ramp(e, 1.8f, 0.7f)
            paint.style = Paint.Style.FILL
            paint.color = goldBright
            canvas.drawCircle(cx, cy, f * f * maxR, paint)
        }

        // sab khatam: dheere se gayab, neeche se app dikhega
        if (tapped && e > 2.6f && !fading) {
            fading = true
            animate().alpha(0f).setDuration(350).withEndAction {
                onEnter(this)
            }.start()
        }

        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && !tapped) {
            val t = (SystemClock.uptimeMillis() - startMs) / 1000f
            if (t > 1.5f) {
                tapped = true
                tapMs = SystemClock.uptimeMillis()
                beepSound()
            }
        }
        return true
    }
}