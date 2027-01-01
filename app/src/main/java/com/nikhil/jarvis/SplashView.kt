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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.MotionEvent
import android.view.View
import java.util.Locale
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

    private var tts: TextToSpeech? = null
    private var ttsReady = false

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

        // robot awaaz pehle se taiyaar rakho
        tts = TextToSpeech(context) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setPitch(0.5f)
                tts?.setSpeechRate(0.8f)
                ttsReady = true
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        val engine = tts
        tts = null
        if (engine != null) {
            // bolna poora hone do, phir band karo
            Handler(Looper.getMainLooper()).postDelayed(
                { engine.shutdown() },
                if (tapped) 7000L else 0L
            )
        }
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

    private fun powerUpSound() {
        Thread {
            try {
                val sr = 22050
                val n = (sr * 1.1f).toInt()
                val buf = ShortArray(n)
                var phase = 0.0
                for (i in 0 until n) {
                    val p = i / n.toFloat()
                    val f = 180.0 + 1500.0 * p * p
                    phase += 2.0 * Math.PI * f / sr
                    val env = (if (p < 0.08f) p / 0.08f else 1f) * (1f - p * 0.6f)
                    buf[i] = (sin(phase) * 9000 * env).toInt().toShort()
                }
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
                    .setBufferSizeInBytes(n * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, n)
                track.play()
                Thread.sleep(1300)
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

        // tap ke baad rings tez ghoomte hain
        val boost = e * e * 240f
        ring(canvas, cx, cy, radius, withAlpha(goldMid, fade * 0.8f), dp(5f), fxTicks, t * 9f + boost * 0.5f)
        ring(canvas, cx, cy, radius * 0.85f, withAlpha(goldDim, fade), dp(0.8f), null, 0f)
        ring(canvas, cx, cy, radius * 0.72f, withAlpha(goldBright, fade), dp(2f), fxB, -t * 16f - boost * 1.4f)
        ring(canvas, cx, cy, radius * 0.54f, withAlpha(goldMid, fade), dp(1f), fxC, t * 30f + boost * 2.2f)
        ring(canvas, cx, cy, radius * 0.40f, withAlpha(goldBright, fade), dp(1.5f), fxD, -t * 50f - boost * 3f)
        ring(canvas, cx, cy, radius * 0.23f, withAlpha(goldBright, fade), dp(1.5f), null, 0f)

        // core (tap ke baad bada hota hai)
        val coreBoost = 1f + 3f * ramp(e, 0f, 1.2f)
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
                val s = ramp(e, 0.15f + 0.3f * k, 1.1f)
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
        if (tapped && e < 1.4f) {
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

        // TAP TO ENTER  ->  ACCESS GRANTED
        val ba = ramp(t, 3.9f, 0.5f)
        val bw = w * 0.5f
        val bh = dp(44f)
        val by = h * 0.83f
        if (!tapped) {
            if (ba > 0f) {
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
            }
        } else {
            val fl = if (((e * 14f).toInt()) % 2 == 0) 1f else 0.35f
            val bw2 = w * 0.62f
            rect.set(cx - bw2 / 2f, by - bh / 2f, cx + bw2 / 2f, by + bh / 2f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1.5f)
            paint.color = withAlpha(goldBright, fl)
            canvas.drawRoundRect(rect, bh / 2f, bh / 2f, paint)
            text(
                canvas, "ACCESS GRANTED", cx, by + w * 0.013f, w * 0.036f,
                withAlpha(goldBright, fl), 0.3f, true, mono
            )
        }

        // credit
        text(
            canvas, "DEVELOPED BY NIKHIL SHUKLA", cx, h * 0.955f, w * 0.024f,
            withAlpha(goldDim, fade), 0.3f, true, mono
        )

        // sunehri roshni poori screen par fail jaati hai
        if (tapped && e > 1.2f) {
            val f = ramp(e, 1.2f, 0.8f)
            paint.style = Paint.Style.FILL
            paint.color = goldBright
            canvas.drawCircle(cx, cy, f * f * maxR, paint)
        }

        // sab khatam: dheere se gayab, neeche se app dikhega
        if (tapped && e > 2.0f && !fading) {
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
                powerUpSound()
                postDelayed({
                    if (ttsReady) {
                        tts?.speak(
                            "Access granted. All systems online. Jarvis is ready.",
                            TextToSpeech.QUEUE_FLUSH, null, "splash"
                        )
                    }
                }, 500)
            }
        }
        return true
    }
}