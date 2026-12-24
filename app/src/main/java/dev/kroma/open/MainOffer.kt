package dev.kroma.open

import android.app.AlertDialog
import java.io.File
import kotlin.concurrent.thread

/* MainActivity: a tool whose files are not on the phone says how large they are and fetches them, instead of being hidden or only
 * naming a place in the settings. The download is the model list's own (Models.download), with the row's Pause and Cancel (DlCtl). */

/** Asks for the files of [what] ([items] of them are looked at: only the missing ones are counted and fetched); [ready] runs once they are in. [other]: a second way to go on, by its label */
internal fun MainActivity.offerFiles(what: String, items: List<Models.Item>, other: Pair<String, () -> Unit>? = null, ready: () -> Unit) {
    if (running || DlCtl.state == DlCtl.RUNNING) return
    val need = models.missing(items).sumOf { it.size }
    if (need == 0L) { ready(); return }
    val b = AlertDialog.Builder(this).setTitle(what)
        .setMessage(tr(R.string.need_files, what, gb(need)) + if (models.onWifi()) "" else "\n" + tr(R.string.not_on_wi_fi))
        .setPositiveButton(tr(R.string.download, gb(need))) { _, _ -> fetchFiles(what, items, models.missing(items), ready) }
        .setNegativeButton(tr(R.string.cancel), null)
    other?.let { (label, on) -> b.setNeutralButton(label) { _, _ -> on() } }
    b.show().window?.setBackgroundDrawable(round(CARD, 20))
}

/** [mine]: what was missing when the user said yes. Cancel takes those away again, also the ones already whole; Pause keeps them */
private fun MainActivity.fetchFiles(what: String, items: List<Models.Item>, mine: List<Models.Item>, ready: () -> Unit) {
    if (running || DlCtl.state == DlCtl.RUNNING) return
    val todo = models.missing(items); if (todo.isEmpty()) { ready(); return }
    val need = todo.sumOf { it.size - File(models.root, it.path + ".part").length().coerceAtMost(it.size) }
    if (need > models.freeBytes() - Custom.SPARE) { status(tr(R.string.not_enough_storage_to_download, gb(need), gb(models.freeBytes()))); return }
    DlCtl.begin(File(models.root, todo[0].path + ".part")) { fetchFiles(what, items, mine, ready) }
    DlCtl.more = mine.flatMap { listOf(File(models.root, it.path), File(models.root, it.path + ".part")) }
    showDownloadRow(); GenService.start(this); Logs.add("fetching $what: ${todo.size} files, ${gb(need)}")
    thread {
        var end: String? = null
        try {
            var shown = 0L
            models.download(items, { DlCtl.stop }) { done, total, _ -> val now = System.currentTimeMillis()
                if (now - shown > 500) { shown = now; val line = "$what  ·  ${gb(done)} / ${gb(total)}"; status(line); GenService.update(this, line, (done * 100 / total.coerceAtLeast(1)).toInt(), 100) } }
            DlCtl.end(false); end = tr(R.string.models_are_ready); Logs.add("fetched $what")
            runOnUiThread { ready() }
        } catch (e: Throwable) {
            val stopped = DlCtl.stop; DlCtl.end(stopped); val note = if (stopped) DlCtl.takeNote() else null
            if (note == null) Logs.add("fetching $what: ${e.message}")
            status(if (note != null) tr(note) else tr(R.string.failed) + (e.message ?: e.javaClass.simpleName))
        } finally { showDownloadRow(); GenService.stop(this, end) }
    }
}

/** an option of the model list (translation, the upscaler) not on the phone: asked for and fetched. False when the server has no such pack for this chip */
internal fun MainActivity.offerPack(id: String, ready: () -> Unit): Boolean {
    val c = chip ?: return false; val p = models.offered().firstOrNull { it.id == id } ?: return false
    offerFiles(p.name, models.filesOf(id, c)) { models.chosen = models.chosen + id; ready() }
    return true
}

/** whether the edit model could be fetched here: the server has its files for this chip */
internal fun MainActivity.editOffered() = !MageGen.present(models.root) && models.hasEdit("krea") && models.offered().any { it.id == "krea" }

/** Mage-Flow and what it reads with (Krea 2's text encoder, without Krea 2's own image model when that is not here): asked for and fetched */
internal fun MainActivity.offerEdit(ready: () -> Unit) {
    val c = chip ?: return; val own = "krea" in models.chosen
    if (!own) {     // nobody chose a format for it yet: the small ones
        if ("i8" in models.formats("krea")) models.setFmt("krea", "i8"); if ("q8" in models.teFormats("krea")) models.setTeFmt("krea", "q8")
        models.applyFormats(setOf("krea")) }
    val items = (models.baseFiles(c) + models.allFilesOf("krea", c).filter { !models.isBase(it) } + models.editFiles("krea")).distinctBy { it.path }
    offerFiles("Mage-Flow", items) { models.setEdit("krea", true)
        if (!own) { models.noBase = models.noBase + "krea"; models.chosen = models.chosen + "krea" }
        ready() }
}
