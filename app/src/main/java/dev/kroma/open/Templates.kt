package dev.kroma.open

import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject

/** Pieces of prompt under a name, for every model; which of them are on is kept for each model. Those that are on go before the typed prompt, after the fixed one; [tail] goes after the typed prompt. A prompt that has [word] in it calls the template by itself */
class Template(val id: String, val name: String, val text: String, val tail: String = "", val word: String = "") {
    companion object {
        const val KEY = "templates"
        fun onKey(model: String) = "templates_on_$model"
        fun read(s: String?): List<Template> = runCatching { JSONArray(s ?: "[]").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Template(it.getString("id"), it.getString("name"), it.getString("text"), it.optString("tail"), it.optString("word")) } } }.getOrDefault(emptyList())
        fun write(l: List<Template>): String = JSONArray().also { a -> l.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("text", it.text).apply { if (it.tail.isNotEmpty()) put("tail", it.tail); if (it.word.isNotEmpty()) put("word", it.word) }) } }.toString()
        fun ids(s: String?): Set<String> = s.orEmpty().split(' ').filter { it.isNotEmpty() }.toSet()
        /** a name for a piece saved without one */
        fun named(name: String, text: String) = name.trim().ifEmpty { text.trim().replace('\n', ' ').let { if (it.length > 16) it.take(16).trim() + "…" else it } }
        private val JOINED = setOf(Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HANGUL, Character.UnicodeScript.THAI)
        /** a letter or a digit of a script that puts spaces between words */
        private fun spaced(c: Char) = c.isLetterOrDigit() && Character.UnicodeScript.of(c.code) !in JOINED
        /** [typed] without the keywords of [all] in it, and the ids of the templates they call. A keyword is found in either case, not inside a longer word, the longest first */
        fun called(all: List<Template>, typed: String): Pair<String, Set<String>> {
            var s = typed; val ids = HashSet<String>()
            for ((w, l) in all.filter { it.word.isNotEmpty() }.groupBy { it.word.lowercase() }.entries.sortedByDescending { it.key.length }) {
                var at = s.indexOf(w, 0, true)
                while (at >= 0) { val a = s.getOrNull(at - 1); val z = s.getOrNull(at + w.length)
                    if (a == '_' || z == '_' || (a != null && spaced(a) && spaced(w.first())) || (z != null && spaced(z) && spaced(w.last()))) { at = s.indexOf(w, at + 1, true); continue }
                    ids += l.map { it.id }; val left = s.substring(0, at).trimEnd(' '); var right = s.substring(at + w.length).trimStart(' ')
                    if (left.isEmpty() || left.last() in ",，\n") right = right.trimStart(' ', ',', '，')
                    val gap = left.isNotEmpty() && right.isNotEmpty() && left.last() != '\n' && right.first() !in ",，.\n" && (a == ' ' || z == ' ' || left.last() == ',')
                    s = left + (if (gap) " " else "") + right; at = s.indexOf(w, left.length, true) }
            }
            return s to ids
        }
        /** [typed] between [head] and [tail]; no comma after a sentence's end, before [typed] only where [sentences] */
        fun around(head: String, typed: String, tail: String, sentences: Boolean = false): String {
            fun stop(s: String) = s.last() in ".!?。！？"
            if (typed.isBlank()) return if (head.isEmpty() && tail.isEmpty()) typed else join(listOf(head, tail))
            val a = if (head.isEmpty()) typed else if (sentences && stop(head)) "$head $typed" else "$head, $typed"
            if (tail.isEmpty()) return a
            val b = a.trimEnd().trimEnd(',').trimEnd(); return if (b.isEmpty()) tail else if (stop(b)) "$b $tail" else "$b, $tail"
        }
        /** pieces of prompt as one, in their order */
        fun join(l: List<String>) = l.map { it.trim().trimEnd(',').trim() }.filter { it.isNotEmpty() }.joinToString(", ")
    }
}

internal fun MainActivity.templates() = Template.read(prefs.getString(Template.KEY, null))
/** the templates that are on for [model], and those [called] */
internal fun MainActivity.templatesOn(model: String, called: Set<String> = emptySet()): List<Template> { val on = Template.ids(prefs.getString(Template.onKey(model), null)) + called; return if (on.isEmpty()) emptyList() else templates().filter { it.id in on } }
internal fun MainActivity.templatesOff(model: String) = prefs.edit().remove(Template.onKey(model)).apply()

/** the templates as a row of names, those that are on in the accent; a tap switches one, held it is changed or deleted. Gone while there are none. The second: draws it anew */
internal fun MainActivity.templateRow(moved: () -> Unit): Pair<View, () -> Unit> {
    val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val row = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(line) }
    lateinit var draw: () -> Unit
    fun chip(s: String, on: Boolean) = text(s, 14f).apply { gravity = Gravity.CENTER; minHeight = px(40); setPadding(px(14), px(8), px(14), px(8)); setSingleLine(); maxWidth = px(220); ellipsize = android.text.TextUtils.TruncateAt.END
        background = ripple(round(FIELD, 12).apply { if (on) setStroke(px(1) + 1, ACCENT) }, 12); setTextColor(if (on) ACCENT else INK) }
    draw = {
        val model = loraModel; val all = templates(); val on = Template.ids(prefs.getString(Template.onKey(model), null)); line.removeAllViews()
        fun put(v: View) = line.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = px(6) })
        for (t in all) put(chip(t.name, t.id in on).apply { isSelected = t.id in on
            setOnClickListener { val now = Template.ids(prefs.getString(Template.onKey(model), null)); prefs.edit().putString(Template.onKey(model), (if (t.id in now) now - t.id else now + t.id).joinToString(" ")).apply(); draw(); moved() }
            setOnLongClickListener { templateEdit(t) { draw(); moved() }; true } })
        if (all.isNotEmpty()) put(chip("+", false).apply { contentDescription = tr(R.string.tpl_add); setOnClickListener { templateEdit(null) { draw(); moved() } } })
        row.visibility = if (all.isEmpty() || fixedPromptOff(model)) View.GONE else View.VISIBLE
    }
    draw(); return row to draw
}

/** a template made, or [t] changed or deleted */
internal fun MainActivity.templateEdit(t: Template?, done: () -> Unit) {
    val name = EditText(this).apply { hint = tr(R.string.name); setSingleLine(); setText(t?.name.orEmpty()) }
    val body = EditText(this).apply { hint = tr(R.string.tpl_text); minLines = 3; maxLines = 8; gravity = Gravity.TOP; setText(t?.text.orEmpty()) }
    val end = EditText(this).apply { hint = tr(R.string.tpl_tail); minLines = 2; maxLines = 8; gravity = Gravity.TOP; setText(t?.tail.orEmpty()) }
    // the keyword is folded away until it is asked for
    val word = EditText(this).apply { hint = tr(R.string.tpl_word); setSingleLine(); setText(t?.word.orEmpty()) }
    val inside = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(field(word)); addView(note(tr(R.string.tpl_word_about), 12f).apply { setPadding(px(6), px(6), px(6), 0) }) }
    val fold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val head = note(tr(R.string.tpl_word), 14f).apply { gravity = Gravity.CENTER_VERTICAL; minHeight = px(44); setPadding(px(6), px(8), px(10), px(8)) }
    fun open(o: Boolean) { inside.visibility = if (o) View.VISIBLE else View.GONE; head.foldArrow(MUTED, o) }
    head.setOnClickListener { open(inside.visibility != View.VISIBLE) }; fold.addView(head); fold.addView(inside); open(t?.word.orEmpty().isNotEmpty())
    fun keep(l: List<Template>) { prefs.edit().putString(Template.KEY, Template.write(l)).apply(); done() }
    val b = AlertDialog.Builder(this).setTitle(tr(if (t == null) R.string.tpl_add else R.string.tpl_change)).setView(column(field(name), field(body), field(end), fold))
        .setPositiveButton("OK") { _, _ -> val s = body.text.toString().trim(); val e = end.text.toString().trim(); val w = word.text.toString().trim(); if (s.isNotEmpty() || e.isNotEmpty()) { val n = Template.named(name.text.toString(), s.ifEmpty { e }); val all = templates()
            if (t != null) keep(all.map { if (it.id == t.id) Template(t.id, n, s, e, w) else it })
            else { val x = Template(java.lang.Long.toString(System.currentTimeMillis(), 36), n, s, e, w); val k = Template.onKey(loraModel); prefs.edit().putString(k, (Template.ids(prefs.getString(k, null)) + x.id).joinToString(" ")).apply(); keep(all + x) } } }     // a new one is on at once
        .setNegativeButton(tr(R.string.cancel), null)
    if (t != null) b.setNeutralButton(tr(R.string.delete)) { _, _ -> keep(templates().filter { it.id != t.id }) }
    b.show().window?.setBackgroundDrawable(round(CARD, 20))
}
