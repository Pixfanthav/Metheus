package dev.kroma.open

import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import dev.kroma.open.MainActivity.Companion.PICK_MOSS_REF
import java.io.File
import kotlin.concurrent.thread

/** MOSS-Image's character reference (SnapRef): its picture, what of it is kept, and how strongly it is followed. Apart from the start image, which can be used with it */
internal fun MainActivity.refPic() = File(cacheDir, if (apiTask != null) "moss_ref.api_none" else "moss_ref.img")
internal fun MainActivity.refPaint() = File(cacheDir, if (apiTask != null) "moss_ref_mask.api_none" else "moss_ref_mask.png")
internal fun MainActivity.refStrength() = prefs.getInt("ref_strength", 100)

/** the reference's part of the main screen */
internal fun MainActivity.refBox(): View = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    fun add(v: View) = addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (childCount > 0) topMargin = px(8) })
    val f = refPic(); val have = f.isFile
    add(button(tr(if (have) R.string.moss_ref_change else R.string.moss_ref_add)) {
        if (running) return@button
        if (!SnapRef.present(models.root)) refAskFiles() else offerFiles("MOSS-Image", mossEncoder()) { pickPictures(1, PICK_MOSS_REF) } })
    if (have) {
        thumbOf(f, px(200))?.let { b -> add(ImageView(this@refBox).apply { setImageBitmap(b); adjustViewBounds = true; maxHeight = px(200); scaleType = ImageView.ScaleType.FIT_START }) }
        add(row(button(tr(if (refPaint().isFile) R.string.moss_ref_painted else R.string.moss_ref_whole)) { if (!running) maskDialog(refPic(), refPaint(), R.string.moss_ref_paint_hint) },
            button(tr(R.string.moss_ref_remove)) { if (!running) { refPic().delete(); refPaint().delete(); SnapRef.forget(models.root); Logs.add("reference removed"); route() } }))
        val steps = listOf(50, 75, 100, 125, 150)
        add(dropdown(tr(R.string.moss_ref_strength), steps.map { strengthOf(it) }, steps.indexOf(refStrength()).coerceAtLeast(0)) { if (!running) prefs.edit().putInt("ref_strength", steps[it]).apply() }.first)
    }
}

/** the picture encoder a reference is read with, when neither MOSS-Image nor Klein has one here (MOSS-Image's first downloads came without it) */
private fun MainActivity.mossEncoder(): List<Models.Item> =
    if (MossGen.encoderDir(models.root) != null) emptyList() else chip?.let { c -> models.missing(models.allFilesOf("moss", c).filter { it.path.startsWith("moss_bundle/vae/") }) }.orEmpty()

/** the adapter is fetched the first time a reference is asked for: what it is and its size first */
private fun MainActivity.refAskFiles() {
    val enc = ((mossEncoder().sumOf { it.size } + 999_999) / 1_000_000).toInt()
    AlertDialog.Builder(this).setTitle(tr(R.string.moss_ref_storage)).setMessage(tr(R.string.moss_ref_about, SnapRef.MB) + if (enc > 0) "\n\n+ MOSS-Image VAE encoder: $enc MB" else "")
        .setPositiveButton(tr(R.string.download, "${SnapRef.MB + enc} MB")) { _, _ -> refDownload() }.setNegativeButton(tr(R.string.cancel), null).show()
}

/** the adapter from its makers' repository, checked and turned into the engine's files; Pause and Cancel as for a LoRA ([DlCtl]) */
internal fun MainActivity.refDownload() {
    if (DlCtl.state == DlCtl.RUNNING) return
    val dir = SnapRef.dir(models.root).apply { mkdirs() }; val src = File(dir, SnapRef.FILE)
    DlCtl.begin(File(dir, SnapRef.FILE + ".part")) { refDownload() }; showDownloadRow()
    thread {
        try {
            // the file, and beside it what is made of it (about as large)
            val need = (2L * SnapRef.MB + 100) shl 20
            if (!src.isFile && models.freeBytes() + File(dir, SnapRef.FILE + ".part").length() < need) error(tr(R.string.moss_ref_no_room, gb(need), gb(models.freeBytes())))
            try {
                mossEncoder().let { enc -> if (enc.isNotEmpty()) models.download(enc, { DlCtl.stop }) { got, total, _ -> status(tr(R.string.lora_downloading, got shr 20, total shr 20)) } }
                if (!src.isFile) LoraBrowse.download(LoraBrowse.Hit(SnapRef.NAME, "ArcAnima", 0, SnapRef.MB, SnapRef.FILE, SnapRef.URL, "https://huggingface.co/${SnapRef.REPO}", SnapRef.REPO),
                    src, { DlCtl.stop }, resume = true) { got, total -> status(tr(R.string.lora_downloading, got shr 20, maxOf(total, SnapRef.MB.toLong() shl 20) shr 20)) }
            } catch (e: Throwable) { DlCtl.end(DlCtl.stop); showDownloadRow(); throw e }
            DlCtl.end(false); showDownloadRow()
            status(tr(R.string.moss_ref_converting, 0))
            val md = java.security.MessageDigest.getInstance("SHA-256"); src.inputStream().use { i -> val b = ByteArray(1 shl 20); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
            if (md.digest().joinToString("") { "%02x".format(it) } != SnapRef.SHA) { src.delete(); error(tr(R.string.moss_ref_damaged)) }
            val t0 = System.currentTimeMillis()
            LoraImport.progress = { p -> status(tr(R.string.moss_ref_converting, (p * 100).toInt())) }
            LoraImport.convertSnapRef(src, dir); src.delete()
            Logs.add("snapref: files ready · ${(System.currentTimeMillis() - t0) / 1000.0}s"); status(tr(R.string.moss_ref_ready))
        } catch (e: Throwable) {
            val note = DlCtl.takeNote()
            if (note == null) Logs.add("snapref: ${e.message}")
            status(if (note != null) tr(note) else tr(R.string.failed) + (e.message ?: e.javaClass.simpleName))
        } finally { LoraImport.progress = null }
    }
}

/** the reference as the model reads it, or null when there is none (or its files are not here) */
internal fun MainActivity.refReady(root: File): SnapRef.Pic? {
    val f = refPic().takeIf { it.isFile } ?: return null
    if (!SnapRef.present(root)) { Logs.add("reference: its files are not here, drawn without it"); return null }
    val b = thumbOf(f, 1024) ?: error("the reference picture could not be opened")       // at least 1024 high, or the picture's own size
    val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    val paint = refPaint().takeIf { it.isFile }?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }?.let { m ->
        val s = android.graphics.Bitmap.createScaledBitmap(m, b.width, b.height, true)
        IntArray(px.size).also { a -> s.getPixels(a, 0, b.width, 0, 0, b.width, b.height); for (i in a.indices) a[i] = android.graphics.Color.red(a[i]) } }
    return SnapRef.prepare(px, b.width, b.height, paint)
}
