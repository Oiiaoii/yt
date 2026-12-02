package com.solmacro

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.animation.OvershootInterpolator
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewOutlineProvider
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

private const val FILL = ViewGroup.LayoutParams.MATCH_PARENT
private const val HUG = ViewGroup.LayoutParams.WRAP_CONTENT

class MainActivity : Activity() {
    private val cBg = 0xFF080B11.toInt()
    private val cCard = 0xFF111722.toInt()
    private val cBd = 0xFF1E2633.toInt()
    private val cTx = 0xFFF2F5FA.toInt()
    private val cMut = 0xFF98A2B3.toInt()
    private val cAcc = 0xFF0A63FF.toInt()
    private val cGlow = 0xFF5CA3FF.toInt()
    private val cOk = 0xFF2ED47A.toInt()
    private val cBad = 0xFFFF5C5C.toInt()
    private val cWarn = 0xFFFFB02E.toInt()
    private val cTile = 0xFF171E2A.toInt()
    private val cSec = 0xFF1A2230.toInt()
    private val cLine = 0xFF252E3D.toInt()

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var pill: TextView
    private lateinit var pillBox: LinearLayout
    private lateinit var pillDot: ImageView
    private lateinit var svcBtn: View
    private lateinit var stateTv: TextView
    private lateinit var tCatch: TextView
    private lateinit var tFail: TextView
    private lateinit var tSell: TextView
    private lateinit var tRun: TextView
    private lateinit var kCap: TextView
    private lateinit var kTaps: TextView
    private lateinit var kChecks: TextView
    private lateinit var kLat: TextView
    private lateinit var kBite: TextView
    private lateinit var kAim: TextView
    private lateinit var statsTv: TextView
    private lateinit var posStatus: TextView
    private val posVals = HashMap<String, TextView>()
    private lateinit var logo: ImageView
    private lateinit var prevIcon: ImageView
    private var cardN = 0
    private var autoReturn = false
    private var logoAnim: ObjectAnimator? = null
    private lateinit var logTv: TextView
    private lateinit var accountChip: ImageView

    // v2.3 account: picture + name from the sign-in, tap for sign out
    private fun refreshChip() {
        val f = Auth.avatarFile(this)
        val bmp = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        accountChip.setImageBitmap(bmp ?: Auth.initialBitmap(this, dp(72)))
    }

    // animated account sheet: picture, name, provider, and the actions (Blacklist is shown to the owner only)
    private fun showAccount() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setDimAmount(0.6f)
        val owner = Blacklist.owner(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF131E4A.toInt(), 0xFF080D24.toInt())).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(if (owner) 2 else 1), if (owner) 0xFFFFC857.toInt() else 0xFF2A3A82.toInt()) }
            setPadding(dp(22), dp(22), dp(22), dp(14))
        }
        val av = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF000000.toInt()); setStroke(dp(2), if (owner) 0xFFFFC857.toInt() else 0xFF2A3A82.toInt()) }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            val f = Auth.avatarFile(this@MainActivity)
            setImageBitmap((if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null) ?: Auth.initialBitmap(this@MainActivity, dp(120)))
        }
        card.addView(av, LinearLayout.LayoutParams(dp(72), dp(72)))
        fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
            text = t; setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); setTextColor(color); gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
        val nm = label(Auth.name(this).ifEmpty { "Account" }, 18f, 0xFFE6ECFF.toInt(), true)
        card.addView(nm, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        card.addView(label("Signed in as @" + Cfg.gets(this, "auth_id"), 12.5f, 0xFF8E9BD0.toInt()))
        val rows = ArrayList<View>()
        fun action(t: String, color: Int, fill: Int, onClick: () -> Unit) {
            val v = label(t, 15f, color, true).apply {
                background = GradientDrawable().apply { setColor(fill); cornerRadius = dp(13).toFloat() }
                setPadding(0, dp(13), 0, dp(13)); isClickable = true
                setOnClickListener { dlg.dismiss(); onClick() }
                setOnTouchListener { x, e ->
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start()
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(OvershootInterpolator(3f)).start()
                    }
                    false
                }
            }
            card.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            rows.add(v)
        }
        if (owner) {
            val badge = label("OWNER", 10.5f, 0xFF2A1B00.toInt(), true).apply {
                background = GradientDrawable().apply { setColor(0xFFFFC857.toInt()); cornerRadius = dp(20).toFloat() }
                setPadding(dp(12), dp(4), dp(12), dp(4))
            }
            card.addView(badge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            action("Blacklist", 0xFF2A1B00.toInt(), 0xFFFFC857.toInt()) { startActivity(Intent(this, BlacklistActivity::class.java)); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out) }
        }
        action("Sign out", Color.WHITE, 0xFF2A3A82.toInt()) {
            Auth.signOut(this)
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
        action("Remove account from this phone", 0xFFFF8A96.toInt(), 0xFF2A1018.toInt()) {
            Auth.current(this)?.let { Auth.removeAccount(this, it) }
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
        action("Close", 0xFF8E9BD0.toInt(), 0x00000000) {}
        dlg.setContentView(card, ViewGroup.LayoutParams((resources.displayMetrics.widthPixels * 0.84f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT))
        dlg.show()
        Fx.pop(card, 0, 0.8f, 380)
        Fx.pop(av, 120, 0.4f, 460)
        Fx.rise(nm, 180, 10, 300)
        for ((i, r) in rows.withIndex()) Fx.rise(r, 220L + 60L * i, 12, 300)
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 250)
        }
    }

    // The text never grows with the phone's font size setting, so nothing gets cranked or cut off.
    override fun attachBaseContext(base: Context) {
        val cfg = android.content.res.Configuration(base.resources.configuration)
        if (cfg.fontScale > 1.0f) cfg.fontScale = 1.0f
        super.attachBaseContext(base.createConfigurationContext(cfg))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    // v2.4 design: gradient fill with an optional thin border (colours as 0xAARRGGBB ints)
    private fun grad(c1: Int, c2: Int, r: Int, stroke: Int = 0, o: GradientDrawable.Orientation = GradientDrawable.Orientation.TL_BR) =
        GradientDrawable(o, intArrayOf(c1, c2)).apply {
            cornerRadius = dp(r).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    // soft tinted background for an icon chip: the tint colour at about 20% opacity
    private fun chipBg(tint: Int, r: Int) = GradientDrawable().apply {
        setColor((tint and 0x00FFFFFF) or 0x33000000)
        cornerRadius = dp(r).toFloat()
        setStroke(dp(1), (tint and 0x00FFFFFF) or 0x55000000)
    }

    // the page background: deep blue glow at the top fading to the app black
    private fun pageBg() = GradientDrawable().apply { setColor(cBg) }

    private fun tv(t: String, size: Float, color: Int = cTx, bold: Boolean = false) = TextView(this).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, size)
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(0f, 1.12f)
    }

    private fun ic(res: Int, sizeDp: Int, tint: Int = cTx) = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(tint)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    private fun TextView.setIfChanged(s: String) {
        if (text.toString() != s) text = s
    }

    private fun add(p: LinearLayout, v: View, top: Int = 8) {
        p.addView(v, LinearLayout.LayoutParams(FILL, HUG).apply { topMargin = dp(top) })
    }

    private fun card(title: String?, icon: Int = 0): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(cCard, 22)
            setPadding(dp(20), dp(18), dp(20), dp(20))
        }
        add(root, c, 12)
        cardN++
        if (title != null) {
            val h = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            if (icon != 0) {
                val chip = FrameLayout(this).apply { background = chipBg(cGlow, 11) }
                chip.addView(ic(icon, 18, cGlow), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
                h.addView(chip, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(10) })
            }
            h.addView(tv(title, 18f, cTx, true), LinearLayout.LayoutParams(0, HUG, 1f))
            c.addView(h, LinearLayout.LayoutParams(FILL, HUG))
        }
        return c
    }

    // a real button: icon + text, never cut off, 48dp tall at least
    private fun btn(t: String, color: Int, icon: Int = 0, onClick: () -> Unit): LinearLayout {
        val bg = if (color == cBd) cSec else color
        val fg = if (color == cOk) 0xFF06251C.toInt() else cTx
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = dp(54)
            background = when (color) {
                cBd -> shape(cSec, 18)
                cAcc, cGlow -> shape(cAcc, 18)
                cOk -> shape(cOk, 18)
                cBad -> shape(0xFFE5484D.toInt(), 18)
                else -> shape(bg, 18, 0)
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
        }
        if (icon != 0) b.addView(ic(icon, 18, fg), LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
        val label = tv(t, 15f, fg, true).apply { gravity = Gravity.CENTER; maxLines = 2 }
        b.addView(label, LinearLayout.LayoutParams(HUG, HUG))
        b.tag = label
        b.setOnClickListener { onClick() }
        press(b)
        return b
    }

    private fun row(p: LinearLayout, vararg b: View) {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((i, x) in b.withIndex()) {
            r.addView(x, LinearLayout.LayoutParams(0, FILL, 1f).apply { if (i > 0) leftMargin = dp(8) })
        }
        add(p, r, 12)
    }

    private fun styleEdit(e: EditText) {
        e.setTextColor(cTx)
        e.setHintTextColor(0xFF5C6678.toInt())
        e.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f)
        val sl = StateListDrawable()
        sl.addState(intArrayOf(android.R.attr.state_focused), shape(cBg, 14, cAcc))
        sl.addState(intArrayOf(), shape(cBg, 14, cLine))
        e.background = sl
        e.setPadding(dp(14), dp(11), dp(14), dp(11))
    }

    private fun field(p: LinearLayout, label: String, key: String) {
        add(p, tv(label, 12f, cMut), 12)
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Cfg.get(this@MainActivity, key).toString())
            setSelectAllOnFocus(true)
            styleEdit(this)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    Cfg.put(this@MainActivity, key, s.toString().toIntOrNull() ?: 0)
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        add(p, e, 4)
    }

    // one small tile: icon, label, big number
    private fun tile(p: LinearLayout, icon: Int, tint: Int, label: String, first: Boolean): TextView {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(cTile, 16)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val chipT = FrameLayout(this).apply { background = chipBg(tint, 12) }
        chipT.addView(ic(icon, 20, tint), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        t.addView(chipT, LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(10) })
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(label, 11f, cMut))
        val v = tv("0", 20f, cTx, true)
        col.addView(v)
        t.addView(col, LinearLayout.LayoutParams(0, HUG, 1f))
        p.addView(t, LinearLayout.LayoutParams(0, HUG, 1f).apply { if (!first) leftMargin = dp(8) })
        return v
    }

    // small label over value, two per line
    private fun kv(p: LinearLayout, label: String, first: Boolean): TextView {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(label, 11f, cMut))
        val v = tv("-", 13f, cTx, true)
        col.addView(v)
        p.addView(col, LinearLayout.LayoutParams(0, HUG, 1f).apply { if (!first) leftMargin = dp(8) })
        return v
    }

    private fun hrow(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun step(p: LinearLayout, n: Int, text: String) {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val badge = tv(n.toString(), 12f, 0xFF0A0A0C.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(cAcc) }
        }
        r.addView(badge, LinearLayout.LayoutParams(dp(22), dp(22)).apply { topMargin = dp(1); rightMargin = dp(10) })
        r.addView(tv(text, 13f, cMut), LinearLayout.LayoutParams(0, HUG, 1f))
        add(p, r, 10)
    }

    private fun bump(t: TextView, text: String) {
        if (t.text.toString() == text) return
        t.text = text
        t.scaleX = 1.12f
        t.scaleY = 1.12f
        t.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(2f)).start()
    }

    // text fields that edit the same saved value (webhook links, private server link) stay in step with each other,
    // and a small line under the field says whether the text looks right
    private val linked = HashMap<String, MutableList<EditText>>()

    private fun webhookCheck(s: String): String {
        val parts = s.split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        val bad = parts.count { !Hook.looksValid(it) }
        return if (bad == 0) "OK: " + parts.size + " webhook link" + (if (parts.size > 1) "s" else "") + " saved"
        else "$bad link(s) do not look like a Discord webhook (https://discord.com/api/webhooks/ID/TOKEN)"
    }

    private fun serverLinkCheck(s: String): String {
        if (s.isEmpty()) return ""
        return if (s.startsWith("https://www.roblox.com/") || s.startsWith("https://roblox.com/") || s.startsWith("https://ro.blox.com/"))
            "OK: link saved"
        else "This does not look like a Roblox private server link (it starts with https://www.roblox.com/)"
    }

    private fun linkField(p: LinearLayout, label: String, key: String, hintText: String, multi: Boolean, check: (String) -> String) {
        add(p, tv(label, 12f, cMut), 12)
        val status = tv("", 11f, cMut)
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or (if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
            setText(Cfg.gets(this@MainActivity, key))
            hint = hintText
            styleEdit(this)
        }
        val list = linked.getOrPut(key) { ArrayList() }
        list.add(e)
        fun refresh(t: String) {
            val m = check(t)
            status.text = m
            status.setTextColor(if (m.startsWith("OK")) cOk else if (m.isEmpty()) cMut else cBad)
        }
        refresh(e.text.toString().trim())
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val t = s.toString().trim()
                Cfg.puts(this@MainActivity, key, t)
                refresh(t)
                for (o in list) if (o !== e && o.text.toString().trim() != t) o.setText(t)
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        // when you leave the webhook field, look up its channel now so the first biome alert is not delayed
        e.setOnFocusChangeListener { _, has -> if (!has && key == "webhook") Hook.prefetch(this@MainActivity) }
        add(p, e, 4)
        add(p, status, 2)
    }

    private fun textField(p: LinearLayout, label: String, key: String, hintText: String = "") {
        add(p, tv(label, 12f, cMut), 12)
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setText(Cfg.gets(this@MainActivity, key))
            hint = hintText
            styleEdit(this)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { Cfg.puts(this@MainActivity, key, s.toString().trim()) }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        add(p, e, 4)
    }

    private fun sw(p: LinearLayout, label: String, key: String) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(46)
            background = shape(cTile, 14)
            setPadding(dp(14), 0, dp(8), 0)
        }
        val s = Switch(this).apply {
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(0xFFFFFFFF.toInt(), 0xFF8793A8.toInt()))
            trackTintList = ColorStateList(states, intArrayOf(cAcc, 0xFF263042.toInt()))
            isChecked = Cfg.get(this@MainActivity, key) == 1
            setOnCheckedChangeListener { _, on -> Cfg.put(this@MainActivity, key, if (on) 1 else 0) }
        }
        r.addView(tv(label, 14f, cTx), LinearLayout.LayoutParams(0, HUG, 1f).apply { rightMargin = dp(12) })
        r.addView(s, LinearLayout.LayoutParams(HUG, HUG))
        r.setOnClickListener { s.toggle() }
        add(p, r, 6)
    }

    private fun roundIcon(sizeDp: Int): ImageView = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = GradientDrawable().apply { setShape(GradientDrawable.OVAL); setColor(0xFF000000.toInt()) }
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { topMargin = dp(10) }
    }

    private fun applyIcon(v: ImageView) {
        val f = File(filesDir, "float_icon.png")
        if (Cfg.get(this, "icon_custom") == 1 && f.exists()) {
            val b = BitmapFactory.decodeFile(f.absolutePath)
            if (b != null) { v.setImageBitmap(b); return }
        }
        v.setImageResource(R.drawable.brry_icon)
    }

    private fun pickIcon() {
        val i = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(i, 101)
    }

    private fun resetIcon() {
        Cfg.put(this, "icon_custom", 0)
        applyIcon(prevIcon)
        applyIcon(logo)
        MacroService.inst?.refreshIcon()
    }

    private fun saveIcon(uri: android.net.Uri) {
        try {
            val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opt) }
            val o2 = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(opt.outWidth, opt.outHeight) / 1024) }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
                ?: throw Exception("no image")
            val side = minOf(bmp.width, bmp.height)
            val sq = android.graphics.Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val out = android.graphics.Bitmap.createScaledBitmap(sq, 192, 192, true)
            FileOutputStream(File(filesDir, "float_icon.png")).use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            Cfg.put(this, "icon_custom", 1)
            applyIcon(prevIcon)
            applyIcon(logo)
            MacroService.inst?.refreshIcon()
            Toast.makeText(this, "Icon updated", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not use that image", Toast.LENGTH_SHORT).show()
        }
    }

    private lateinit var bgPrev: ImageView

    private fun showBgPreview() {
        val d = PanelBg.load(this, 800)
        if (d != null) bgPrev.setImageDrawable(d) else bgPrev.setImageDrawable(null)
    }

    private fun pickBg() {
        val i = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(i, 102)
    }

    // a button that steps through a list of values and saves the choice
    private fun cycleBtn(p: LinearLayout, key: String, opts: IntArray, fmt: (Int) -> String) {
        val b = btn(fmt(Cfg.get(this, key)), cBd, R.drawable.ic_repeat) {}
        b.setOnClickListener {
            val cur = Cfg.get(this, key)
            var nxt = opts[0]
            for (k in opts.indices) if (opts[k] == cur && k + 1 < opts.size) nxt = opts[k + 1]
            Cfg.put(this, key, nxt)
            (b.tag as TextView).text = fmt(nxt)
        }
        add(p, b, 8)
    }

    private fun script(p: LinearLayout, label: String, key: String) {
        add(p, tv(label, 12f, cMut), 12)
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP
            typeface = Typeface.MONOSPACE
            setText(Cfg.gets(this@MainActivity, key))
            styleEdit(this)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { Cfg.puts(this@MainActivity, key, s.toString()) }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        add(p, e, 4)
    }

    private fun requestCapture() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), 100)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 101 && res == RESULT_OK && data?.data != null) saveIcon(data.data!!)
        if (req == 102 && res == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            Toast.makeText(this, "Loading background…", Toast.LENGTH_SHORT).show()
            Thread {
                val ok = PanelBg.save(this, uri)
                runOnUiThread {
                    Toast.makeText(this, if (ok) "Panel background set" else "Could not use that file", Toast.LENGTH_SHORT).show()
                    showBgPreview()
                }
            }.start()
        }
        if (req == 100) {
            if (res == RESULT_OK && data != null) {
                val i = Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", data)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                Toast.makeText(this, "Screen capture starting", Toast.LENGTH_SHORT).show()
                if (autoReturn) {
                    autoReturn = false
                    // go back to Roblox so you can press Start right away
                    handler.postDelayed({
                        val i2 = packageManager.getLaunchIntentForPackage(Cfg.ROBLOX)
                        if (i2 != null) startActivity(i2)
                    }, 900L)
                }
            } else {
                autoReturn = false
                Toast.makeText(this, "Permission not given", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun preset(cast: Int, wait: Int, taps: Int, gap: Int) {
        Cfg.put(this, "cast", cast); Cfg.put(this, "wait", wait); Cfg.put(this, "taps", taps); Cfg.put(this, "gap", gap)
        recreate()
    }

    // ---------- sections and bottom bar ----------
    private val secNames = listOf("Control", "Fishing", "Detection", "Scripts", "Watchers", "Discord", "Server", "Look", "Log", "PC mode")
    private val secIcons = listOf(R.drawable.ic_home, R.drawable.ic_fish, R.drawable.ic_robot, R.drawable.ic_compass,
        R.drawable.ic_eye, R.drawable.ic_chat, R.drawable.ic_link, R.drawable.ic_palette, R.drawable.ic_log, R.drawable.ic_phone)
    private val pages = ArrayList<LinearLayout>()
    private val scrolls = ArrayList<ScrollView>()
    private var curSec = -1
    private lateinit var secTv: TextView
    private lateinit var monTv: TextView
    private lateinit var meter: View

    // bottom bar: four pages and a More sheet that holds the rest
    private class TabDef(val sec: Int, val label: String, val icon: Int, val more: Boolean)
    private class TabUi(val def: TabDef, val bg: GradientDrawable, val icon: ImageView, val label: TextView) {
        var on = false
        var tint = 0
    }
    private val tabDefs = listOf(
        TabDef(0, "Control", R.drawable.ic_play, false), TabDef(1, "Fishing", R.drawable.ic_fish, false),
        TabDef(2, "Detect", R.drawable.ic_robot, false), TabDef(9, "PC mode", R.drawable.ic_phone, false),
        TabDef(-1, "More", R.drawable.ic_menu, true))
    private val moreSecs = intArrayOf(3, 4, 5, 6, 7, 8)
    private val tabs = ArrayList<TabUi>()

    // Control page: ready checklist, server card, heat
    private class CheckRow(val dot: FrameLayout, val bg: GradientDrawable, val icon: ImageView, val sub: TextView) {
        var ok: Boolean? = null
    }
    private val checkRows = ArrayList<CheckRow>()
    private lateinit var readyTv: TextView
    private lateinit var heatTv: TextView
    private lateinit var heatChip: TextView
    private lateinit var startBtn: LinearLayout
    private lateinit var joinBtn: LinearLayout
    private lateinit var capBtn: LinearLayout
    private lateinit var srvTv: TextView
    private lateinit var srvSub: TextView
    private lateinit var adbTv: TextView
    private lateinit var codeEt: EditText
    private var startRunning: Boolean? = null
    private var capShown: Boolean? = null

    private lateinit var bioTv: TextView

    // one tappable chip per biome: off -> message -> message and ping
    private fun biomeChips(p: LinearLayout) {
        var rowL: LinearLayout? = null
        for ((i, b) in Biome.all.withIndex()) {
            if (i % 2 == 0) {
                rowL = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                add(p, rowL, 6)
            }
            val chip = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f)
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
            }
            fun paint() {
                val md = Biome.mode(this, b.key)
                chip.text = Biome.nice(b) + "\n" + (if (md == 0) "off" else if (md == 1) "message" else "message + ping")
                if (md == 0) { chip.background = shape(cBg, 12, cBd); chip.setTextColor(cMut) }
                else if (md == 1) { chip.background = shape(cBg, 12, cGlow); chip.setTextColor(cTx) }
                else { chip.background = shape(cAcc, 12); chip.setTextColor(0xFF0A1030.toInt()) }
            }
            paint()
            chip.setOnClickListener {
                Biome.setMode(this, b.key, (Biome.mode(this, b.key) + 1) % 3)
                paint()
            }
            press(chip)
            rowL!!.addView(chip, LinearLayout.LayoutParams(0, HUG, 1f).apply { rightMargin = dp(6) })
        }
    }

    private fun useSection(i: Int) { root = pages[i] }

    private fun press(v: View) {
        v.setOnTouchListener { x, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(3f)).start()
            }
            false
        }
    }

    // Page title on top (big, like "Control"), the pages in the middle, the bottom bar under them.
    private fun buildShell(): View {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = pageBg() }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(16), dp(6))
        }
        logo = roundIcon(34)
        logo.layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        applyIcon(logo)
        head.addView(logo, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(12) })
        secTv = tv("", 30f, cTx, true)
        head.addView(secTv, LinearLayout.LayoutParams(0, HUG, 1f))
        readyTv = tv("", 15f, cMut)
        head.addView(readyTv, LinearLayout.LayoutParams(HUG, HUG).apply { rightMargin = dp(12) })
        accountChip = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF000000.toInt()); setStroke(dp(1), cLine) }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            setOnClickListener { showAccount() }
        }
        refreshChip()
        if (Blacklist.owner(this)) accountChip.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF000000.toInt()); setStroke(dp(2), 0xFFFFC857.toInt()) }
        Fx.pop(accountChip, 350)
        head.addView(accountChip, LinearLayout.LayoutParams(dp(36), dp(36)))
        outer.addView(head, LinearLayout.LayoutParams(FILL, HUG))

        val content = FrameLayout(this)
        for (i in secNames.indices) {
            val page = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(28))
            }
            val sv = ScrollView(this).apply { visibility = View.GONE; isVerticalScrollBarEnabled = false; addView(page) }
            pages.add(page)
            scrolls.add(sv)
            content.addView(sv, FrameLayout.LayoutParams(FILL, FILL))
        }
        outer.addView(content, LinearLayout.LayoutParams(FILL, 0, 1f))
        outer.addView(buildNav(), LinearLayout.LayoutParams(FILL, HUG))
        return outer
    }

    private fun buildNav(): View {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        wrap.addView(View(this).apply { setBackgroundColor(cLine) }, LinearLayout.LayoutParams(FILL, dp(1)))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(10))
        }
        for (d in tabDefs) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
            }
            val pill = FrameLayout(this)
            val bg = GradientDrawable().apply { setColor(0x001A2333); cornerRadius = dp(18).toFloat() }
            pill.background = bg
            val icon = ic(d.icon, 24, cMut)
            pill.addView(icon, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            box.addView(pill, LinearLayout.LayoutParams(dp(66), dp(36)))
            val lab = tv(d.label, 12.5f, cMut)
            box.addView(lab, LinearLayout.LayoutParams(HUG, HUG).apply { topMargin = dp(4) })
            box.setOnClickListener { if (d.more) openMore() else showSection(d.sec) }
            press(box)
            bar.addView(box, LinearLayout.LayoutParams(0, HUG, 1f))
            tabs.add(TabUi(d, bg, icon, lab).also { it.tint = cMut })
        }
        wrap.addView(bar, LinearLayout.LayoutParams(FILL, HUG))
        return wrap
    }

    // the selected tab gets a dark pill, a blue icon that pops, and a white bold label
    private fun updateNav(sec: Int) {
        for (t in tabs) {
            val on = if (t.def.more) moreSecs.contains(sec) else t.def.sec == sec
            if (t.on == on) continue
            t.on = on
            ValueAnimator.ofArgb(if (on) 0x001A2333 else 0xFF1A2333.toInt(), if (on) 0xFF1A2333.toInt() else 0x001A2333).apply {
                duration = 260
                addUpdateListener { t.bg.setColor(it.animatedValue as Int) }
                start()
            }
            val to = if (on) cAcc else cMut
            val from = t.tint
            t.tint = to
            ValueAnimator.ofArgb(from, to).apply {
                duration = 240
                addUpdateListener { t.icon.setColorFilter(it.animatedValue as Int) }
                start()
            }
            t.icon.animate().cancel()
            t.icon.animate().scaleX(if (on) 1.15f else 1f).scaleY(if (on) 1.15f else 1f).setDuration(320).setInterpolator(OvershootInterpolator(3f)).start()
            t.label.setTextColor(if (on) cTx else cMut)
            t.label.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    // bottom sheet with the other pages
    private fun openMore() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cCard)
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            setPadding(dp(18), dp(10), dp(18), dp(24))
        }
        sheet.addView(View(this).apply { background = shape(cLine, 3) }, LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) })
        sheet.addView(tv("More", 20f, cTx, true), LinearLayout.LayoutParams(FILL, HUG).apply { bottomMargin = dp(8) })
        var n = 0
        for (sec in moreSecs) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = shape(if (sec == curSec) cSec else 0x00000000, 16)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                isClickable = true
                setOnClickListener { dlg.dismiss(); showSection(sec) }
            }
            val chip = FrameLayout(this).apply { background = shape(cTile, 14) }
            chip.addView(ic(secIcons[sec], 22, if (sec == curSec) cAcc else cGlow), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
            r.addView(chip, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(14) })
            r.addView(tv(secNames[sec], 17f, cTx, true), LinearLayout.LayoutParams(0, HUG, 1f))
            press(r)
            sheet.addView(r, LinearLayout.LayoutParams(FILL, HUG).apply { topMargin = dp(4) })
            r.alpha = 0f
            r.translationY = dp(16).toFloat()
            r.animate().alpha(1f).translationY(0f).setStartDelay(60L + n * 45L).setDuration(300).setInterpolator(DecelerateInterpolator()).start()
            n++
        }
        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
            setGravity(Gravity.BOTTOM)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setWindowAnimations(android.R.style.Animation_InputMethod)
            setDimAmount(0.6f)
        }
        dlg.show()
    }

    private fun stagger(page: LinearLayout) {
        for (j in 0 until page.childCount) {
            val v = page.getChildAt(j)
            v.animate().cancel()
            v.alpha = 0f
            v.translationY = dp(18).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(j * 55L).setDuration(320).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun showSection(i: Int) {
        if (i == curSec) return
        val prev = curSec
        curSec = i
        for (k in scrolls.indices) {
            val sv = scrolls[k]
            sv.animate().cancel()
            if (k == i) {
                sv.visibility = View.VISIBLE
                sv.scrollTo(0, 0)
                if (prev >= 0) {
                    sv.alpha = 0f
                    sv.translationX = dp(if (i > prev) 30 else -30).toFloat()
                    sv.animate().alpha(1f).translationX(0f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
                } else {
                    sv.alpha = 1f
                    sv.translationX = 0f
                }
                stagger(pages[k])
            } else {
                sv.visibility = View.GONE
                sv.alpha = 1f
                sv.translationX = 0f
            }
        }
        updateNav(i)
        readyTv.visibility = if (i == 0) View.VISIBLE else View.GONE
        bump(secTv, secNames[i])
    }

    // one row of the "Before you start" list: a round tick (green when ready), a title and a small status line
    private fun checkRow(p: LinearLayout, title: String, last: Boolean, onClick: () -> Unit) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isClickable = true
            setOnClickListener { onClick() }
        }
        val left = FrameLayout(this)
        if (!last) left.addView(View(this).apply { setBackgroundColor(cLine) }, FrameLayout.LayoutParams(dp(3), FILL, Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(36) })
        val dot = FrameLayout(this)
        val bg = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cSec) }
        dot.background = bg
        val icon = ImageView(this).apply { setImageResource(R.drawable.ic_dot); setColorFilter(cWarn) }
        dot.addView(icon, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        left.addView(dot, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER_HORIZONTAL))
        r.addView(left, LinearLayout.LayoutParams(dp(40), FILL))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(if (last) 0 else 16)) }
        col.addView(tv(title, 17f, cTx, true))
        val sub = tv("", 14f, cMut)
        col.addView(sub)
        r.addView(col, LinearLayout.LayoutParams(0, HUG, 1f).apply { leftMargin = dp(14) })
        press(r)
        add(p, r, if (checkRows.isEmpty()) 14 else 0)
        checkRows.add(CheckRow(dot, bg, icon, sub))
    }

    private fun setCheck(i: Int, ok: Boolean, text: String) {
        val r = checkRows[i]
        r.sub.setIfChanged(text)
        if (r.ok == ok) return
        val first = r.ok == null
        r.ok = ok
        r.bg.setColor(if (ok) cOk else cSec)
        r.icon.setImageResource(if (ok) R.drawable.ic_check else R.drawable.ic_dot)
        r.icon.setColorFilter(if (ok) 0xFF06251C.toInt() else cWarn)
        if (!first) {
            r.dot.scaleX = 0.6f
            r.dot.scaleY = 0.6f
            r.dot.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(OvershootInterpolator(3f)).start()
        }
    }

    private fun paintStart(running: Boolean) {
        if (startRunning == running) return
        startRunning = running
        (startBtn.tag as TextView).text = if (running) "Stop Macro" else "Start Macro"
        (startBtn.getChildAt(0) as ImageView).setImageResource(if (running) R.drawable.ic_stop else R.drawable.ic_play)
        startBtn.background = shape(if (running) 0xFFE5484D.toInt() else cAcc, 18)
        startBtn.scaleX = 0.94f
        startBtn.scaleY = 0.94f
        startBtn.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(3f)).start()
    }

    private fun openRoblox() {
        val i = packageManager.getLaunchIntentForPackage(Cfg.ROBLOX)
        if (i != null) startActivity(i) else Toast.makeText(this, "Roblox is not installed", Toast.LENGTH_SHORT).show()
    }

    // change one button position by typing the numbers
    private fun editPos(k: String) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(8), dp(22), 0) }
        val ex = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "X"; setText(Cfg.get(this@MainActivity, k + "_x").toString()) }
        val ey = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "Y"; setText(Cfg.get(this@MainActivity, k + "_y").toString()) }
        box.addView(ex)
        box.addView(ey)
        android.app.AlertDialog.Builder(this)
            .setTitle(Cfg.label[k] ?: k)
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val nx = ex.text.toString().trim().toIntOrNull()
                val ny = ey.text.toString().trim().toIntOrNull()
                if (nx != null && ny != null) {
                    Cfg.put(this, k + "_x", nx)
                    Cfg.put(this, k + "_y", ny)
                    toastShort("Saved")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toastShort(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cfg.migrate(this)
        // sign in first (username and password)
        if (!Auth.isDone(this)) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            return
        }
        // blacklist: the stored list now, the newest list in a moment
        if (Blacklist.blocked(this) != null) {
            startActivity(Intent(this, BannedActivity::class.java))
            finish()
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            return
        }
        Blacklist.refresh(this) {
            if (Blacklist.blocked(this) != null) {
                startActivity(Intent(this, BannedActivity::class.java))
                finish()
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }
        // the bars at the top and bottom are black like the app (no blue bar)
        window.statusBarColor = cBg
        window.navigationBarColor = cBg
        var flags = window.decorView.systemUiVisibility
        flags = flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        flags = flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        window.decorView.systemUiVisibility = flags

        val shell = buildShell()
        useSection(0)
        // phone heat (battery temperature)
        run {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = shape(cCard, 22)
                setPadding(dp(20), dp(16), dp(20), dp(16))
            }
            c.addView(tv("Phone heat", 17f, cTx, true), LinearLayout.LayoutParams(0, HUG, 1f))
            heatTv = tv("--", 17f, cTx, true)
            c.addView(heatTv, LinearLayout.LayoutParams(HUG, HUG).apply { rightMargin = dp(12) })
            heatChip = tv("", 13.5f, cWarn, true).apply { setPadding(dp(14), dp(7), dp(14), dp(7)); background = shape(cSec, 20) }
            c.addView(heatChip, LinearLayout.LayoutParams(HUG, HUG))
            add(root, c, 4)
        }

        // Before you start: every row turns green when it is ready, tap a row to fix it
        val chk = card("Before you start")
        checkRow(chk, "Accessibility service", false) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        checkRow(chk, "Screen capture", false) { if (!Cap.active) requestCapture() else toastShort("Screen capture is on") }
        checkRow(chk, "Wireless debugging", false) { showSection(9) }
        checkRow(chk, "Private server", true) { showSection(6) }

        // server + start
        val srv = card(null)
        val srow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val schip = FrameLayout(this).apply { background = shape(cSec, 16) }
        schip.addView(ic(R.drawable.ic_link, 24, cMut), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        srow.addView(schip, LinearLayout.LayoutParams(dp(52), dp(52)).apply { rightMargin = dp(16) })
        val scol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scol.addView(tv("SERVER", 12.5f, cMut, true).apply { letterSpacing = 0.04f })
        srvTv = tv("Any public server", 19f, cTx, true)
        scol.addView(srvTv)
        srvSub = tv("", 13.5f, cMut).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        scol.addView(srvSub)
        srow.addView(scol, LinearLayout.LayoutParams(0, HUG, 1f))
        val chg = tv("Change", 16f, cGlow, true).apply { setPadding(dp(8), dp(8), 0, dp(8)); isClickable = true; setOnClickListener { showSection(6) } }
        press(chg)
        srow.addView(chg, LinearLayout.LayoutParams(HUG, HUG))
        add(srv, srow, 0)
        startBtn = btn("Start Macro", cAcc, R.drawable.ic_play) {
            val sv = MacroService.inst
            if (sv == null) {
                toastShort("Turn on the service first")
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } else if (sv.isRunning()) sv.stop() else sv.startFromApp()
        }
        add(srv, startBtn, 18)
        joinBtn = btn("Open Roblox", cBd, R.drawable.ic_open) {
            val sv = MacroService.inst
            if (sv != null) sv.joinNow() else openRoblox()
        }
        add(srv, joinBtn, 10)
        capBtn = btn("Turn on screen capture", cBd, R.drawable.ic_screen) {
            if (Cap.active) {
                Cap.release()
                stopService(Intent(this, CaptureService::class.java))
                toastShort("Screen capture closed")
            } else requestCapture()
        }
        add(srv, capBtn, 10)

        val st = card(null)
        pillBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(14), dp(6))
        }
        pillDot = ic(R.drawable.ic_dot, 14, cBad)
        pillBox.addView(pillDot, LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(6) })
        pill = tv("", 13f, cBad, true)
        pillBox.addView(pill, LinearLayout.LayoutParams(HUG, HUG))
        st.addView(pillBox, LinearLayout.LayoutParams(HUG, HUG))
        add(st, tv("State", 11f, cMut), 12)
        stateTv = tv("", 18f, cTx, true)
        add(st, stateTv, 2)

        val r1 = hrow()
        tCatch = tile(r1, R.drawable.ic_fish, cGlow, "Catches", true)
        tFail = tile(r1, R.drawable.ic_cancel, cBad, "Failed", false)
        add(st, r1, 12)
        val r2 = hrow()
        tSell = tile(r2, R.drawable.ic_tag, cWarn, "Sells", true)
        tRun = tile(r2, R.drawable.ic_timer, cAcc, "Run time", false)
        add(st, r2, 8)

        val k1 = hrow()
        kCap = kv(k1, "Capture", true)
        kTaps = kv(k1, "Taps ok / cancelled", false)
        add(st, k1, 14)
        val k2 = hrow()
        kChecks = kv(k2, "Checks per second", true)
        kLat = kv(k2, "Latency", false)
        add(st, k2, 10)
        val k3 = hrow()
        kBite = kv(k3, "Bite time", true)
        kAim = kv(k3, "AI aim", false)
        add(st, k3, 10)

        val fs = card("Fishing statistics", R.drawable.ic_fish)
        statsTv = tv("", 12f, cTx).apply { typeface = Typeface.MONOSPACE }
        add(fs, statsTv, 8)
        add(fs, btn("Reset all-time statistics", cBd, R.drawable.ic_cancel) {
            Stats.reset(this)
            Toast.makeText(this, "All-time statistics reset", Toast.LENGTH_SHORT).show()
        }, 10)

        svcBtn = btn("Turn on service", cAcc, R.drawable.ic_power) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        row(st,
            svcBtn,
            btn("Turn off service", cBd, R.drawable.ic_stop) {
                val s = MacroService.inst
                if (s != null) s.turnOff() else Toast.makeText(this, "The service is already off", Toast.LENGTH_SHORT).show()
            })
        add(st, btn("Open Roblox", cBd, R.drawable.ic_open) {
            val i = packageManager.getLaunchIntentForPackage(Cfg.ROBLOX)
            if (i != null) startActivity(i) else Toast.makeText(this, "Roblox is not installed", Toast.LENGTH_SHORT).show()
        }, 8)

        val pc = card("Button positions (automatic)", R.drawable.ic_target)
        posStatus = tv("", 12.5f, cMut)
        add(pc, posStatus, 8)
        add(pc, btn("Fit positions to my screen", cBd, R.drawable.ic_target) {
            val s = MacroService.inst
            if (s != null) {
                s.autoPoints(true)
                toastShort("Positions set for this screen")
            } else toastShort("Turn on the service first")
        }, 8)
        for (k in Cfg.keys) {
            val pr = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                setOnClickListener { editPos(k) }
            }
            pr.addView(tv(Cfg.label[k] ?: k, 12.5f, cMut), LinearLayout.LayoutParams(0, HUG, 1f).apply { rightMargin = dp(10) })
            val v = tv("", 12.5f, cTx, true)
            pr.addView(v, LinearLayout.LayoutParams(HUG, HUG))
            press(pr)
            add(pc, pr, 10)
            posVals[k] = v
        }

        val how = card("How to use", R.drawable.ic_compass)
        step(how, 1, "Turn on the service, then open Roblox. A small LuminFish bar appears with Start and a settings button.")
        step(how, 2, "Start / Stop is on the bar. The settings button next to it opens the full panel and closes it again.")
        step(how, 3, "Turn on screen capture (Control page, or Detection). Android asks for permission. The macro reads the screen only through it, so it cannot start without it.")
        step(how, 4, "Pair Wireless debugging once (PC mode page, only the 6 digit code). Every tap, swipe and hold is sent through it, like a PC macro. The macro will not start while it is disconnected.")
        step(how, 5, "Button positions are set automatically for your screen. If one lands off its button, tap its row on the Fishing page and type the right numbers.")
        step(how, 5, "Press the big play button or the Toggle to start switch under it. If Start is refused, the panel shows what is missing and you can tap the red row to fix it. Use Test detection while the reeling bar shows.")

        add(root, tv("Fishing and selling helper for Sol’s RNG. Not affiliated with Roblox. Macros can break game rules and get accounts banned.", 12f, cMut), 14)

        useSection(1)
        val fish = card("Fishing", R.drawable.ic_fish)
        field(fish, "Cast hold (ms)", "cast")
        field(fish, "Stop after N catches (0 = never)", "maxcatch")

        useSection(2)
        val mon = card("Live detection", R.drawable.ic_speed)
        monTv = tv("", 12f, cTx).apply { typeface = Typeface.MONOSPACE; background = shape(cBg, 12, cBd); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        add(mon, monTv, 8)
        add(mon, tv("Zone match", 11f, cMut), 10)
        val track = FrameLayout(this).apply { background = shape(cBg, 6, cBd) }
        meter = View(this).apply { background = shape(cOk, 6); pivotX = 0f; scaleX = 0f }
        track.addView(meter, FrameLayout.LayoutParams(FILL, dp(12)))
        add(mon, track, 4)
        add(mon, tv("Updates live while the macro runs. To test: open Roblox with the reeling bar showing and use Test detection in the LuminFish panel (Settings).", 11f, cMut), 8)
        val det = card("Detection (whole screen)", R.drawable.ic_robot)
        sw(det, "AI Autopilot (learns the best aim, recovers when stuck)", "ai")
        add(det, btn("Reset what the AI learned", cBd, R.drawable.ic_trash) {
            Ai.reset(this)
            Toast.makeText(this, "AI memory cleared", Toast.LENGTH_SHORT).show()
        }, 8)
        field(det, "AI: seconds without progress before it recovers", "stuck")
        field(det, "Tap press length (ms)", "taphold")
        sw(det, "Animations (sign-in screen, tap circles, click circles)", "anim")
        sw(det, "Find the Fish / Exit / X buttons on the screen (picture recognition on the screen capture)", "scene")
        sw(det, "Any zone colour (the green zone can change colour)", "anyzone")
        sw(det, "Show small circles where the macro taps", "tapdots")
        sw(det, "One tap when the blue fill reaches the left edge of the zone (script-like, default)", "edgetap")
        sw(det, "Save a picture of the screen when a button is not recognised (Android/data/com.solmacro/files/debug)", "savepics")
        sw(det, "Learn the Fish / Exit buttons from my own screen", "learnpics")
        sw(det, "Debug overlay (green, yellow, red box)", "debug")
        add(det, btn("Test button recognition now (Fish / Exit / X)", cAcc, R.drawable.ic_robot) {
            val sv = MacroService.inst
            if (sv == null) Toast.makeText(this, "Turn on the LuminFish service first, then open the game and try again", Toast.LENGTH_LONG).show() else sv.testButtons()
        }, 8)
        field(det, "Minimum bar size (pixels)", "minpx")
        field(det, "Max seconds to wait for the bar", "maxwait")
        field(det, "Time between reel taps (ms)", "tapms")
        field(det, "Close button X (caught or failed panel)", "dismiss_x")
        field(det, "Close button Y (caught or failed panel)", "dismiss_y")
        sw(det, "Precision tap engine (tracks every tap until its lift is seen)", "tapeng")
        sw(det, "Timed tapping, older engine (tap only when the marker is about to leave the zone)", "tapmode")
        cycleBtn(det, "tapprec", intArrayOf(0, 1, 2)) { "Tap precision: " + (if (it == 0) "Normal (safe)" else if (it == 1) "High" else "Max (tight)") }
        sw(det, "Learn the real drain speed while reeling", "learn")
        sw(det, "Widen the color match after a missed bar", "widen")
        add(det, tv("Timing", 14f, cTx, true), 14)
        field(det, "Result panel wait (ms)", "resultms")
        field(det, "Wait after closing the result (ms)", "dismisswait")
        sw(det, "Adaptive recast time (learns how long bites take)", "adapt")
        field(det, "Wait after casting before looking (ms)", "castdelay")
        field(det, "Bar counts as finished after (ms)", "gonems")
        field(det, "Pause after a catch (ms)", "postcatch")

        useSection(7)
        val fl = card("Floating button", R.drawable.ic_image)
        add(fl, tv("A round button stays on screen over Roblox. Tap it to open the control bar and tap it again to close it. Drag it to move it.", 12f, cMut), 6)
        prevIcon = roundIcon(72)
        applyIcon(prevIcon)
        fl.addView(prevIcon)
        row(fl, btn("Pick an icon", cAcc, R.drawable.ic_image) { pickIcon() }, btn("Default icon", cBd, R.drawable.ic_repeat) { resetIcon() })

        val pb = card("Panel background", R.drawable.ic_palette)
        add(pb, tv("Pick a photo or a GIF for the back of the control panel. GIFs move on Android 9 and newer.", 12f, cMut), 6)
        bgPrev = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = shape(0xFF050818.toInt(), 14, cLine)
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
        }
        pb.addView(bgPrev, LinearLayout.LayoutParams(FILL, dp(130)).apply { topMargin = dp(10) })
        showBgPreview()
        row(pb, btn("Choose photo or GIF", cAcc, R.drawable.ic_image) { pickBg() }, btn("No background", cBd, R.drawable.ic_cancel) { PanelBg.clear(this); showBgPreview() })
        cycleBtn(pb, "bg_dim", intArrayOf(15, 30, 45, 60, 75)) { "Darken background: $it%" }
        cycleBtn(pb, "psize", intArrayOf(0, 1, 2)) { "Panel size: " + (if (it == 0) "Small" else if (it == 1) "Normal" else "Big") }

        useSection(2)
        val cap = card("Screen capture (required)", R.drawable.ic_screen)
        add(cap, tv("LuminFish reads the screen only through Android's screen capture (MediaProjection), about 30 times a second. There are no other screen sources: the macro cannot start while it is off. Android asks for permission each time you turn it on.", 12f, cMut), 6)
        add(cap, btn("Turn on screen capture", cAcc, R.drawable.ic_play) { requestCapture() }, 12)
        add(cap, btn("Close screen capture", cBd, R.drawable.ic_stop) { Cap.release(); stopService(Intent(this, CaptureService::class.java)) }, 8)

        useSection(3)
        val mv = card("Movement, camera and Shift Lock", R.drawable.ic_compass)
        add(mv, tv("Scripts press real keyboard keys through Wireless debugging (W A S D walk, arrows turn the camera, Shift = Shift Lock). One command per line:\nmove up 1.5   (also down, left, right, w, a, s, d)\ncamera left 250\nshiftlock\nkey e   |   key space   |   key w 1.5\ntype /e dance\ntap inv\nwait 1\n# comment", 12f, cMut), 6)
        field(mv, "Joystick push distance (pixels)", "joyr")
        script(mv, "Run once when you press START", "script_start")
        script(mv, "Run before selling (walk to the seller)", "script_pre")
        script(mv, "Run after selling (walk back)", "script_post")

        useSection(1)
        val sell = card("Selling", R.drawable.ic_tag)
        sw(sell, "Auto sell", "sell")
        field(sell, "Sell every N catches", "every")
        field(sell, "Menu delay (ms)", "mdelay")
        field(sell, "Sell trigger: 0 = every N catches, 1 = every N minutes, 2 = whichever comes first", "sellmode")
        field(sell, "Sell every N minutes (used by trigger 1 and 2)", "sellmin")
        sw(sell, "Tap Confirm after Sell all", "sellconf")

        val rel = card("Reliability", R.drawable.ic_timer)
        sw(rel, "Smart timing (learns the bite time, saves battery while waiting)", "smart")
        sw(rel, "Click recovery (resumes clicking when taps stop working)", "recover")
        sw(rel, "Anti-freeze (recovers when the game stops moving)", "freeze")
        field(rel, "Freeze limit (seconds without any screen change)", "freezesec")
        sw(rel, "Verify catches (count a catch only after the result panel is seen)", "verify")

        useSection(5)
        val wh = card("Discord webhook", R.drawable.ic_send)
        sw(wh, "Send webhook messages", "whon")
        linkField(wh, "Webhook URLs (one per line, you can add several channels)", "webhook",
            "https://discord.com/api/webhooks/...", true) { webhookCheck(it) }
        field(wh, "Progress message every N catches (0 = off)", "whevery")
        add(wh, btn("Send test message", cAcc, R.drawable.ic_send) {
            Hook.send(this, "Test", "LuminFish webhook works", 0x38D39F)
            Toast.makeText(this, "Sent, check the log below", Toast.LENGTH_SHORT).show()
        }, 12)

        val ba = card("Biome alerts", R.drawable.ic_chat)
        add(ba, tv("Pick which biomes send a Discord message. The message copies the SolsScope biome alert: a heading, your private server link (Rejoin settings), then an embed with the biome icon, Channel, Time, Jump to Message and a small footer.", 12f, cMut), 4)
        linkField(ba, "Webhook URL for biome alerts (same list as the Discord webhook card)", "webhook",
            "https://discord.com/api/webhooks/...", true) { webhookCheck(it) }
        linkField(ba, "Private server link (shown under the biome heading)", "pslink",
            "https://www.roblox.com/share?code=...&type=Server", false) { serverLinkCheck(it) }
        biomeChips(ba)
        sw(ba, "Also send a message when a biome ends", "bioend")
        textField(ba, "Footer text (empty = Message <@your ID> for any bugs)", "whfooter", "")
        add(ba, btn("Send test biome message", cAcc, R.drawable.ic_send) {
            Hook.biomeTest(this)
            Toast.makeText(this, "Sent a sample RAINY message, check your channel", Toast.LENGTH_SHORT).show()
        }, 12)
        sw(ba, "Status report to the webhooks", "statuson")
        field(ba, "Status report every N minutes (minimum 5)", "statusmin")

        useSection(4)
        val ex = card("Anti-kick and screenshots", R.drawable.ic_gear)
        sw(ex, "Anti-kick (small camera move when nothing was tapped)", "afk")
        field(ex, "Anti-kick after N minutes without taps", "afkmin")
        sw(ex, "Send a screenshot to the webhooks (from the screen capture)", "shoton")
        field(ex, "Screenshot every N minutes", "shotmin")

        useSection(4)
        val bw = card("Biome watch (reads the screen text)", R.drawable.ic_eye)
        add(bw, tv("Reads the biome name from the screen and sends the alert you set up in Discord > Biome alerts when it changes. Works with or without fast capture (without it Android 11 or newer is needed). Set it up in the LuminFish panel while Roblox is open: Settings > Set biome area, tap the top-left and bottom-right corner of the biome name, then Test biome read to see what it reads.", 12f, cMut), 4)
        sw(bw, "Biome watch", "bio")
        field(bw, "Check every N seconds (minimum 1, lower = faster alerts)", "biosec")
        bioTv = tv("", 12f, cTx)
        add(bw, bioTv, 8)

        useSection(6)
        val rj = card("Auto rejoin", R.drawable.ic_repeat)
        add(rj, tv("If Roblox closes, crashes or shows a disconnect screen, the macro opens Roblox again (and your private server link if you add one) and carries on. Needs fast capture for the disconnect screen check.", 12f, cMut), 6)
        sw(rj, "Auto rejoin", "rejoin")
        linkField(rj, "Private server link (optional)", "pslink",
            "https://www.roblox.com/games/...?privateServerLinkCode=...", false) { serverLinkCheck(it) }
        sw(rj, "Auto join: Start opens the private server link first when Roblox is not open", "autojoin")
        add(rj, btn("Join the private server now", cAcc, R.drawable.ic_link) {
            val sv = MacroService.inst
            if (sv != null) sv.joinNow() else openRoblox()
        }, 10)
        field(rj, "Seconds to wait for Roblox to load", "rejoinsec")

        useSection(4)
        val ww = card("Word watch (merchant, auras, anything)", R.drawable.ic_eye)
        add(ww, tv("Reads the screen text and sends a webhook message with a picture when one of your words shows up, for example Mari, Jester or an aura name. Set the area in the panel: Settings > Set watch area (leave it unset to read the whole screen, slower). Reading can be wrong. The same word is only reported once every 5 minutes.", 12f, cMut), 6)
        sw(ww, "Word watch", "watch")
        textField(ww, "Words (separated by commas)", "watchwords", "mari, jester")
        field(ww, "Check every N seconds (minimum 3)", "watchsec")
        sw(ww, "Ping me when a word is seen", "pingwatch")
        sw(ww, "Ping me on rare biomes (needs biome watch)", "pingrare")
        textField(ww, "Discord user ID to ping (type & before a role ID)", "pingid", "123456789012345678")

        useSection(3)
        val tk = card("Timed tasks (auto craft, buy, biome items)", R.drawable.ic_timer)
        add(tk, tv("Runs your script every N minutes between casts. Use the same commands as above, plus: tap p1 (extra points P1 to P6, set in the panel: Settings > Set extra points) or tap 540 1200 (screen pixels). Example for a craft: tap p1, wait 1, tap p2, wait 1.", 12f, cMut), 6)
        for (n in 1..3) {
            sw(tk, "Task $n on", "t" + n + "on")
            field(tk, "Task $n every N minutes", "t" + n + "min")
            script(tk, "Task $n script", "t" + n + "s")
        }

        useSection(9)
        val wd = card("Wireless debugging (required)", R.drawable.ic_wifi)
        add(wd, tv("The macro sends its taps through the phone's own Wireless debugging, like a PC macro does. You only type the 6 digit pairing code: the phone finds the ports and connects by itself. Pair once, it reconnects on its own after that.", 12.5f, cMut), 6)
        step(wd, 1, "Connect to Wi-Fi. Settings > Developer options > Wireless debugging: turn it on.")
        step(wd, 2, "Open LuminFish and Settings together (split-screen or a floating window). Tap Pair device with pairing code and keep that box open.")
        step(wd, 3, "Type the 6 digit code below and tap Pair. Done: it connects right after.")
        add(wd, btn("Open Developer options", cBd, R.drawable.ic_gear) {
            try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (e: Exception) { toastShort("Open Settings > Developer options yourself") }
        }, 10)
        add(wd, tv("Pairing code (6 digits)", 12f, cMut), 12)
        codeEt = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "123456"; styleEdit(this) }
        add(wd, codeEt, 4)
        adbTv = tv("", 13.5f, cMut)
        row(wd,
            btn("Pair", cAcc, R.drawable.ic_link) {
                val code = codeEt.text.toString().trim()
                if (code.length < 6) {
                    toastShort("Type the 6 digit pairing code")
                } else {
                    adbTv.text = "Pairing..."
                    adbTv.setTextColor(cMut)
                    Adb.pair(this, code) { ok, msg ->
                        adbTv.text = msg
                        adbTv.setTextColor(if (ok) cOk else cBad)
                        if (ok) codeEt.setText("")
                    }
                }
            },
            btn("Connect", cAcc, R.drawable.ic_wifi) {
                adbTv.text = "Connecting..."
                adbTv.setTextColor(cMut)
                Adb.connect(this) { ok, msg ->
                    adbTv.text = msg
                    adbTv.setTextColor(if (ok) cOk else cBad)
                }
            })
        add(wd, btn("Disconnect", cBd, R.drawable.ic_cancel) {
            Adb.disconnect { _, msg -> adbTv.text = msg; adbTv.setTextColor(cMut) }
        }, 8)
        add(wd, adbTv, 12)

        val pcm = card("PC mode", R.drawable.ic_phone)
        add(pcm, tv("Turns on Android's desktop style windows (freeform windows, resizable apps) through Wireless debugging, so Roblox acts more like it does on a PC. Some phones need a restart before it shows. Turn it off the same way.", 12.5f, cMut), 6)
        row(pcm,
            btn("PC mode on", cAcc, R.drawable.ic_check) {
                Adb.pcMode(this, true) { ok, msg -> adbTv.text = msg; adbTv.setTextColor(if (ok) cOk else cBad) }
            },
            btn("PC mode off", cBd, R.drawable.ic_cancel) {
                Adb.pcMode(this, false) { ok, msg -> adbTv.text = msg; adbTv.setTextColor(if (ok) cOk else cBad) }
            })
        add(pcm, tv("Taps, swipes and holds always go through Wireless debugging (no Accessibility clicking), the way a PC macro sends input.", 12.5f, cMut), 10)

        val kb = card("Keyboard (PC keys)", R.drawable.ic_robot)
        add(kb, tv("Wireless debugging also types real keyboard keys, so Roblox sees a PC keyboard: W A S D walk, the arrow keys turn the camera, Space jumps, Shift is Shift Lock. Open Roblox first (split-screen), then try the buttons.", 12.5f, cMut), 6)
        sw(kb, "Use keyboard keys for movement, camera and Shift Lock (instead of the on-screen joystick)", "kbmove")
        row(kb,
            btn("Test Space", cBd, R.drawable.ic_play) { if (!Adb.key(this, "space", 0L)) toastShort("Wireless debugging is not connected") },
            btn("Test W 1 s", cBd, R.drawable.ic_play) { if (!Adb.key(this, "w", 1000L)) toastShort("Wireless debugging is not connected") })

        useSection(8)
        val lg = card("Log", R.drawable.ic_log)
        logTv = tv("", 11f, cMut).apply { typeface = Typeface.MONOSPACE; background = shape(cBg, 12, cBd); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        add(lg, logTv, 8)
        add(lg, btn("Copy log", cBd, R.drawable.ic_copy) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("LuminFish log", Dbg.tail(150)))
            Toast.makeText(this, "Log copied", Toast.LENGTH_SHORT).show()
        }, 10)

        if (intent.getBooleanExtra("capture", false)) {
            autoReturn = true
            requestCapture()
        }
        val frame = FrameLayout(this)
        frame.setBackgroundColor(cBg)
        frame.addView(shell, FrameLayout.LayoutParams(FILL, FILL))
        setContentView(frame)
        showSection(0)
    }

    // the panel asked for fast capture while this screen was already open
    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i)
        if (i.getBooleanExtra("capture", false)) {
            autoReturn = true
            requestCapture()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::accountChip.isInitialized) refreshChip()
        handler.post(tick)
        logoAnim?.cancel()
        logoAnim = ObjectAnimator.ofFloat(logo, "rotation", -4f, 4f).apply {
            duration = 2400
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
        logoAnim?.cancel()
        logoAnim = null
    }

    private fun refreshControl(on: Boolean) {
        val capOn = Cap.active
        val link = Cfg.gets(this, "pslink").trim()
        val adbUp = Adb.isUp()
        setCheck(0, on, if (on) "On" else "Off, tap to turn on")
        setCheck(1, capOn, if (capOn) "On" else "Off, tap to turn on")
        setCheck(2, adbUp, if (adbUp) "Connected" else "Not connected, tap to pair with the code")
        setCheck(3, link.isNotEmpty(), if (link.isEmpty()) "Optional: any public server" else if (Cfg.get(this, "autojoin") == 1) "Link saved, auto join is on" else "Link saved, auto join is off")
        Adb.ensure(this)
        val ready = (if (on) 1 else 0) + (if (capOn) 1 else 0) + (if (adbUp) 1 else 0)
        readyTv.setIfChanged("$ready of 3 ready")
        readyTv.setTextColor(if (ready == 3) cOk else cMut)
        srvTv.setIfChanged(if (link.isEmpty()) "Any public server" else "Private server")
        srvSub.setIfChanged(if (link.isEmpty()) "Add a private server in Server settings" else link)
        (joinBtn.tag as TextView).setIfChanged(if (link.isEmpty()) "Open Roblox" else "Join private server")
        paintStart(MacroService.inst?.isRunning() == true)
        if (capShown != capOn) {
            capShown = capOn
            (capBtn.tag as TextView).text = if (capOn) "Close screen capture" else "Turn on screen capture"
            (capBtn.getChildAt(0) as ImageView).setImageResource(if (capOn) R.drawable.ic_stop else R.drawable.ic_screen)
        }
        val bi = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tc = (bi?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        heatTv.setIfChanged(if (tc <= 0.0) "--" else "%.1f°C".format(tc))
        val hs = if (tc <= 0.0) "" else if (tc < 38.0) "Cool" else if (tc < 42.0) "Warm" else "Hot"
        heatChip.setIfChanged(if (hs.isEmpty()) "" else "●  $hs")
        heatChip.setTextColor(if (tc < 38.0) cOk else if (tc < 42.0) cWarn else cBad)
        heatChip.visibility = if (hs.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun refresh() {
        val on = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
            .contains("$packageName/")
        refreshControl(on)
        if (curSec == 9 && adbTv.text.isEmpty()) {
            adbTv.text = if (Adb.isUp()) "Connected" else Adb.note
            adbTv.setTextColor(if (Adb.isUp()) cOk else cMut)
        }
        bump(pill, if (on) "Service ON" else "Service OFF")
        pillBox.background = shape(if (on) 0xFF10352A.toInt() else 0xFF3A1A1E.toInt(), 20, if (on) 0x6638D39F else 0x66FF6B6B)
        pill.setTextColor(if (on) cOk else cBad)
        pillDot.setColorFilter(if (on) cOk else cBad)
        bump(stateTv, Dbg.state)
        val run = if (Dbg.startMs > 0 && Dbg.state != "Idle") (SystemClock.uptimeMillis() - Dbg.startMs) / 1000 else 0L
        bump(tCatch, Dbg.catches.toString())
        bump(tFail, Dbg.fails.toString())
        bump(tSell, Dbg.sells.toString())
        tRun.setIfChanged("${run / 60}:${(run % 60).toString().padStart(2, '0')}")
        kCap.setIfChanged(if (Cap.active) "Screen capture on" else "Screen capture off")
        kTaps.setIfChanged("${Dbg.tapOk} / ${Dbg.tapCancel}")
        kChecks.setIfChanged(Dbg.fps.toString())
        kLat.setIfChanged("${Dbg.latency} ms")
        kBite.setIfChanged("${Dbg.biteMs} ms")
        kAim.setIfChanged(Dbg.aiBias)
        val liveSec = MacroService.inst?.activeSeconds() ?: 0L
        statsTv.setIfChanged(Stats.session(liveSec) + "\n\n" + Stats.allTime(this, liveSec))
        posStatus.setIfChanged("Set by themselves for your screen (" + Cfg.get(this, "pts_w") + " x " + Cfg.get(this, "pts_h") + "). Tap a row to change its numbers.")
        posStatus.setTextColor(cMut)
        for (k in Cfg.keys) posVals[k]?.setIfChanged("${Cfg.get(this, k + "_x")}, ${Cfg.get(this, k + "_y")}")
        logTv.setIfChanged(Dbg.tail(25).ifEmpty { "No log yet" })
        if (curSec == 4) {
            bioTv.setIfChanged("Now: " + (Biome.cur?.title ?: "not read yet") + "\n" + Biome.summary())
        }
        if (curSec == 2) {
            monTv.setIfChanged("Capture   " + (if (Cap.active) "MediaProjection" else "off") + "\nChecks/s  ${Dbg.fps}\nLatency   ${Dbg.latency} ms\nBar       " +
                (if (Dbg.barFound) "found" else "not seen") + "\nZone px   ${Dbg.zonePx}\nMarker px ${Dbg.markerPx}\nIn zone   ${Dbg.inZone}%\nTaps      ${Dbg.tapOk} ok, ${Dbg.tapCancel} cancelled\nAI brain  ${Dbg.aiInfo}")
            val pct = minOf(100, Dbg.zonePx * 100 / maxOf(Cfg.get(this, "minpx"), 1))
            meter.animate().scaleX(pct / 100f).setDuration(160).start()
            (meter.background as? GradientDrawable)?.setColor(if (pct >= 100) cOk else if (pct >= 50) cWarn else cBad)
        }
    }
}
