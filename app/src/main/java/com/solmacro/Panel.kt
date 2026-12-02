package com.solmacro

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

private const val WC = ViewGroup.LayoutParams.WRAP_CONTENT
private const val MC = ViewGroup.LayoutParams.MATCH_PARENT

private fun alphaOf(c: Int, a: Int): Int = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

class Glyph(ctx: Context, private val kind: Int) : View(ctx) {
    var color: Int = Color.WHITE
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        p.color = color
        p.style = Paint.Style.FILL
        p.strokeWidth = s * 0.1f
        p.strokeCap = Paint.Cap.ROUND
        when (kind) {
            PLAY -> {
                val t = Path()
                t.moveTo(cx - s * 0.22f, cy - s * 0.32f)
                t.lineTo(cx + s * 0.34f, cy)
                t.lineTo(cx - s * 0.22f, cy + s * 0.32f)
                t.close()
                c.drawPath(t, p)
            }
            BARS -> {
                c.drawRoundRect(RectF(cx - s * 0.38f, cy + s * 0.05f, cx - s * 0.18f, cy + s * 0.38f), 3f, 3f, p)
                c.drawRoundRect(RectF(cx - s * 0.1f, cy - s * 0.12f, cx + s * 0.1f, cy + s * 0.38f), 3f, 3f, p)
                c.drawRoundRect(RectF(cx + s * 0.18f, cy - s * 0.38f, cx + s * 0.38f, cy + s * 0.38f), 3f, 3f, p)
            }
            GEAR -> {
                p.style = Paint.Style.STROKE
                c.drawCircle(cx, cy, s * 0.2f, p)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val x1 = cx + (Math.cos(a) * s * 0.28).toFloat()
                    val y1 = cy + (Math.sin(a) * s * 0.28).toFloat()
                    val x2 = cx + (Math.cos(a) * s * 0.42).toFloat()
                    val y2 = cy + (Math.sin(a) * s * 0.42).toFloat()
                    c.drawLine(x1, y1, x2, y2, p)
                }
            }
            BOOK -> {
                c.drawRoundRect(RectF(cx - s * 0.4f, cy - s * 0.3f, cx - s * 0.03f, cy + s * 0.32f), 3f, 3f, p)
                c.drawRoundRect(RectF(cx + s * 0.03f, cy - s * 0.3f, cx + s * 0.4f, cy + s * 0.32f), 3f, 3f, p)
            }
            CLOCK -> {
                p.style = Paint.Style.STROKE
                c.drawCircle(cx, cy, s * 0.38f, p)
                c.drawLine(cx, cy, cx, cy - s * 0.22f, p)
                c.drawLine(cx, cy, cx + s * 0.16f, cy + s * 0.08f, p)
            }
            STAR -> {
                val t = Path()
                t.moveTo(cx, cy - s * 0.45f)
                t.quadTo(cx, cy, cx + s * 0.45f, cy)
                t.quadTo(cx, cy, cx, cy + s * 0.45f)
                t.quadTo(cx, cy, cx - s * 0.45f, cy)
                t.quadTo(cx, cy, cx, cy - s * 0.45f)
                t.close()
                c.drawPath(t, p)
            }
            BOLT -> {
                val t = Path()
                t.moveTo(cx + s * 0.1f, cy - s * 0.45f)
                t.lineTo(cx - s * 0.25f, cy + s * 0.05f)
                t.lineTo(cx, cy + s * 0.05f)
                t.lineTo(cx - s * 0.1f, cy + s * 0.45f)
                t.lineTo(cx + s * 0.25f, cy - s * 0.1f)
                t.lineTo(cx, cy - s * 0.1f)
                t.close()
                c.drawPath(t, p)
            }
            CHEV -> {
                p.style = Paint.Style.STROKE
                c.drawLine(cx - s * 0.12f, cy - s * 0.22f, cx + s * 0.12f, cy, p)
                c.drawLine(cx + s * 0.12f, cy, cx - s * 0.12f, cy + s * 0.22f, p)
            }
            else -> {
                p.style = Paint.Style.STROKE
                c.drawLine(cx - s * 0.25f, cy - s * 0.25f, cx + s * 0.25f, cy + s * 0.25f, p)
                c.drawLine(cx + s * 0.25f, cy - s * 0.25f, cx - s * 0.25f, cy + s * 0.25f, p)
            }
        }
    }

    companion object {
        const val PLAY = 0
        const val BARS = 1
        const val GEAR = 2
        const val BOOK = 3
        const val CLOCK = 4
        const val STAR = 5
        const val BOLT = 6
        const val CHEV = 7
        const val CLOSE = 8
    }
}


// Small switch: light blue track with a dark knob when ON, like the LuminFish design.
class Tog(ctx: Context, var on: Boolean, private val change: (Boolean) -> Unit) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val argb = ArgbEvaluator()
    private var pos = if (on) 1f else 0f
    private var anim: ValueAnimator? = null

    init {
        setOnClickListener {
            on = !on
            change(on)
            anim?.cancel()
            val a = ValueAnimator.ofFloat(pos, if (on) 1f else 0f)
            a.duration = 240
            a.interpolator = OvershootInterpolator(1.1f)
            a.addUpdateListener {
                pos = it.animatedValue as Float
                invalidate()
            }
            a.start()
            anim = a
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).setInterpolator(DecelerateInterpolator()).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(OvershootInterpolator(3f)).start()
        }
        return super.onTouchEvent(e)
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = pos.coerceIn(0f, 1f)
        val g = h * 0.08f
        if (t > 0.02f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = h * 0.22f
            p.color = alphaOf(Pal.GLOW, (70 * t).toInt())
            c.drawRoundRect(RectF(g, g, w - g, h - g), h / 2, h / 2, p)
        }
        p.style = Paint.Style.FILL
        p.color = argb.evaluate(t, 0xFF141C42.toInt(), 0xFFB4C8FF.toInt()) as Int
        c.drawRoundRect(RectF(g, g, w - g, h - g), h / 2, h / 2, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.07f
        p.color = argb.evaluate(t, 0x884A5FB0.toInt(), 0xFFE6EDFF.toInt()) as Int
        c.drawRoundRect(RectF(g, g, w - g, h - g), h / 2, h / 2, p)
        val kx = h / 2 + (w - h) * t
        p.style = Paint.Style.FILL
        p.color = argb.evaluate(t, 0xFF8A99D8.toInt(), 0xFF0B1030.toInt()) as Int
        c.drawCircle(kx, h / 2, h * 0.34f, p)
        if (t > 0.02f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = h * 0.05f
            p.color = alphaOf(Pal.ICE, (200 * t).toInt())
            c.drawCircle(kx, h / 2, h * 0.34f, p)
        }
    }
}

// The big "Toggle to start" switch. The knob slides, the label changes, a light sweeps across it while idle.
class StartToggle(ctx: Context) : View(ctx) {
    var on = false
        set(v) {
            if (field == v) return
            field = v
            slideTo(if (v) 1f else 0f)
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val argb = ArgbEvaluator()
    private val rect = RectF()
    private val tri = Path()
    private val mat = Matrix()
    private var sweep: LinearGradient? = null
    private var pos = 0f
    private var press = 0f
    private var breathe = 0f
    private var anim: ValueAnimator? = null
    private var loop: ValueAnimator? = null

    init { isClickable = true }

    private fun slideTo(t: Float) {
        anim?.cancel()
        val a = ValueAnimator.ofFloat(pos, t)
        a.duration = 330
        a.interpolator = OvershootInterpolator(1.2f)
        a.addUpdateListener {
            pos = it.animatedValue as Float
            invalidate()
        }
        a.start()
        anim = a
    }

    // moves the knob right away when tapped; refresh() puts it back if Start was refused
    fun optimistic() { slideTo(if (on) 0f else 1f) }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sweep = LinearGradient(0f, 0f, w * 0.4f, 0f, intArrayOf(0x00FFFFFF, 0x40BCD0FF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        alpha = 0f
        translationY = 24f
        animate().alpha(1f).translationY(0f).setStartDelay(160).setDuration(420).setInterpolator(DecelerateInterpolator()).start()
        loop?.cancel()
        val l = ValueAnimator.ofFloat(0f, 1f)
        l.duration = 1800
        l.repeatCount = ValueAnimator.INFINITE
        l.interpolator = LinearInterpolator()
        l.addUpdateListener {
            breathe = ((Math.sin(SystemClock.uptimeMillis() / 380.0) + 1.0) / 2.0).toFloat()
            invalidate()
        }
        l.start()
        loop = l
    }

    override fun onDetachedFromWindow() {
        loop?.cancel()
        anim?.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { press = 1f; animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).setInterpolator(DecelerateInterpolator()).start() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                press = 0f
                animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(3f)).start()
            }
        }
        return super.onTouchEvent(e)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = pos.coerceIn(0f, 1f)
        val pad = h * 0.12f
        val kr = h / 2 - pad
        val g = h * 0.04f
        // glow around the track
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.12f
        p.color = alphaOf(if (t > 0.5f) Pal.OK else Pal.GLOW, (25 + 60 * breathe).toInt())
        rect.set(g, g, w - g, h - g)
        c.drawRoundRect(rect, h / 2, h / 2, p)
        // track
        p.style = Paint.Style.FILL
        p.color = argb.evaluate(t, 0xFF0B1236.toInt(), 0xFF10382E.toInt()) as Int
        c.drawRoundRect(rect, h / 2, h / 2, p)
        // light sweep
        val sw = sweep
        if (sw != null && t < 0.5f) {
            val x = -w * 0.4f + ((SystemClock.uptimeMillis() % 2600L) / 2600f) * w * 1.4f
            mat.setTranslate(x, 0f)
            sw.setLocalMatrix(mat)
            sweepP.shader = sw
            c.save()
            val clip = Path()
            clip.addRoundRect(rect, h / 2, h / 2, Path.Direction.CW)
            c.clipPath(clip)
            c.drawRect(0f, 0f, w, h, sweepP)
            c.restore()
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.05f
        p.color = argb.evaluate(t, 0xCC8FB4FF.toInt(), 0xDD38D39F.toInt()) as Int
        c.drawRoundRect(rect, h / 2, h / 2, p)
        // knob
        val kx = pad + kr + (w - 2 * pad - 2 * kr) * t
        val ks = 1f - 0.08f * press
        p.style = Paint.Style.FILL
        p.color = Pal.ICE
        c.drawCircle(kx, h / 2, kr * ks, p)
        p.color = 0xFF0A1030.toInt()
        if (t < 0.999f) {
            p.alpha = (255 * (1f - t)).toInt()
            tri.reset()
            tri.moveTo(kx - kr * 0.28f, h / 2 - kr * 0.42f)
            tri.lineTo(kx + kr * 0.46f, h / 2)
            tri.lineTo(kx - kr * 0.28f, h / 2 + kr * 0.42f)
            tri.close()
            c.drawPath(tri, p)
        }
        if (t > 0.001f) {
            p.color = 0xFF0A1030.toInt()
            p.alpha = (255 * t).toInt()
            c.drawRoundRect(RectF(kx - kr * 0.32f, h / 2 - kr * 0.32f, kx + kr * 0.32f, h / 2 + kr * 0.32f), kr * 0.08f, kr * 0.08f, p)
        }
        val label = if (t >= 0.5f) "Toggle to stop" else "Toggle to start"
        p.style = Paint.Style.FILL
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = h * 0.34f
        p.textAlign = Paint.Align.CENTER
        val a = Math.abs(t - 0.5f) * 2f
        p.color = Pal.ICE
        p.alpha = (255 * a).toInt()
        val rightC = (kx + kr + w) / 2f
        val leftC = (kx - kr) / 2f
        val tx = if (t < 0.5f) rightC else leftC
        c.drawText(label, tx, h / 2 - (p.descent() + p.ascent()) / 2f, p)
        p.alpha = 255
        p.textAlign = Paint.Align.LEFT
    }
}

// Little bar chart: catches in each of the last minutes. Bars grow smoothly when new numbers arrive.
class Spark(ctx: Context) : View(ctx) {
    private var data = IntArray(20)
    private var shown = FloatArray(20)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var anim: ValueAnimator? = null

    fun set(d: IntArray) {
        if (d.size != data.size || d.contentEquals(data)) return
        val from = shown.copyOf()
        data = d.copyOf()
        anim?.cancel()
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 500
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener {
            val f = it.animatedValue as Float
            for (i in shown.indices) shown[i] = from[i] + (data[i] - from[i]) * f
            invalidate()
        }
        a.start()
        anim = a
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val n = shown.size
        val slot = w / n
        var mx = 1f
        for (v in shown) if (v > mx) mx = v
        p.style = Paint.Style.FILL
        for (i in 0 until n) {
            val bh = maxOf(3f, (h - 4f) * shown[i] / mx)
            p.color = if (i == n - 1) Pal.GLOW else 0x4D8FB4FF
            c.drawRoundRect(RectF(i * slot + slot * 0.15f, h - bh, (i + 1) * slot - slot * 0.15f, h), 4f, 4f, p)
        }
    }
}

// The big emblem in the middle of the Macro page: it is the start button too. Glow, orbiting planet,
// twinkling stars, a ring that spins while the macro runs, ripple when tapped.
class PlayBtn(ctx: Context) : View(ctx) {
    // 0 = idle, 1 = running
    var mode = 0
        set(v) {
            if (field == v) return
            field = v
            startRipple()
        }
    var paused = false

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spk = Path()
    private val argb = ArgbEvaluator()
    private val emblem: Bitmap? = try {
        BitmapFactory.decodeResource(ctx.resources, R.drawable.lumin_emblem, BitmapFactory.Options().apply { inScaled = false })
    } catch (e: Throwable) { null }

    private var angle = 0f
    private var spd = 30f
    private var lastT = 0L
    private var tint = Pal.GLOW
    private var ripple = 0f
    private var press = 0f
    private var loop: ValueAnimator? = null
    private var rippleAnim: ValueAnimator? = null
    private var pressAnim: ValueAnimator? = null

    private fun startRipple() {
        rippleAnim?.cancel()
        val a = ValueAnimator.ofFloat(0.001f, 1f)
        a.duration = 700
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener {
            ripple = it.animatedValue as Float
            if (ripple >= 1f) ripple = 0f
            invalidate()
        }
        a.start()
        rippleAnim = a
    }

    private fun pressTo(target: Float) {
        pressAnim?.cancel()
        val a = ValueAnimator.ofFloat(press, target)
        if (target > 0f) {
            a.duration = 110
            a.interpolator = DecelerateInterpolator()
        } else {
            a.duration = 420
            a.interpolator = OvershootInterpolator(3f)
        }
        a.addUpdateListener {
            press = it.animatedValue as Float
            invalidate()
        }
        a.start()
        pressAnim = a
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> pressTo(1f)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressTo(0f)
        }
        return super.onTouchEvent(e)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        alpha = 0f
        scaleX = 0.7f
        scaleY = 0.7f
        animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(80).setDuration(520)
            .setInterpolator(OvershootInterpolator(1.6f)).start()
        lastT = SystemClock.uptimeMillis()
        loop?.cancel()
        val l = ValueAnimator.ofFloat(0f, 1f)
        l.duration = 1000
        l.repeatCount = ValueAnimator.INFINITE
        l.interpolator = LinearInterpolator()
        l.addUpdateListener {
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastT).coerceIn(0L, 100L)) / 1000f
            lastT = now
            val targetSpd = if (mode == 1) (if (paused) 0f else 150f) else 30f
            spd += (targetSpd - spd) * minOf(1f, dt * 4f)
            angle = (angle + spd * dt) % 360f
            val targetCol = if (mode == 1) (if (paused) Pal.WARN else Pal.OK) else Pal.GLOW
            tint = argb.evaluate(minOf(1f, dt * 5f), tint, targetCol) as Int
            invalidate()
        }
        l.start()
        loop = l
    }

    override fun onDetachedFromWindow() {
        loop?.cancel()
        rippleAnim?.cancel()
        pressAnim?.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun spark(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        spk.reset()
        spk.moveTo(x, y - s)
        spk.quadTo(x, y, x + s, y)
        spk.quadTo(x, y, x, y + s)
        spk.quadTo(x, y, x - s, y)
        spk.quadTo(x, y, x, y - s)
        spk.close()
        p.style = Paint.Style.FILL
        p.color = alphaOf(Color.WHITE, (255 * a).toInt())
        c.drawPath(spk, p)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val base = minOf(width, height) * 0.5f
        val now = SystemClock.uptimeMillis()
        val breath = ((Math.sin(now / 650.0) + 1.0) / 2.0).toFloat()
        val r = base * (1f - 0.06f * press)
        // breathing glow
        p.style = Paint.Style.FILL
        p.color = alphaOf(tint, (16 + 34 * breath).toInt())
        c.drawCircle(cx, cy, r * (0.95f + 0.1f * breath), p)
        // emblem
        val em = emblem
        if (em != null) {
            val ew = minOf(width * 0.96f, r * 2f * em.width / em.height * 0.98f)
            val eh = ew * em.height / em.width
            val sc = 1f + 0.025f * breath - 0.05f * press
            c.save()
            c.rotate(1.6f * Math.sin(now / 1100.0).toFloat(), cx, cy)
            c.scale(sc, sc, cx, cy)
            c.drawBitmap(em, null, RectF(cx - ew / 2, cy - eh / 2, cx + ew / 2, cy + eh / 2), bmpP)
            c.restore()
        }
        // orbiting planet on a tilted ring
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f
        p.color = 0x558FB4FF
        c.save()
        c.rotate(-18f, cx, cy)
        val ra = r * 1.55f
        val rb = r * 0.5f
        c.drawOval(RectF(cx - ra, cy - rb, cx + ra, cy + rb), p)
        val t = Math.toRadians(angle.toDouble())
        val px = cx + (Math.cos(t) * ra).toFloat()
        val py = cy + (Math.sin(t) * rb).toFloat()
        p.style = Paint.Style.FILL
        p.color = alphaOf(tint, 90)
        c.drawCircle(px, py, r * 0.12f, p)
        p.color = Color.WHITE
        c.drawCircle(px, py, r * 0.06f, p)
        c.restore()
        // twinkling sparkles
        val a1 = ((Math.sin(now / 420.0) + 1.0) / 2.0).toFloat()
        val a2 = ((Math.sin(now / 530.0 + 2.0) + 1.0) / 2.0).toFloat()
        val a3 = ((Math.sin(now / 610.0 + 4.0) + 1.0) / 2.0).toFloat()
        spark(c, cx - r * 1.45f, cy - r * 0.55f, r * (0.08f + 0.09f * a1), 0.25f + 0.75f * a1)
        spark(c, cx + r * 1.45f, cy + r * 0.5f, r * (0.07f + 0.09f * a2), 0.25f + 0.75f * a2)
        spark(c, cx + r * 0.5f, cy - r * 0.85f, r * (0.05f + 0.07f * a3), 0.25f + 0.75f * a3)
        // spinning arc while running
        if (mode == 1) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = r * 0.07f
            p.strokeCap = Paint.Cap.ROUND
            p.color = alphaOf(tint, 235)
            val rr = r * 0.82f
            c.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), angle * 2f, 80f, false, p)
            p.strokeCap = Paint.Cap.BUTT
        }
        // tap ripple
        if (ripple > 0f) {
            p.style = Paint.Style.STROKE
            val rad = r * 0.5f + (r * 1.4f) * ripple
            p.strokeWidth = r * 0.06f * (1f - ripple) + 1f
            p.color = alphaOf(tint, (170 * (1f - ripple)).toInt())
            c.drawCircle(cx, cy, rad, p)
        }
    }
}

class PanelUi(private val svc: MacroService, private val widthPx: Int, private val heightPx: Int) {
    private val ctx: Context = svc
    private val d = ctx.resources.displayMetrics.density
    private val ui = Handler(Looper.getMainLooper())
    val root = FrameLayout(ctx)
    private val pages = ArrayList<View>()
    private var hint: ObjectAnimator? = null
    private var dotAnim: ObjectAnimator? = null
    private var noticeUntil = 0L
    private var firstPage = true
    private var curPage = 0
    private val checkRows = ArrayList<TextView>()
    private val checkState = IntArray(3) { -1 }
    private val introViews = ArrayList<View>()
    private lateinit var checkBox: LinearLayout
    private lateinit var toggle: StartToggle
    private lateinit var spark: Spark

    // header
    private lateinit var pill: TextView
    private lateinit var titleSub: TextView
    private lateinit var dot: View
    private lateinit var headBtn: FrameLayout
    private lateinit var headIcon: ImageView
    // auto fish page
    private lateinit var play: PlayBtn
    private lateinit var tapT: TextView
    private lateinit var tapS: TextView
    private lateinit var pauseB: TextView
    private lateinit var vCatch: TextView
    private lateinit var vTime: TextView
    private lateinit var vState: TextView
    private lateinit var statsText: TextView
    // home page
    private lateinit var precV: TextView
    private lateinit var srvV: TextView
    private lateinit var searchEt: EditText
    private lateinit var resultsBox: LinearLayout
    private lateinit var tileFishSub: TextView
    private lateinit var tileWifiSub: TextView
    private lateinit var heatV: TextView
    private val listSubs = ArrayList<TextView>()
    private val tapVals = ArrayList<TextView>()
    private val capVals = ArrayList<TextView>()

    private val PG_HOME = 0
    private val PG_FISH = 1
    private val PG_STATS = 2
    private val PG_MORE = 3
    private val PG_CREDITS = 4
    private val PG_SELL = 5
    private val PG_REEL = 6
    private val PG_WATCH = 7
    private val PG_GEN = 8
    private val PG_SEARCH = 9

    private val cBg = 0xFF0E131A.toInt()
    private val cHead = 0xFF141A22.toInt()
    private val cCard = 0xFF171D27.toInt()
    private val cChip = 0xFF1E2633.toInt()
    private val cLine = 0xFF283142.toInt()
    private val cTx = 0xFFEAEDF7.toInt()
    private val cMu = 0xFF8A93A6.toInt()
    private val cBlue = 0xFF0A63FF.toInt()

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 500)
        }
    }

    private val muted = cMu
    private val line = cLine

    private fun dp(v: Int) = (v * d).toInt()

    // press squish for anything tappable (returns false so the normal click still happens)
    private fun <T : View> fx(v: T): T {
        v.setOnTouchListener { x, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80)
                    .setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).setDuration(240)
                    .setInterpolator(OvershootInterpolator(3f)).start()
            }
            false
        }
        return v
    }

    // changes a text and gives it a little pop when it is different
    private fun bump(t: TextView, text: String) {
        if (t.text.toString() == text) return
        t.text = text
        t.scaleX = 1.12f
        t.scaleY = 1.12f
        t.animate().scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(OvershootInterpolator(2.2f)).start()
    }

    private fun fadeColor(t: TextView, to: Int) {
        val from = t.currentTextColor
        if (from == to) return
        ObjectAnimator.ofArgb(t, "textColor", from, to).apply {
            duration = 260
            start()
        }
    }

    private fun shake(v: View) {
        val s = dp(10).toFloat()
        ObjectAnimator.ofFloat(v, "translationX", 0f, -s, s, -s * 0.8f, s * 0.8f, -s * 0.4f, 0f).apply {
            duration = 400
            start()
        }
    }

    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    private fun lin(o: Int) = LinearLayout(ctx).apply { orientation = o }
    private fun flp(w: Int, h: Int) = FrameLayout.LayoutParams(w, h)

    private fun shape(fill: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun tv(t: String, sp: Float, color: Int = cTx, bold: Boolean = false) = TextView(ctx).apply {
        text = t
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, sp)
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    // ---------------- settings list (also what Search looks through) ----------------
    private class Entry(val cat: Int, val label: String, val build: (LinearLayout) -> Unit)
    private val entries = ArrayList<Entry>()
    private val tools = ArrayList<Pair<String, () -> Unit>>()
    private val catNames = listOf("Selling", "Reeling", "Watchers", "General")

    private fun tEntry(cat: Int, label: String, key: String) { entries.add(Entry(cat, label) { row(it, label, tog(key)) }) }
    private fun cEntry(cat: Int, label: String, key: String, opts: IntArray, w: Int, fmt: (Int) -> String) {
        entries.add(Entry(cat, label) { row(it, label, cycle(key, opts, fmt), w) })
    }

    private fun defineEntries() {
        // selling
        tEntry(0, "Auto Sell", "sell")
        cEntry(0, "Sell trigger", "sellmode", intArrayOf(0, 1, 2), 74) { if (it == 0) "Catches" else if (it == 1) "Time" else "Either" }
        cEntry(0, "Sell every N catches", "every", intArrayOf(5, 10, 20, 30, 50, 100), 52) { it.toString() }
        cEntry(0, "Sell every N min", "sellmin", intArrayOf(5, 10, 15, 30, 60), 52) { it.toString() }
        tEntry(0, "Tap Confirm after Sell all", "sellconf")
        // reeling
        tEntry(1, "Precision taps", "tapeng")
        tEntry(1, "Timed tapping", "tapmode")
        cEntry(1, "Tap precision", "tapprec", intArrayOf(0, 1, 2), 62) { if (it == 0) "Normal" else if (it == 1) "High" else "Max" }
        tEntry(1, "Adaptive speed", "adaptfps")
        tEntry(1, "Find buttons on screen", "scene")
        tEntry(1, "Teal bar detector", "tealui")
        tEntry(1, "OpenCV detect", "cv")
        tEntry(1, "Any zone colour", "anyzone")
        tEntry(1, "Show tap dots", "tapdots")
        tEntry(1, "One tap at zone edge", "edgetap")
        tEntry(1, "Save pictures when unsure", "savepics")
        tEntry(1, "Learn my buttons", "learnpics")
        entries.add(Entry(1, "Tap delay") { a ->
            val t = tv("", 13f, cTx)
            t.gravity = Gravity.CENTER
            t.background = shape(cChip, 12)
            t.setOnClickListener {
                val opts = intArrayOf(50, 70, 90, 120)
                val cur = Cfg.get(ctx, "tapms")
                var nxt = opts[0]
                for (k in opts.indices) if (opts[k] == cur && k + 1 < opts.size) nxt = opts[k + 1]
                Cfg.put(ctx, "tapms", nxt)
                refresh()
            }
            tapVals.add(t)
            row(a, "Tap delay", t, 62)
        })
        // watchers
        tEntry(2, "Biome watch", "bio")
        tEntry(2, "Word watch", "watch")
        tEntry(2, "Auto rejoin", "rejoin")
        tEntry(2, "Auto join private server", "autojoin")
        tEntry(2, "Anti-AFK", "afk")
        // general
        tEntry(3, "AI Autopilot", "ai")
        tEntry(3, "Smart timing", "smart")
        tEntry(3, "Click recovery", "recover")
        tEntry(3, "Anti-freeze", "freeze")
        tEntry(3, "Verify catches", "verify")
        tEntry(3, "Animations", "anim")
        tEntry(3, "Screenshots", "shoton")
        tEntry(3, "Debug overlay", "debug")
        entries.add(Entry(3, "Screen capture") { a ->
            val t = tv("", 13f, cTx)
            t.gravity = Gravity.CENTER
            t.background = shape(cChip, 12)
            t.setOnClickListener {
                if (!Cap.active) svc.openApp(true)
                else { Cap.release(); ctx.stopService(android.content.Intent(ctx, CaptureService::class.java)) }
            }
            capVals.add(t)
            row(a, "Screen capture (tap to close)", t, 70)
        })
        // tools
        tools.add(Pair<String, () -> Unit>("Set biome area (for biome watch)", { svc.closePanel(); svc.setBiomeRegion() }))
        tools.add(Pair<String, () -> Unit>("Test biome read (shows what it sees)", { svc.closePanel(); svc.testBiome() }))
        tools.add(Pair<String, () -> Unit>("Send test biome message", { Hook.biomeTest(ctx); svc.toastPublic("Sent a sample RAINY message") }))
        tools.add(Pair<String, () -> Unit>("Set watch area (words like Mari, Jester, auras)", { svc.closePanel(); svc.setWatchRegion() }))
        tools.add(Pair<String, () -> Unit>("Set extra points P1-P6 (for timed tasks)", { svc.closePanel(); svc.setExtraPoints() }))
        tools.add(Pair<String, () -> Unit>("Test tap (shows where LuminFish taps)", { svc.closePanel(); svc.testTap() }))
        tools.add(Pair<String, () -> Unit>("Test detection", { svc.test() }))
        tools.add(Pair<String, () -> Unit>("Test buttons (Fish / Exit / X)", { svc.testButtons() }))
        tools.add(Pair<String, () -> Unit>("Turn on screen capture (needed)", { svc.openApp(true) }))
        tools.add(Pair<String, () -> Unit>("Reset all-time statistics", { Stats.reset(ctx) }))
        tools.add(Pair<String, () -> Unit>("Open app settings", { svc.openApp(false) }))
    }

    init {
        defineEntries()
        val rr = 26f * d
        root.clipToOutline = true
        root.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, rr) }
        }
        root.setBackgroundColor(cBg)
        // the photo or GIF the user picked in the app (Look > Panel background)
        val bgd = PanelBg.load(ctx, 1280)
        if (bgd != null) {
            val iv = ImageView(ctx)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.setImageDrawable(bgd)
            root.addView(iv, flp(MC, MC))
            val dim = View(ctx)
            dim.setBackgroundColor(Color.argb((Cfg.get(ctx, "bg_dim").coerceIn(40, 95) * 255) / 100, 8, 11, 17))
            root.addView(dim, flp(MC, MC))
        }

        val col = lin(LinearLayout.VERTICAL)
        val head = header()
        col.addView(head, lp(MC, WC))
        col.addView(View(ctx).apply { setBackgroundColor(cLine) }, lp(MC, 1))
        val center = FrameLayout(ctx)
        pages.add(scroll(homePage()))
        pages.add(scroll(sub("Auto fish", PG_HOME, pageMacro())))
        pages.add(scroll(sub("Stats", PG_MORE, pageStats())))
        pages.add(scroll(morePage()))
        pages.add(scroll(sub("Credits", PG_MORE, pageCredits())))
        for (i in 0..3) pages.add(scroll(sub(catNames[i], PG_HOME, catCard(i))))
        pages.add(scroll(searchPage()))
        for (p in pages) center.addView(p, flp(MC, MC))
        col.addView(center, lp(MC, 0, 1f))
        root.addView(col, flp(MC, MC))
        introViews.add(head)
        introViews.add(center)
        showPage(PG_HOME)
        refresh()
    }

    private fun scroll(v: View): ScrollView = ScrollView(ctx).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(dp(12))
        setPadding(0, 0, 0, dp(6))
        clipToPadding = false
        addView(v, ViewGroup.LayoutParams(MC, WC))
    }

    // the parts slide in one after another when the panel opens
    private fun intro() {
        for ((i, v) in introViews.withIndex()) {
            v.alpha = 0f
            v.translationY = dp(14).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(60L + i * 70L).setDuration(380)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    fun start() {
        intro()
        ui.post(tick)
        dotAnim?.cancel()
        dotAnim = ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.35f).apply {
            duration = 900
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    fun stop() {
        ui.removeCallbacks(tick)
        hint?.cancel()
        hint = null
        dotAnim?.cancel()
        dotAnim = null
        closeKeyboard()
    }

    private fun closeKeyboard() {
        try {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(root.windowToken, 0)
        } catch (e: Exception) { }
        svc.setPanelFocusable(false)
    }

    // drag dots, a blue Start / Stop square, the status text and a close button
    private fun header(): View {
        val h = lin(LinearLayout.HORIZONTAL)
        h.gravity = Gravity.CENTER_VERTICAL
        h.setBackgroundColor(cHead)
        h.setPadding(dp(4), dp(12), dp(14), dp(12))
        h.addView(DotsHandle(ctx), lp(dp(28), dp(56)))
        headBtn = FrameLayout(ctx)
        headBtn.background = shape(cBlue, 18)
        headIcon = ImageView(ctx)
        headIcon.setImageResource(R.drawable.ic_play)
        headBtn.addView(headIcon, flp(dp(28), dp(28)).apply { gravity = Gravity.CENTER })
        headBtn.setOnClickListener { tryStart() }
        fx(headBtn)
        h.addView(headBtn, lp(dp(56), dp(56)).apply { leftMargin = dp(2) })
        val titles = lin(LinearLayout.VERTICAL)
        pill = tv("Ready to start", 18f, cTx, true)
        pill.maxLines = 1
        titleSub = tv("", 13.5f, cMu)
        titleSub.maxLines = 2
        titleSub.ellipsize = android.text.TextUtils.TruncateAt.END
        titles.addView(pill)
        titles.addView(titleSub)
        h.addView(titles, lp(0, WC, 1f).apply { leftMargin = dp(14) })
        dot = View(ctx)
        val x = Glyph(ctx, Glyph.CLOSE)
        x.color = 0xFFB7BECC.toInt()
        val xf = FrameLayout(ctx)
        xf.addView(x, flp(dp(20), dp(20)).apply { gravity = Gravity.CENTER })
        xf.setOnClickListener { svc.closePanel() }
        fx(xf)
        h.addView(xf, lp(dp(40), dp(40)))
        return h
    }

    // a page that opens from the home page: a back arrow with the title, then the content
    private fun sub(title: String, backTo: Int, content: View): View {
        val c = lin(LinearLayout.VERTICAL)
        c.setPadding(dp(12), dp(10), dp(12), dp(14))
        val b = lin(LinearLayout.HORIZONTAL)
        b.gravity = Gravity.CENTER_VERTICAL
        b.setPadding(dp(4), dp(4), dp(4), dp(10))
        val g = Glyph(ctx, Glyph.CHEV)
        g.color = 0xFFB7BECC.toInt()
        g.rotation = 180f
        b.addView(g, lp(dp(20), dp(20)))
        b.addView(tv(title, 20f, cTx, true), lp(WC, WC).apply { leftMargin = dp(8) })
        b.setOnClickListener { showPage(backTo) }
        fx(b)
        c.addView(b, lp(MC, WC))
        c.addView(content, lp(MC, WC))
        return c
    }

    private fun flatCard(r: Int = 20): LinearLayout {
        val c = lin(LinearLayout.VERTICAL)
        c.background = shape(cCard, r)
        c.setPadding(dp(14), dp(12), dp(14), dp(14))
        return c
    }

    private fun card(title: String?, kind: Int = Glyph.STAR, both: Boolean = false): LinearLayout {
        val c = flatCard()
        if (title != null) c.addView(tv(title, 16f, cTx, true), lp(MC, WC).apply { bottomMargin = dp(2) })
        return c
    }

    // ---------------- home page ----------------
    private fun dropCard(label: String, iconRes: Int, click: () -> Unit): Pair<View, TextView> {
        val c = lin(LinearLayout.HORIZONTAL)
        c.gravity = Gravity.CENTER_VERTICAL
        c.background = shape(cCard, 18)
        c.setPadding(dp(14), dp(12), dp(10), dp(12))
        if (iconRes != 0) {
            val ic = ImageView(ctx)
            ic.setImageResource(iconRes)
            ic.setColorFilter(0xFFB7BECC.toInt())
            c.addView(ic, lp(dp(22), dp(22)).apply { rightMargin = dp(10) })
        }
        val t = lin(LinearLayout.VERTICAL)
        t.addView(tv(label, 12.5f, cMu, true))
        val v = tv("", 17f, cTx, true)
        v.maxLines = 1
        t.addView(v)
        c.addView(t, lp(0, WC, 1f))
        val g = Glyph(ctx, Glyph.CHEV)
        g.color = cMu
        g.rotation = 90f
        c.addView(g, lp(dp(18), dp(18)))
        c.setOnClickListener { click() }
        fx(c)
        return Pair(c, v)
    }

    private fun bigTile(iconRes: Int, title: String, click: () -> Unit): Pair<View, TextView> {
        val c = lin(LinearLayout.VERTICAL)
        c.gravity = Gravity.CENTER_HORIZONTAL
        c.background = shape(cCard, 18)
        c.setPadding(dp(8), dp(16), dp(8), dp(16))
        val chip = FrameLayout(ctx)
        chip.background = shape(cChip, 20)
        val ic = ImageView(ctx)
        ic.setImageResource(iconRes)
        ic.setColorFilter(0xFF5CA3FF.toInt())
        chip.addView(ic, flp(dp(32), dp(32)).apply { gravity = Gravity.CENTER })
        c.addView(chip, lp(dp(62), dp(62)))
        c.addView(tv(title, 17f, cTx, true), lp(WC, WC).apply { topMargin = dp(10) })
        val s = tv("", 13.5f, cMu)
        s.maxLines = 1
        s.ellipsize = android.text.TextUtils.TruncateAt.END
        s.gravity = Gravity.CENTER
        c.addView(s, lp(WC, WC).apply { topMargin = dp(2) })
        c.setOnClickListener { click() }
        fx(c)
        return Pair(c, s)
    }

    private fun listRow(c: LinearLayout, title: String, last: Boolean, rightText: TextView?, click: () -> Unit): TextView {
        val r = lin(LinearLayout.HORIZONTAL)
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(4), dp(14), dp(4), dp(14))
        val t = lin(LinearLayout.VERTICAL)
        t.addView(tv(title, 18f, cTx, true))
        val sub = tv("", 13.5f, cMu)
        if (rightText == null) t.addView(sub)
        r.addView(t, lp(0, WC, 1f))
        if (rightText != null) r.addView(rightText, lp(WC, WC).apply { rightMargin = dp(8) })
        val g = Glyph(ctx, Glyph.CHEV)
        g.color = cMu
        r.addView(g, lp(dp(18), dp(18)))
        r.setOnClickListener { click() }
        fx(r)
        c.addView(r, lp(MC, WC))
        if (!last) c.addView(View(ctx).apply { setBackgroundColor(cLine) }, lp(MC, 1))
        return sub
    }

    private fun homePage(): View {
        val c = lin(LinearLayout.VERTICAL)
        c.setPadding(dp(12), dp(12), dp(12), dp(14))
        // two dropdown style cards: tap precision and server
        val r1 = lin(LinearLayout.HORIZONTAL)
        val prec = dropCard("Precision", 0) {
            val cur = Cfg.get(ctx, "tapprec")
            Cfg.put(ctx, "tapprec", if (cur >= 2) 0 else cur + 1)
            refresh()
        }
        precV = prec.second
        val srv = dropCard("Server", R.drawable.ic_link) {
            val link = Cfg.gets(ctx, "pslink").trim()
            if (link.isEmpty()) svc.toastPublic("Add a private server link in the app (Server page)")
            else {
                Cfg.put(ctx, "autojoin", if (Cfg.get(ctx, "autojoin") == 1) 0 else 1)
                refresh()
            }
        }
        srvV = srv.second
        r1.addView(prec.first, lp(0, WC, 1f))
        r1.addView(srv.first, lp(0, WC, 1f).apply { leftMargin = dp(10) })
        c.addView(r1, lp(MC, WC))
        // search
        val sb = lin(LinearLayout.HORIZONTAL)
        sb.gravity = Gravity.CENTER_VERTICAL
        sb.background = shape(cCard, 18)
        sb.setPadding(dp(16), dp(4), dp(14), dp(4))
        sb.addView(SearchIcon(ctx), lp(dp(24), dp(24)))
        searchEt = EditText(ctx)
        searchEt.hint = "Search settings"
        searchEt.setHintTextColor(0xFF6B7385.toInt())
        searchEt.setTextColor(cTx)
        searchEt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 17f)
        searchEt.background = null
        searchEt.setSingleLine(true)
        searchEt.imeOptions = EditorInfo.IME_ACTION_DONE
        searchEt.setPadding(dp(14), dp(12), 0, dp(12))
        searchEt.setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                svc.setPanelFocusable(true)
                v.requestFocus()
                try {
                    (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(v, 0)
                } catch (ex: Exception) { }
            }
            false
        }
        searchEt.setOnEditorActionListener { _, _, _ -> closeKeyboard(); true }
        searchEt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c1: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c1: Int) {}
            override fun afterTextChanged(s: Editable?) { runSearch(s?.toString() ?: "") }
        })
        sb.addView(searchEt, lp(0, WC, 1f))
        c.addView(sb, lp(MC, WC).apply { topMargin = dp(10) })
        // two big tiles
        val r2 = lin(LinearLayout.HORIZONTAL)
        val t1 = bigTile(R.drawable.ic_fish, "Fishing") { showPage(PG_FISH) }
        tileFishSub = t1.second
        val t2 = bigTile(R.drawable.ic_wifi, "Wireless") { svc.openApp(false) }
        tileWifiSub = t2.second
        r2.addView(t1.first, lp(0, WC, 1f))
        r2.addView(t2.first, lp(0, WC, 1f).apply { leftMargin = dp(10) })
        c.addView(r2, lp(MC, WC).apply { topMargin = dp(10) })
        // list
        val lc = lin(LinearLayout.VERTICAL)
        lc.background = shape(cCard, 20)
        lc.setPadding(dp(14), dp(4), dp(14), dp(4))
        listSubs.add(listRow(lc, "Selling", false, null) { showPage(PG_SELL) })
        listSubs.add(listRow(lc, "Reeling", false, null) { showPage(PG_REEL) })
        listSubs.add(listRow(lc, "Watchers", false, null) { showPage(PG_WATCH) })
        listSubs.add(listRow(lc, "General", false, null) { showPage(PG_GEN) })
        listSubs.add(listRow(lc, "More", false, null) { showPage(PG_MORE) })
        heatV = tv("--", 18f, cMu)
        listRow(lc, "Phone heat", true, heatV) { }
        c.addView(lc, lp(MC, WC).apply { topMargin = dp(10) })
        return c
    }

    private fun catCard(i: Int): View {
        val c = flatCard()
        for (e in entries) if (e.cat == i) e.build(c)
        return c
    }

    private fun morePage(): View {
        val c = lin(LinearLayout.VERTICAL)
        c.setPadding(dp(12), dp(10), dp(12), dp(14))
        val b = lin(LinearLayout.HORIZONTAL)
        b.gravity = Gravity.CENTER_VERTICAL
        b.setPadding(dp(4), dp(4), dp(4), dp(10))
        val g = Glyph(ctx, Glyph.CHEV)
        g.color = 0xFFB7BECC.toInt()
        g.rotation = 180f
        b.addView(g, lp(dp(20), dp(20)))
        b.addView(tv("More", 20f, cTx, true), lp(WC, WC).apply { leftMargin = dp(8) })
        b.setOnClickListener { showPage(PG_HOME) }
        fx(b)
        c.addView(b, lp(MC, WC))
        val k = flatCard()
        k.addView(actionRow("Stats and graph") { showPage(PG_STATS) }, lp(MC, WC).apply { topMargin = dp(2) })
        k.addView(actionRow("Credits") { showPage(PG_CREDITS) }, lp(MC, WC).apply { topMargin = dp(8) })
        c.addView(k, lp(MC, WC))
        val t = flatCard()
        t.addView(tv("Tools", 16f, cTx, true))
        for (x in tools) t.addView(actionRow(x.first, x.second), lp(MC, WC).apply { topMargin = dp(8) })
        c.addView(t, lp(MC, WC).apply { topMargin = dp(10) })
        return c
    }

    private fun searchPage(): View {
        val c = lin(LinearLayout.VERTICAL)
        c.setPadding(dp(12), dp(10), dp(12), dp(14))
        resultsBox = flatCard()
        c.addView(resultsBox, lp(MC, WC))
        return c
    }

    private fun runSearch(q: String) {
        val s = q.trim().lowercase()
        if (s.isEmpty()) {
            if (curPage == PG_SEARCH) showPage(PG_HOME)
            return
        }
        resultsBox.removeAllViews()
        var n = 0
        for (e in entries) if (e.label.lowercase().contains(s)) { e.build(resultsBox); n++ }
        for (x in tools) if (x.first.lowercase().contains(s)) {
            resultsBox.addView(actionRow(x.first, x.second), lp(MC, WC).apply { topMargin = dp(8) })
            n++
        }
        if (n == 0) resultsBox.addView(tv("Nothing found for \"" + q.trim() + "\"", 14f, cMu))
        if (curPage != PG_SEARCH) showPage(PG_SEARCH)
    }

    private fun showPage(i: Int) {
        curPage = i
        for (k in pages.indices) {
            val pg = pages[k]
            if (k == i) {
                val wasHidden = pg.visibility != View.VISIBLE
                pg.animate().cancel()
                pg.visibility = View.VISIBLE
                if (wasHidden && !firstPage) {
                    pg.alpha = 0f
                    pg.translationX = dp(22).toFloat()
                    pg.animate().alpha(1f).translationX(0f).setDuration(260).setInterpolator(DecelerateInterpolator()).start()
                } else {
                    pg.alpha = 1f
                    pg.translationX = 0f
                }
            } else {
                pg.animate().cancel()
                pg.visibility = View.GONE
                pg.alpha = 1f
                pg.translationX = 0f
            }
        }
        firstPage = false
        if (i != PG_HOME && i != PG_SEARCH && ::searchEt.isInitialized) closeKeyboard()
        refresh()
    }

    private fun smallBtn(t: String, click: () -> Unit): TextView {
        val b = tv(t, 14f, cTx, true)
        b.gravity = Gravity.CENTER
        b.setPadding(dp(16), dp(8), dp(16), dp(8))
        b.background = shape(cChip, 14)
        b.setOnClickListener { click() }
        return fx(b)
    }

    // ---------------- Auto fish page ----------------
    private fun pageMacro(): View {
        val c = card("Auto Fish", Glyph.STAR, true)
        c.gravity = Gravity.CENTER_HORIZONTAL
        play = PlayBtn(ctx)
        play.setOnClickListener { tryStart() }
        val availDp = heightPx / d - 120f
        val emblemDp = (availDp - 200f).coerceIn(56f, 96f).toInt()
        c.addView(play, lp(MC, dp(emblemDp)).apply { topMargin = dp(2) })
        tapT = tv("Tap to Start", 17f, cTx, true)
        c.addView(tapT, lp(WC, WC))
        tapS = tv("Let LuminFish do the work…", 12.5f, muted)
        tapS.gravity = Gravity.CENTER
        c.addView(tapS, lp(WC, WC))
        toggle = StartToggle(ctx)
        toggle.setOnClickListener { tryStart() }
        c.addView(toggle, lp(dp(220), dp(36)).apply { topMargin = dp(8) })
        val rowB = lin(LinearLayout.HORIZONTAL)
        rowB.gravity = Gravity.CENTER
        pauseB = smallBtn("Pause") { svc.togglePause() }
        pauseB.visibility = View.GONE
        rowB.addView(pauseB, lp(WC, WC).apply { rightMargin = dp(6) })
        c.addView(rowB, lp(WC, WC).apply { topMargin = dp(8) })

        // live "ready to start" checks. A red chip says what is stopping Start, tap it to fix it.
        checkBox = lin(LinearLayout.HORIZONTAL)
        val short = listOf("Capture", "Wireless", "Roblox")
        for (k in 0..2) {
            val t = tv(short[k], 12.5f, muted, true)
            t.gravity = Gravity.CENTER_VERTICAL
            t.setPadding(dp(10), dp(5), dp(10), dp(5))
            t.setOnClickListener {
                when (k) {
                    0 -> svc.openApp(true)
                    1 -> svc.openApp(false)
                    else -> svc.openRobloxApp()
                }
            }
            fx(t)
            checkBox.addView(t, lp(WC, WC).apply { if (k > 0) leftMargin = dp(4) })
            checkRows.add(t)
        }
        c.addView(checkBox, lp(WC, WC).apply { topMargin = dp(8) })
        c.addView(statsBar(), lp(MC, dp(52)).apply { topMargin = dp(12) })
        return c
    }

    // Both the emblem, the toggle and the header button come here.
    private fun tryStart() {
        val running = svc.isRunning()
        val why = if (running) null else svc.startProblem()
        if (why == null) toggle.optimistic()
        svc.toggle()
        if (why != null) blocked(why)
        ui.postDelayed({ refresh() }, 160)
    }

    // Start was refused: shake, say why, jump to the app when capture or Wireless debugging is missing.
    private fun blocked(why: String) {
        shake(headBtn)
        shake(play)
        shake(toggle)
        tapS.text = why
        tapS.setTextColor(Pal.WARN)
        tapS.alpha = 1f
        noticeUntil = SystemClock.uptimeMillis() + 5000L
        checkBox.scaleX = 1.06f
        checkBox.scaleY = 1.06f
        checkBox.animate().scaleX(1f).scaleY(1f).setDuration(360).setInterpolator(OvershootInterpolator(3f)).start()
        if (!Cap.active) { svc.closePanel(); svc.openApp(true) }
        else if (!Adb.isUp()) { svc.closePanel(); svc.openApp(false) }
    }

    private fun pageStats(): View {
        val c = card("Stats", Glyph.BARS)
        statsText = tv("", 12.5f, cTx)
        statsText.typeface = Typeface.MONOSPACE
        c.addView(statsText, lp(MC, WC).apply { topMargin = dp(6) })
        c.addView(tv("Catches per minute, last 20 minutes", 12f, muted), lp(MC, WC).apply { topMargin = dp(10) })
        spark = Spark(ctx)
        c.addView(spark, lp(MC, dp(64)).apply { topMargin = dp(5) })
        return c
    }

    // a small button that steps through a list of values and saves the choice
    private fun cycle(key: String, opts: IntArray, fmt: (Int) -> String): TextView {
        val t = tv(fmt(Cfg.get(ctx, key)), 13f, cTx)
        t.gravity = Gravity.CENTER
        t.background = shape(cChip, 12)
        t.setPadding(dp(6), dp(4), dp(6), dp(4))
        t.setOnClickListener {
            val cur = Cfg.get(ctx, key)
            var nxt = opts[0]
            for (k in opts.indices) if (opts[k] == cur && k + 1 < opts.size) nxt = opts[k + 1]
            Cfg.put(ctx, key, nxt)
            t.text = fmt(nxt)
            refresh()
        }
        fx(t)
        return t
    }

    private fun actionRow(label: String, click: () -> Unit): View {
        val r = lin(LinearLayout.HORIZONTAL)
        r.gravity = Gravity.CENTER_VERTICAL
        r.background = shape(cChip, 14)
        r.setPadding(dp(14), dp(12), dp(12), dp(12))
        r.addView(tv(label, 14f), lp(0, WC, 1f))
        val g = Glyph(ctx, Glyph.CHEV)
        g.color = cMu
        r.addView(g, lp(dp(18), dp(18)))
        r.setOnClickListener { click() }
        return fx(r)
    }

    private fun pageCredits(): View {
        val c = card("Credits", Glyph.BOOK)
        val top = lin(LinearLayout.HORIZONTAL)
        top.gravity = Gravity.CENTER_VERTICAL
        // creator's Roblox avatar, loaded from the internet (shows the logo while offline)
        val av = ImageView(ctx)
        av.scaleType = ImageView.ScaleType.CENTER_CROP
        av.background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(0xFF050818.toInt()); setStroke(dp(2), Pal.GLOW) }
        av.clipToOutline = true
        av.outlineProvider = ViewOutlineProvider.BACKGROUND
        val cached = Online.cached(ctx)
        if (cached != null) av.setImageBitmap(cached) else av.setImageResource(R.drawable.brry_icon)
        top.addView(av, lp(dp(50), dp(50)))
        ObjectAnimator.ofFloat(av, "scaleX", 1f, 1.06f).apply { duration = 1400; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start() }
        ObjectAnimator.ofFloat(av, "scaleY", 1f, 1.06f).apply { duration = 1400; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start() }
        Online.refresh(ctx) { bmp -> if (bmp != null) ui.post { av.setImageBitmap(bmp) } }
        val who = lin(LinearLayout.VERTICAL)
        who.addView(tv("LuminFish", 15f, cTx, true))
        who.addView(tv("Made for Sol’s RNG.", 12.5f, muted))
        top.addView(who, lp(WC, WC).apply { leftMargin = dp(10) })
        c.addView(top, lp(MC, WC).apply { topMargin = dp(8) })
        c.addView(tv("Not affiliated with Roblox. Macros can break game rules and get accounts banned.", 12.5f, muted), lp(MC, WC).apply { topMargin = dp(8) })
        val follow = tv("Follow: chromeplated12301 for more update", 14f, Pal.GLOW, true)
        follow.paintFlags = follow.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        follow.setPadding(0, dp(8), 0, dp(8))
        follow.setOnClickListener {
            svc.openUrl("https://www.roblox.com/share?code=9c18d3e4c933e640bdb855d8c451bef2&type=Profile&source=ProfileShare&stamp=1794479961423")
        }
        fx(follow)
        c.addView(follow, lp(WC, WC).apply { topMargin = dp(8) })
        return c
    }

    private fun row(c: LinearLayout, label: String, right: View, rightW: Int = 48) {
        val r = lin(LinearLayout.HORIZONTAL)
        r.gravity = Gravity.CENTER_VERTICAL
        r.addView(tv(label, 14.5f), lp(0, WC, 1f).apply { rightMargin = dp(6) })
        r.addView(right, lp(dp(rightW), dp(28)))
        c.addView(r, lp(MC, WC).apply { topMargin = dp(10) })
    }

    private fun tog(key: String) = Tog(ctx, Cfg.get(ctx, key) == 1) { Cfg.put(ctx, key, if (it) 1 else 0); refresh() }

    private fun seg(kind: Int, label: String, value: TextView): View {
        val s = lin(LinearLayout.HORIZONTAL)
        s.gravity = Gravity.CENTER_VERTICAL
        val g = Glyph(ctx, kind)
        g.color = Pal.GLOW
        s.addView(g, lp(dp(18), dp(18)))
        val t = lin(LinearLayout.VERTICAL)
        t.addView(tv(label, 10.5f, muted))
        t.addView(value)
        s.addView(t, lp(WC, WC).apply { leftMargin = dp(7) })
        return s
    }

    private fun statsBar(): View {
        val bar = lin(LinearLayout.HORIZONTAL)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.background = shape(cChip, 14)
        bar.setPadding(dp(12), dp(4), dp(10), dp(4))
        vCatch = tv("0", 15f, cTx, true)
        vTime = tv("00:00:00", 15f, cTx, true)
        vState = tv("Idle", 13f, cTx, true)
        vState.maxLines = 1
        bar.addView(seg(Glyph.BARS, "Catches", vCatch), lp(0, WC, 1f))
        bar.addView(seg(Glyph.CLOCK, "Runtime", vTime), lp(0, WC, 1f))
        bar.addView(seg(Glyph.STAR, "Status", vState), lp(0, WC, 1f))
        return bar
    }

    private var heatAt = 0L

    private fun refresh() {
        val running = svc.isRunning()
        val paused = svc.isPaused()
        val sec = if (Dbg.startMs > 0 && running) (SystemClock.uptimeMillis() - Dbg.startMs) / 1000 else 0L
        val timeS = String.format("%d:%02d", sec / 60, sec % 60)
        // header: title, status line and the Start / Stop square
        val problem = if (running) null else svc.startProblem()
        val title = if (paused) "Paused" else if (running) Dbg.state else if (problem == null) "Ready to start" else "Not ready"
        bump(pill, title)
        pill.setTextColor(if (!running && problem != null) Pal.WARN else cTx)
        val subT = if (running) "Caught ${Dbg.catches} · $timeS" else if (problem == null) "Auto fish · Wireless debugging on" else problem
        if (titleSub.text.toString() != subT) titleSub.text = subT
        headIcon.setImageResource(if (running) R.drawable.ic_stop else R.drawable.ic_play)
        headBtn.background = shape(if (running) 0xFFE5484D.toInt() else cBlue, 18)
        // Auto fish page
        val tt = if (running) "Tap to Stop" else "Tap to Start"
        if (tapT.text.toString() != tt) {
            tapT.text = tt
            tapT.translationY = dp(10).toFloat()
            tapT.animate().translationY(0f).setDuration(260).setInterpolator(OvershootInterpolator(2f)).start()
        }
        if (SystemClock.uptimeMillis() >= noticeUntil) {
            if (noticeUntil != 0L) {
                noticeUntil = 0L
                tapS.setTextColor(muted)
            }
            val ts = if (running) Dbg.state else "Let LuminFish do the work…"
            if (tapS.text.toString() != ts) {
                tapS.text = ts
                tapS.alpha = 0f
                tapS.animate().alpha(1f).setDuration(220).start()
            }
        }
        play.paused = paused
        play.mode = if (running) 1 else 0
        play.invalidate()
        toggle.on = running
        if (running) {
            if (checkBox.visibility != View.GONE) checkBox.visibility = View.GONE
        } else {
            if (checkBox.visibility != View.VISIBLE) checkBox.visibility = View.VISIBLE
            val items = svc.checklist()
            for (k in items.indices) {
                if (k >= checkRows.size) break
                val ok = items[k].second
                val t = checkRows[k]
                val neutral = items[k].first.startsWith("~")
                val c2 = if (neutral) Pal.WARN else if (ok) Pal.OK else Pal.BAD
                fadeColor(t, c2)
                val st = if (neutral) 0 else if (ok) 1 else 2
                if (checkState[k] != st) {
                    checkState[k] = st
                    t.background = shape(alphaOf(c2, 0x22), 10, alphaOf(c2, 0x77))
                    val res = if (neutral) R.drawable.ic_dot else if (ok) R.drawable.ic_check else R.drawable.ic_cancel
                    val dr = ctx.getDrawable(res)?.mutate()
                    if (dr != null) {
                        dr.setTint(c2)
                        dr.setBounds(0, 0, dp(14), dp(14))
                        t.setCompoundDrawablesRelative(dr, null, null, null)
                        t.compoundDrawablePadding = dp(5)
                    }
                }
            }
        }
        pauseB.visibility = if (running) View.VISIBLE else View.GONE
        pauseB.text = if (paused) "Resume" else "Pause"
        if (!running && hint == null) {
            hint = ObjectAnimator.ofFloat(tapT, "alpha", 1f, 0.5f).apply {
                duration = 900
                repeatCount = ObjectAnimator.INFINITE
                repeatMode = ObjectAnimator.REVERSE
                start()
            }
        } else if (running && hint != null) {
            hint?.cancel()
            hint = null
            tapT.alpha = 1f
        }
        bump(vCatch, Dbg.catches.toString())
        vTime.text = String.format("%02d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60)
        bump(vState, if (running) Dbg.state else "Idle")
        if (curPage == PG_STATS) {
            spark.set(Dbg.perMinute(20))
            val live = svc.activeSeconds()
            statsText.text = Stats.session(live) + "\n\n" + Stats.allTime(ctx, live) + "\n\nTECHNICAL\nIn zone   ${Dbg.inZone}%\nChecks/s  ${Dbg.fps}\nLatency   ${Dbg.latency} ms\nCapture   ${if (Cap.active) "live screen, ${Dbg.capFps} fps" else "OFF"}\nScan      ${Dbg.scanInfo}\nTapping   ${Dbg.tapInfo}\nBiome     ${Dbg.biome.ifEmpty { "-" }}\nDetect    ${Dbg.detector}\nTaps      ${Dbg.tapOk} ok, ${Dbg.tapCancel} cancelled\nAI aim    ${Dbg.aiBias}"
        }
        // home page
        val prec = Cfg.get(ctx, "tapprec")
        precV.text = if (prec == 0) "Normal" else if (prec == 1) "High" else "Max"
        val link = Cfg.gets(ctx, "pslink").trim()
        srvV.text = if (link.isNotEmpty() && Cfg.get(ctx, "autojoin") == 1) "Private" else "Public"
        tileFishSub.text = if (running) Dbg.state else "Auto fish"
        tileWifiSub.text = if (Adb.isUp()) "Connected" else "Not connected"
        tileWifiSub.setTextColor(if (Adb.isUp()) Pal.OK else cMu)
        val every = Cfg.get(ctx, "every")
        listSubs[0].text = if (Cfg.get(ctx, "sell") == 1) "Every $every catches" else "Off"
        listSubs[1].text = "Precision " + precV.text.toString() + " · " + Cfg.get(ctx, "tapms") + " ms delay"
        val w = ArrayList<String>()
        if (Cfg.get(ctx, "bio") == 1) w.add("biome")
        if (Cfg.get(ctx, "watch") == 1) w.add("words")
        if (Cfg.get(ctx, "rejoin") == 1) w.add("rejoin")
        listSubs[2].text = if (w.isEmpty()) "Off" else w.joinToString(", ")
        listSubs[3].text = "AI, timing, display and capture"
        listSubs[4].text = "Tools, stats and credits"
        if (curPage == PG_HOME) {
            val now = SystemClock.uptimeMillis()
            if (now - heatAt > 4000L) {
                heatAt = now
                try {
                    val bi = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                    val tc = (bi?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
                    heatV.text = if (tc <= 0.0) "--" else String.format("%.1f°C", tc)
                    heatV.setTextColor(if (tc < 38.0) Pal.OK else if (tc < 42.0) Pal.WARN else Pal.BAD)
                } catch (e: Exception) { }
            }
        }
        for (t in capVals) t.text = if (Cap.active) "On, close" else "Off, tap"
        for (t in tapVals) t.text = "${Cfg.get(ctx, "tapms")} ms"
    }
}
