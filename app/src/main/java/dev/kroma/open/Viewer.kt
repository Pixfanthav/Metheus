package dev.kroma.open

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/* The result picture on the whole screen: two fingers to enlarge, one to move, a double tap to switch between the fit and 3x. */

/**
 * [onSwipe] (-1 / +1) is called for a sideways flick while the picture is at its fitted size. At that size a sideways drag moves the
 * picture with the finger, the next or previous one ([peek], when the holder has it ready) coming in beside it; let go, it goes on
 * to that one past a third of the width or with a quick enough flick, else it springs back. Up and down still flick without following.
 */
internal class ZoomView(ctx: Context, private val onSwipe: (Int) -> Unit) : View(ctx) {
    /** the picture before (-1) or after (+1) this one, to draw beside it while dragged; null: none there, or not read yet */
    var peek: ((Int) -> Bitmap?)? = null
    /** whether there is a picture that way at all (the edges hold back the drag) */
    var has: ((Int) -> Boolean)? = null
    private var bmp: Bitmap? = null
    private val m = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var fit = 1f                 // the scale at which the whole picture fits
    private var scale = 1f
    private var dx = 0f; private var dy = 0f
    /** a single tap (the information panel shows and hides with it) */
    var onTap: (() -> Unit)? = null
    /** true while enlarged past the fitted size (the panel steps aside then) */
    var onZoomed: ((Boolean) -> Unit)? = null
    private var zoomed = false
    private var slide = 0f; private var sliding = false; private var settled = false
    private var anim: android.animation.ValueAnimator? = null

    fun show(b: Bitmap) { anim?.cancel(); slide = 0f; sliding = false; bmp = b; reset(); invalidate() }

    /** the drag let go: on to the picture that way ([dir] -1 / +1) or back (0) */
    private fun settle(dir: Int) {
        settled = true; sliding = false
        if (dir != 0 && has?.invoke(dir) == false) return settle(0)
        val to = -dir * width.toFloat()
        anim?.cancel()
        anim = android.animation.ValueAnimator.ofFloat(slide, to).apply {
            duration = (120 + 160 * Math.abs(to - slide) / maxOf(1, width)).toLong()
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { slide = it.animatedValue as Float; invalidate() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) {
                    if (anim !== a) return
                    anim = null
                    // the neighbour drawn already: it stays on screen while the holder reads the picture itself
                    if (dir != 0) { peek?.invoke(dir)?.let { bmp = it; reset() }; slide = 0f; invalidate(); onSwipe(dir) }
                } })
            start() }
    }

    private fun reset() {
        val b = bmp ?: return
        if (width == 0 || height == 0) return
        fit = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
        scale = fit; dx = 0f; dy = 0f; clamp()
        if (zoomed) { zoomed = false; onZoomed?.invoke(false) }
    }

    /** the picture centred where it is smaller than the view, and never pulled off an edge where it is larger */
    private fun clamp() {
        val b = bmp ?: return
        val w = b.width * scale; val h = b.height * scale
        dx = if (w <= width) (width - w) / 2 else dx.coerceIn(width - w, 0f)
        dy = if (h <= height) (height - h) / 2 else dy.coerceIn(height - h, 0f)
    }

    private fun zoomTo(to: Float, fx: Float, fy: Float) {
        val s = to.coerceIn(fit, fit * MAX_ZOOM)
        // the point under the fingers stays under them
        dx = fx - (fx - dx) * s / scale; dy = fy - (fy - dy) * s / scale; scale = s
        clamp(); invalidate()
        (scale > fit * 1.05f).let { z -> if (z != zoomed) { zoomed = z; onZoomed?.invoke(z) } }
    }

    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { zoomTo(scale * d.scaleFactor, d.focusX, d.focusY); return true }
    })
    private val taps = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { onTap?.invoke(); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean { zoomTo(if (scale > fit * 1.05f) fit else fit * 3, e.x, e.y); return true }
        override fun onScroll(a: MotionEvent?, b: MotionEvent, sx: Float, sy: Float): Boolean {
            if (pinch.isInProgress) return true
            // at the fitted size a drag that is more sideways than up and down moves the picture (and its neighbour) with the finger
            if (scale <= fit * 1.05f && a != null && (sliding || Math.abs(b.x - a.x) > Math.abs(b.y - a.y))) {
                sliding = true; anim?.cancel()
                val d = -sx
                // past an edge (no picture there) the drag only gives a little
                slide += if (has?.invoke(if (slide + d < 0) 1 else -1) == true) d else d * 0.3f
                invalidate(); return true
            }
            dx -= sx; dy -= sy; clamp(); invalidate()
            return true
        }
        override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
            if (a == null || scale > fit * 1.05f || pinch.isInProgress) return true
            val mx = b.x - a.x; val my = b.y - a.y
            // the drag following the finger: a quick flick its way goes on, a flick back returns
            if (sliding) { val fast = Math.abs(vx) > 1200 * resources.displayMetrics.density
                settle(when { fast && vx < 0 && slide < 0 -> 1; fast && vx > 0 && slide > 0 -> -1; Math.abs(slide) > width / 3f -> if (slide < 0) 1 else -1; else -> 0 })
                return true }
            // sideways or up and down, the same: towards the left or the top is the next picture
            if (Math.abs(mx) > width / 6 && Math.abs(mx) > Math.abs(my)) onSwipe(if (mx < 0) 1 else -1)
            else if (Math.abs(my) > height / 8 && Math.abs(my) > Math.abs(mx)) onSwipe(if (my < 0) 1 else -1)
            return true
        }
    })

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) settled = false
        pinch.onTouchEvent(e); taps.onTouchEvent(e)
        // let go without a flick (onFling not called): by how far it was dragged
        if ((e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) && sliding && !settled)
            settle(if (e.actionMasked == MotionEvent.ACTION_UP && Math.abs(slide) > width / 3f) (if (slide < 0) 1 else -1) else 0)
        // a second finger mid-drag: back to the picture, then the pinch
        if (e.actionMasked == MotionEvent.ACTION_POINTER_DOWN && (sliding || anim != null)) { val a = anim; anim = null; a?.cancel(); slide = 0f; sliding = false; settled = true; invalidate() }   // a pinch: the slide snaps back, no glide under the zoom
        return true
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { reset() }
    override fun onDraw(c: Canvas) {
        val b = bmp ?: return
        m.setScale(scale, scale); m.postTranslate(dx + slide, dy)
        c.drawBitmap(b, m, paint)
        if (slide == 0f) return
        // the neighbour coming in, fitted and centred in its own screen beside this one
        val dir = if (slide < 0) 1 else -1
        val n = peek?.invoke(dir) ?: return
        val f = minOf(width.toFloat() / n.width, height.toFloat() / n.height)
        m.setScale(f, f); m.postTranslate((width - n.width * f) / 2 + slide + dir * width, (height - n.height * f) / 2)
        c.drawBitmap(n, m, paint)
    }

    private companion object { const val MAX_ZOOM = 12f }
}

/**
 * A picture with its information under it, in a band of a fixed height: the text's length changes from picture to picture, and a
 * band as tall as its text made the picture jump on every page turned. Text longer than the band goes over the picture's foot.
 */
@android.annotation.SuppressLint("ViewConstructor")
internal class InfoPane(ctx: Context, private val zoom: View, private val info: TextView) : FrameLayout(ctx) {
    private val band = info.lineHeight * LINES + info.paddingTop + info.paddingBottom
    var folded = false; private set
    init {
        info.minHeight = band; info.setBackgroundColor(Color.argb(150, 0, 0, 0))
        addView(zoom, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { bottomMargin = band })
        addView(info, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }
    /** folded away, the picture gets the band's room too */
    fun fold(f: Boolean) {
        folded = f; info.visibility = if (f) View.GONE else View.VISIBLE
        zoom.layoutParams = (zoom.layoutParams as LayoutParams).apply { bottomMargin = if (f) 0 else band }
    }
    private companion object { const val LINES = 6 }     // place, model, size and steps, seed, time, battery
}

/**
 * The viewer's information panel: the picture's settings and, for pictures made since it was added (GenStats), the time it
 * took and the battery's temperature over it. The prompt is left out: it is long and on the main screen already.
 */
internal fun pictureInfo(meta: String?): String {
    val m = meta?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return tr(R.string.no_information_for_this_picture)
    val out = ArrayList<String>()
    // a fine-tune's picture: its family alone (pictures made before 0.11.3 carry the built-in model's full name there)
    (if (m.optString("finetune").isNotEmpty() && m.optString("model_id").isNotEmpty()) ModelKind.family(m.optString("model_id")) else m.optString("model"))
        .takeIf { it.isNotEmpty() }?.let { out.add(it) }
    // a fine-tune brought in: the model line alone reads the same as the built-in model's (its weight format is the fine-tune's)
    m.optString("finetune").takeIf { it.isNotEmpty() }?.let { out.add(tr(R.string.info_finetune_s).format(it)) }
    val size = if (m.has("width")) "${m.optInt("width")}×${m.optInt("height")}" else null
    val steps = if (m.has("steps")) tr(R.string.info_d_steps).format(m.optInt("steps")) else null
    listOfNotNull(size, steps, m.optString("sampler").takeIf { it.isNotEmpty() }?.let { s -> s + (m.optString("scheduler").takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "") },
        if (m.has("cfg")) "CFG %.1f".format(m.optDouble("cfg")) else null).takeIf { it.isNotEmpty() }?.let { out.add(it.joinToString(" · ")) }
    if (m.has("seed")) out.add(tr(R.string.info_seed_d).format(m.optLong("seed")))
    // the LoRAs on one line, each with its strength as the 0..1 number the LoRA cards use (80% -> 0.8): one a line pushed the
    // picture smaller with every LoRA. A long name is cut, and past about two lines the rest is counted (+n)
    m.optJSONArray("loras")?.let { a ->
        val ls = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { l -> val n = l.optString("name")
            (if (n.length > 28) n.take(27) + "…" else n) + " " + java.math.BigDecimal(l.optInt("pct")).movePointLeft(2).stripTrailingZeros().toPlainString() }
        if (ls.isNotEmpty()) { val shown = ArrayList<String>(); var len = 0
            for (x in ls) { if (shown.isNotEmpty() && len + x.length > 80) break; shown.add(x); len += x.length + 3 }
            out.add("LoRA  " + shown.joinToString(" · ") + if (shown.size < ls.size) "  +${ls.size - shown.size}" else "") } }
    m.optJSONObject("gen")?.let { g ->
        val sec = g.optDouble("seconds", -1.0)
        if (sec >= 0) { val t = Math.round(sec * 10); val s = t / 10; out.add(tr(R.string.info_made_in_s).format(if (s >= 60) "${s / 60}:%02d.%d".format(s % 60, t % 10) else "$s.${t % 10}s")) }
        if (g.has("battery_start_c")) {
            val a = g.optDouble("battery_start_c"); val b = g.optDouble("battery_end_c")
            out.add(tr(R.string.info_battery).format(a, b, b - a, g.optDouble("battery_avg_c")))
        }
    }
    return out.joinToString("\n")
}

/**
 * The picture on screen, full size. It shows only what the main screen shows unblurred ([MainActivity.lastBitmap] is null for a
 * blurred or discarded one). A row of tools (Tools.kt) and the buttons: take this picture's
 * settings back to the screen, share it, close.
 */
internal fun MainActivity.openViewer() {
    val first = lastBitmap ?: return
    val dlg = Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen)
    lateinit var zoom: ZoomView
    lateinit var use: View
    lateinit var shareBtn: View
    lateinit var delBtn: View
    lateinit var toolsSync: () -> Unit
    // the information panel: a band between the picture and the buttons (InfoPane). A tap folds it away and gives the picture the room
    var infoWanted = true
    val info = TextView(this).apply {
        setTextColor(Color.argb(230, 255, 255, 255)); textSize = 12.5f; setLineSpacing(0f, 1.15f); setPadding(px(14), px(6), px(14), px(2))
    }
    fun sync() {
        use.visibility = if (lastMeta != null && !running) View.VISIBLE else View.GONE; shareBtn.isEnabled = lastFile != null && !running; delBtn.isEnabled = shareBtn.isEnabled; toolsSync()
        // where in this session's pictures it is, when there is more than one to page through
        info.text = (if (shots.size > 1) "${shotAt + 1} / ${shots.size}\n" else "") + pictureInfo(lastMeta)
    }
    // this session's pictures on either side, read ahead for a drag to show them coming in
    val near = HashMap<Int, Bitmap>(); var closed = false
    fun readAhead() { val at = shotAt; near.keys.retainAll { Math.abs(it - at) <= 1 }; val had = HashSet(near.keys)   // the map: the screen thread's alone
        val want = intArrayOf(at + 1, at - 1).filter { it in shots.indices && it !in had }.map { it to shots[it].first }
        val side = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        if (want.isNotEmpty()) Thread { for ((j, f) in want) { if (closed) break
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }; android.graphics.BitmapFactory.decodeFile(f.absolutePath, o)
            var k = 1; while (maxOf(o.outWidth, o.outHeight) / (k * 2) >= side) k *= 2
            android.graphics.BitmapFactory.decodeFile(f.absolutePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = k })?.let { b ->
                runOnUiThread { if (!closed && Math.abs(shotAt - j) <= 1) near[j] = b } } } }.start() }
    zoom = ZoomView(this) { step ->
        val before = lastBitmap
        showShot(shotAt + step)
        val now = lastBitmap
        if (now != null && now !== before) { zoom.show(now); sync(); readAhead() }
    }
    zoom.has = { d -> shotAt + d in shots.indices }
    zoom.peek = { d -> near[shotAt + d] }
    readAhead()
    use = primary(tr(R.string.use_these_settings)) { lastMeta?.let { dlg.dismiss(); applyPictureMeta(it) } }
    shareBtn = button(tr(R.string.share)) { shareLast() }
    // the same delete as the foot bar's (asked first unless "don't ask again"); the picture before it comes up, or the viewer closes
    delBtn = button(tr(R.string.delete)) { trashShown { lastBitmap?.let { zoom.show(it); sync() } ?: dlg.dismiss() } }
    val pane = InfoPane(this, zoom, info)
    val foldInfo = { infoWanted = !infoWanted; pane.fold(!infoWanted) }
    zoom.onTap = foldInfo
    val (tools, toolsOn) = viewerTools({ dlg.dismiss() }, foldInfo); toolsSync = toolsOn
    // enlarged: the panel steps aside (it comes back as it was when the picture is fitted again)
    zoom.onZoomed = { z -> info.visibility = if (infoWanted && !z) View.VISIBLE else View.GONE }
    val bar = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(px(10), px(8), px(10), px(12))
        listOf(use, shareBtn, delBtn, button(tr(R.string.close)) { dlg.dismiss() }).forEachIndexed { i, v ->
            v.setPadding(px(6), px(6), px(6), px(6)); (v as android.widget.Button).fitOneLine(15f)
            addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, if (i == 0) 1.6f else 1f).apply { if (i > 0) marginStart = px(8) }) }
    }
    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); fitsSystemWindows = true
        addView(pane, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        addView(tools)
        addView(bar)
    }
    dlg.setContentView(root)
    zoom.show(first); sync()
    dlg.setOnDismissListener { closed = true; near.clear() }
    dlg.show()
}
