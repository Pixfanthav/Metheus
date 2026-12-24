package dev.kroma.open

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * Undo / redo for a text box. Typing in a burst (changes under a second apart, a few characters each) is one step; a paste, a
 * translation or settings taken from a picture (the text replaced from code) is a step of its own. Keeps the last [cap] steps.
 */
class TextHistory(private val et: EditText, private val cap: Int = 100, private val onChange: () -> Unit = {}) : TextWatcher {
    private class St(val text: String, val sel: Int)
    private val list = ArrayList<St>().apply { add(St(et.text.toString(), et.selectionEnd.coerceAtLeast(0))) }
    private var at = 0
    private var applying = false
    private var lastAt = 0L
    private var typing = false      // the step on top is a burst of typing (a pasted or replaced text is not added to)
    private var span = 0            // characters replaced or added by the change going on

    val canUndo get() = at > 0
    val canRedo get() = at < list.size - 1

    init { et.addTextChangedListener(this) }

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { span = maxOf(before, count) }
    override fun afterTextChanged(e: Editable?) {
        if (applying) return
        val now = e?.toString() ?: ""; if (now == list[at].text) return
        val t = System.currentTimeMillis(); val small = span <= 3
        while (list.size > at + 1) list.removeAt(list.size - 1)       // a new edit drops what could be redone
        val st = St(now, et.selectionEnd.coerceAtLeast(0))
        if (small && typing && t - lastAt < 1000) list[at] = st       // the same burst of typing
        else { list += st; at++; if (list.size > cap) { list.removeAt(0); at-- } }
        lastAt = t; typing = small; onChange()
    }

    private fun show(i: Int) {
        at = i; applying = true
        try { val s = list[i]; et.setText(s.text); et.setSelection(s.sel.coerceIn(0, s.text.length)) } finally { applying = false }
        lastAt = 0L; typing = false; onChange()
    }
    fun undo() { if (canUndo) show(at - 1) }
    fun redo() { if (canRedo) show(at + 1) }
}
