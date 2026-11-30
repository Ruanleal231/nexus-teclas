package com.nexus.vkeys

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class TapService : AccessibilityService() {

    private class VKey(
        val label: String,
        var cmd: String,
        val btn: TextView,
        val dot: TextView,
        val bp: LayoutParams,
        val dp: LayoutParams,
        var stroke: GestureDescription.StrokeDescription? = null
    )

    private val cmds = listOf("toque", "W", "A", "S", "D", "W+A", "W+D", "S+A", "S+D")

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private lateinit var bar: LinearLayout
    private lateinit var barParams: LayoutParams
    private lateinit var modeBtn: TextView
    private lateinit var joy: TextView
    private lateinit var jp: LayoutParams
    private val keys = mutableListOf<VKey>()
    private var edit = true
    private var dens = 1f

    private val btnSize get() = (56 * dens).toInt()
    private val dotSize get() = (28 * dens).toInt()
    private val stickRadius get() = (60 * dens).toInt()

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        dens = resources.displayMetrics.density
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("vkeys", MODE_PRIVATE)
        buildBar()
        buildJoy()
        load()
    }

    override fun onDestroy() {
        keys.forEach { runCatching { wm.removeView(it.btn); wm.removeView(it.dot) } }
        runCatching { wm.removeView(joy) }
        runCatching { wm.removeView(bar) }
        super.onDestroy()
    }

    // ---------- janelas ----------
    private fun lp(w: Int, h: Int, x: Int, y: Int) = LayoutParams(
        w, h, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }

    private fun circle(c: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }

    private fun tv(text: String, size: Float = 16f) = TextView(this).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
    }

    // ---------- barra de controle ----------
    private fun buildBar() {
        val p = (8 * dens).toInt()
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                cornerRadius = 20 * dens
                setColor(Color.parseColor("#DD16161A"))
            }
        }
        barParams = lp(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, (16 * dens).toInt(), (16 * dens).toInt())

        val handle = tv("≡", 20f).apply { setPadding(p * 2, p, p * 2, p) }
        val add = tv("+", 20f).apply { setPadding(p * 2, p, p * 2, p) }
        val del = tv("−", 20f).apply { setPadding(p * 2, p, p * 2, p) }
        modeBtn = tv("editar", 14f).apply { setPadding(p * 2, p, p * 2, p) }
        val close = tv("x", 16f).apply { setPadding(p * 2, p, p * 2, p) }

        val st = FloatArray(2)
        handle.setOnTouchListener { _, e -> drag(bar, barParams, e, st) }
        add.setOnClickListener { addKey("${keys.size + 1}", "toque", 200, 400, 600, 400); save() }
        del.setOnClickListener { removeLast(); save() }
        modeBtn.setOnClickListener { setMode(!edit) }
        close.setOnClickListener { disableSelf() }

        listOf(handle, add, del, modeBtn, close).forEach { bar.addView(it) }
        wm.addView(bar, barParams)
    }

    private fun setMode(editing: Boolean) {
        edit = editing
        modeBtn.text = if (edit) "editar" else "jogar"
        joy.visibility = if (edit) View.VISIBLE else View.GONE
        keys.forEach {
            it.btn.alpha = if (edit) 1f else 0.6f
            refresh(it)
        }
    }

    // ---------- joystick ----------
    private fun buildJoy() {
        val saved = (prefs.getString("joy", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        val dm = resources.displayMetrics
        val x = if (saved.size == 2) saved[0] else (dm.widthPixels * 0.15f).toInt()
        val y = if (saved.size == 2) saved[1] else (dm.heightPixels * 0.6f).toInt()
        joy = tv("joy", 9f).apply { background = circle(Color.parseColor("#CC4C8DE0")) }
        jp = lp(dotSize, dotSize, x, y)
        val st = FloatArray(2)
        joy.setOnTouchListener { _, e -> if (edit) drag(joy, jp, e, st) else false }
        wm.addView(joy, jp)
    }

    // ---------- teclas ----------
    private fun addKey(label: String, cmd: String, bx: Int, by: Int, tx: Int, ty: Int) {
        val btn = tv(label).apply { background = circle(Color.parseColor("#AA303038")) }
        val dot = tv(label, 10f).apply { background = circle(Color.parseColor("#CCE05555")) }
        val bp = lp(btnSize, btnSize, bx, by)
        val dp = lp(dotSize, dotSize, tx, ty)
        val k = VKey(label, cmd, btn, dot, bp, dp)
        val sb = FloatArray(2)
        val sd = FloatArray(2)
        val down = FloatArray(2)

        btn.setOnTouchListener { _, e ->
            if (edit) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { down[0] = e.rawX; down[1] = e.rawY }
                    MotionEvent.ACTION_UP ->
                        if (abs(e.rawX - down[0]) < 12 * dens && abs(e.rawY - down[1]) < 12 * dens) {
                            cycle(k)
                        }
                }
                drag(btn, bp, e, sb)
            } else {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> press(k)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> release(k)
                }
                true
            }
        }
        dot.setOnTouchListener { _, e -> if (edit) drag(dot, dp, e, sd) else false }

        keys.add(k)
        wm.addView(dot, dp)
        wm.addView(btn, bp)
        refresh(k)
    }

    private fun cycle(k: VKey) {
        k.cmd = cmds[(cmds.indexOf(k.cmd) + 1) % cmds.size]
        refresh(k)
        save()
    }

    private fun refresh(k: VKey) {
        val move = k.cmd != "toque"
        k.btn.text = if (move) k.cmd else k.label
        k.btn.textSize = if (move && k.cmd.length > 1) 13f else 16f
        k.dot.visibility = if (edit && !move) View.VISIBLE else View.GONE
    }

    private fun removeLast() {
        val k = keys.removeLastOrNull() ?: return
        runCatching { wm.removeView(k.btn); wm.removeView(k.dot) }
    }

    private fun drag(v: View, p: LayoutParams, e: MotionEvent, st: FloatArray): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { st[0] = e.rawX - p.x; st[1] = e.rawY - p.y }
            MotionEvent.ACTION_MOVE -> {
                p.x = (e.rawX - st[0]).toInt()
                p.y = (e.rawY - st[1]).toInt()
                wm.updateViewLayout(v, p)
            }
            MotionEvent.ACTION_UP -> save()
        }
        return true
    }

    // ---------- toque e movimento ----------
    private fun pt(x: Float, y: Float) = Path().apply { moveTo(x, y) }

    private fun offset(cmd: String): Pair<Int, Int> {
        val r = stickRadius
        var x = 0
        var y = 0
        if (cmd.contains("W")) y -= r
        if (cmd.contains("S")) y += r
        if (cmd.contains("A")) x -= r
        if (cmd.contains("D")) x += r
        return x to y
    }

    private fun startPath(k: VKey): Path {
        if (k.cmd == "toque") return pt(k.dp.x + dotSize / 2f, k.dp.y + dotSize / 2f)
        val cx = jp.x + dotSize / 2f
        val cy = jp.y + dotSize / 2f
        val (ox, oy) = offset(k.cmd)
        return Path().apply { moveTo(cx, cy); lineTo(cx + ox, cy + oy) }
    }

    private fun endPath(k: VKey): Path {
        if (k.cmd == "toque") return startPath(k)
        val (ox, oy) = offset(k.cmd)
        return pt(jp.x + dotSize / 2f + ox, jp.y + dotSize / 2f + oy)
    }

    // constraint: o android cancela o gesto anterior ao despachar outro.
    // um segurar por vez. tocar outra tecla solta o movimento.
    private fun press(k: VKey) {
        val dur = if (k.cmd == "toque") 50L else 120L
        val s = GestureDescription.StrokeDescription(startPath(k), 0, dur, true)
        k.stroke = s
        dispatchGesture(GestureDescription.Builder().addStroke(s).build(), null, null)
    }

    private fun release(k: VKey) {
        val s = k.stroke ?: return
        k.stroke = null
        val end = s.continueStroke(endPath(k), 0, 50, false)
        dispatchGesture(GestureDescription.Builder().addStroke(end).build(), null, null)
    }

    // ---------- salvar ----------
    private fun save() {
        if (!::prefs.isInitialized) return
        val s = keys.joinToString(";") {
            "${it.label},${it.bp.x},${it.bp.y},${it.dp.x},${it.dp.y},${it.cmd}"
        }
        val e = prefs.edit().putString("keys", s)
        if (::jp.isInitialized) e.putString("joy", "${jp.x},${jp.y}")
        e.apply()
    }

    private fun load() {
        val s = prefs.getString("keys", "") ?: ""
        if (s.isEmpty()) return
        s.split(";").forEach {
            val f = it.split(",")
            if (f.size >= 5) {
                val n = f.subList(1, 5).mapNotNull { v -> v.toIntOrNull() }
                val cmd = if (f.size >= 6 && f[5] in cmds) f[5] else "toque"
                if (n.size == 4) addKey(f[0], cmd, n[0], n[1], n[2], n[3])
            }
        }
    }
}
