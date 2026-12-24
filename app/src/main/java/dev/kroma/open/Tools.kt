package dev.kroma.open

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

/* The viewer's tools: what can be done next with the picture on screen. Each one only sets the main screen up (the picture as the
 * start image or as a reference, the mode, the size) and leaves the Generate button to the user; one that no installed model can do is not shown. */

/** The model a start picture goes to: the one on screen when it takes one, else the first installed that does. [mask]: with a painted
 *  mask or an outpainted border (not Klein) */
private fun MainActivity.startModel(mask: Boolean): String? {
    val have = models.installed(chip ?: return null).map { it.id }
    val can = listOf("krea", "anima", "moss") + if (mask) emptyList() else listOf("klein", "klein9")
    fun ok(m: String) = m in can && m in have && (m != "moss" || MossGen.encoderDir(models.root) != null)
    return loraModel.takeIf { ok(it) } ?: can.firstOrNull { ok(it) }
}
/** The model an edit goes to: Mage-Flow (in Krea 2's place) or Klein, the one on screen first */
private fun MainActivity.editModel(): String? {
    val have = models.installed(chip ?: return null).map { it.id }
    fun ok(m: String) = m in have && canEdit(m)
    return loraModel.takeIf { ok(it) } ?: if (MageGen.present(models.root)) "mage" else listOf("klein9", "klein").firstOrNull { ok(it) }
}

/** the picture's own size: what it was made at, when it still has that shape (not one drawn x2 or put back into a larger picture), else its pixels brought to about a megapixel */
internal fun toolSize(w: Int, h: Int, metaW: Int, metaH: Int): Pair<Int, Int> =
    if (metaW > 0 && metaH > 0 && Math.abs(Math.log(w.toDouble() / h * metaH / metaW)) < 0.03) metaW to metaH else fitArea(w, h, 1024.0 * 1024)

/** [f] as the only start picture (or reference) of [model], in the mode [edit], at [size]; the main screen drawn again */
private fun MainActivity.toolSet(f: File, model: String, edit: Boolean, size: Pair<Int, Int>, fit: Boolean = false, prompt: String? = null, addRef: Boolean = false): Boolean {
    val to = if (addRef && editMode(model)) refSlots().firstOrNull { !it.isFile } ?: run { status(tr(R.string.up_to_3_references_remove_one)); return false } else imgStart()
    val ok = runCatching {
        if (to == imgStart()) { refSlots().drop(1).forEach { it.delete() }; imgMask().delete(); Stitch.forget(cacheDir) }
        f.copyTo(to, overwrite = true) }.onFailure { Logs.add("tool: ${it.message}") }.isSuccess
    if (!ok) return false
    val (w, h) = fitArea(size.first, size.second, sizeCap(model))
    val e = prefs.edit().putInt("size_w", w).putInt("size_h", h).remove("lock_r")
    if (!edit) e.putBoolean("img_fit", fit)
    if (canEdit(model)) e.putString("start_mode_$model", if (edit) "edit" else "img2img")
    prompt?.let { e.putString("prompt", it) }
    if (model != loraModel) { e.putString("model", model); Advanced.kind = Advanced.kindOf(model); e.putInt("steps", usualSteps(model)) }
    e.apply(); route(); return true
}

/** The row of tools under the picture. [leave] closes the viewer, [info] folds the information panel. Returns the row and what refreshes it. */
internal fun MainActivity.viewerTools(leave: () -> Unit, info: () -> Unit): Pair<View, () -> Unit> {
    val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(px(6), 0, px(6), 0) }
    val acts = ArrayList<View>()
    fun tool(icon: Int, label: String, needsPicture: Boolean = true, on: () -> Unit) {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; minimumWidth = px(60); setPadding(px(4), px(8), px(4), px(6))       // narrow enough that a seventh tool shows its edge: the row scrolls
            background = ripple(round(Color.TRANSPARENT, 12), 12); isClickable = true; isFocusable = true; contentDescription = label
            addView(ImageView(this@viewerTools).apply { setImageResource(icon); imageTintList = ColorStateList.valueOf(Color.WHITE) }, LinearLayout.LayoutParams(px(24), px(24)))
            addView(TextView(this@viewerTools).apply { text = label; textSize = 11f; setTextColor(Color.argb(210, 255, 255, 255)); setSingleLine(); gravity = Gravity.CENTER; setPadding(0, px(4), 0, 0) })
            setOnClickListener { on() }
        }
        if (needsPicture) acts.add(v)
        line.addView(v)
    }
    // the picture's file, its size and the settings it carries, at the moment of the tap
    fun go(what: String, act: (File, Pair<Int, Int>) -> Unit) {
        val f = lastFile?.takeIf { it.isFile } ?: return; if (running) return
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }; android.graphics.BitmapFactory.decodeFile(f.absolutePath, o)
        if (o.outWidth <= 0) return
        val m = lastMeta?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
        Logs.add("viewer tool: $what"); act(f, toolSize(o.outWidth, o.outHeight, m?.optInt("width") ?: 0, m?.optInt("height") ?: 0))
    }
    fun inpaint(f: File, size: Pair<Int, Int>) { val m = startModel(true) ?: return; leave(); if (toolSet(f, m, false, size)) maskDialog() }

    if (startModel(true) != null) {
        tool(R.drawable.ic_tool_outpaint, tr(R.string.mode_out)) { go("outpaint") { f, size ->
            // the picture is fitted into the new frame and the rest is drawn: only a frame of another shape adds anything
            val m = startModel(true) ?: return@go; val r = size.first.toDouble() / size.second
            val to = RATIOS.indices.filter { Math.abs(Math.log(RATIOS[it].second.toDouble() / RATIOS[it].third / r)) > 0.08 }
            AlertDialog.Builder(this).setTitle(tr(R.string.tool_out_title)).setItems(to.map { RATIOS[it].first }.toTypedArray()) { _, i ->
                leave(); if (toolSet(f, m, false, sizeOf(m, to[i]), fit = true)) status(tr(R.string.tool_ready)) }
                .setNegativeButton(tr(R.string.cancel), null).show().window?.setBackgroundDrawable(round(CARD, 20)) } }
        tool(R.drawable.ic_tool_inpaint, tr(R.string.mode_in)) { go("inpaint", ::inpaint) }
    }
    if (startModel(false) != null) tool(R.drawable.ic_tool_img2img, "img2img") { go("img2img") { f, size ->
        val m = startModel(false) ?: return@go; leave(); if (toolSet(f, m, false, size)) status(tr(R.string.this_picture_is_the_start_image)) } }
    if (editModel() != null || editOffered()) {
        // not on the phone: asked for first (its size, a yes), the tool is there again when it is in
        fun has(): Boolean { if (editModel() != null) return true; if (!running) { leave(); offerEdit { route() } }; return false }
        // one sentence for the edit model: the user's own (magic), or what to add or take out
        fun say(title: Int, wrap: (String) -> String, brush: Boolean = false) = if (!has()) Unit else go(if (brush) "remove" else "edit") { f, size ->
            val et = field(EditText(this).apply { minLines = 2; gravity = Gravity.TOP })
            val b = AlertDialog.Builder(this).setTitle(tr(title)).setView(column(et))
                .setPositiveButton("OK") { _, _ -> val t = et.text.toString().trim(); val m = editModel()
                    if (t.isNotEmpty() && m != null) { leave(); if (toolSet(f, m, true, size, prompt = wrap(t))) status(tr(R.string.tool_ready)) } }
                .setNegativeButton(tr(R.string.cancel), null)
            if (brush && startModel(true) != null) b.setNeutralButton(tr(R.string.tool_brush)) { _, _ -> inpaint(f, size) }
            val d = b.create(); d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); d.show()
            d.window?.setBackgroundDrawable(round(CARD, 20)); et.requestFocus()
            d.getButton(AlertDialog.BUTTON_POSITIVE)?.apply { setTextColor(ACCENT); setTypeface(typeface, Typeface.BOLD) }
        }
        tool(R.drawable.ic_tool_magic, tr(R.string.start_mode_edit)) { say(R.string.tool_what_edit, { it }) }
        tool(R.drawable.ic_tool_add, tr(R.string.tool_add)) { say(R.string.tool_what_add, { "Add this to the picture: $it. Keep everything else unchanged." }) }
        tool(R.drawable.ic_tool_remove, tr(R.string.tool_remove)) { say(R.string.tool_what_remove, { "Remove this from the picture: $it. Keep everything else unchanged." }, brush = true) }
        tool(R.drawable.ic_tool_ref, tr(R.string.tool_ref)) { if (has()) go("reference") { f, size ->
            val m = editModel() ?: return@go; leave(); if (toolSet(f, m, true, size, addRef = true)) status(tr(R.string.this_picture_is_the_reference_now)) } }
    }
    tool(R.drawable.ic_tool_info, tr(R.string.tool_info), needsPicture = false) { info() }
    // centred when everything fits, else scrolled sideways
    val box = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true
        line.gravity = Gravity.CENTER_HORIZONTAL
        addView(line, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
    return box to { val on = lastFile != null && !running; acts.forEach { it.isEnabled = on; it.alpha = if (on) 1f else 0.35f } }
}
