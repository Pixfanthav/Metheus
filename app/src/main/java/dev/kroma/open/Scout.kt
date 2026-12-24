package dev.kroma.open

import android.app.AlertDialog
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * A look at a few seeds before a whole picture is made: each runs only its first steps, at the picture's own size and step
 * count (another size or count would be another noise and another composition), and the denoised estimate after them is shown
 * through the live preview's cheap latent-to-RGB product, no VAE. The seed picked is then drawn from the start to the end.
 */
class Scout(val job: MainActivity.Job, val steps: Int) {
    class Look(val seed: Long, val bmp: Bitmap)
    val got = ArrayList<Look>()
    @Volatile var seen = 0
    @Volatile var last: Bitmap? = null
    /** this seed has run its steps: the run was told to leave its loop, which is not the user's stop */
    @Volatile var cut = false
    /** the user pressed Stop */
    @Volatile var quit = false

    companion object {
        const val COUNT = 4
        /** how many of a picture's steps are enough to see its composition: 3 of 8, 3 of 10, 1 of 4, never more than 8 */
        fun stepsOf(steps: Int) = (steps * 3 / 8).coerceIn(1, 8)
    }
}

/** a live preview on the screen (and in the graph); a scouting run ends the seed here once its steps are done */
internal fun MainActivity.showPreview(b: Bitmap) {
    runOnUiThread { img.setImageBitmap(b) }; graphView?.picture = b
    scout?.let { s -> s.last = b; if (++s.seen >= s.steps && !stopRequested) { s.cut = true; stopRequested = true } }
}

/** between two seeds of a scouting run (the generator's thread): the one just cut is kept, the stop taken back unless it was the user's */
internal fun MainActivity.scoutTake() {
    val s = scout ?: return
    val b = s.last
    if (s.cut && b != null) {
        // the finished pictures' filter, on the estimate too: these stay on the screen
        val texts = listOfNotNull(s.job.prompt, trText)
        val youth = texts.any { Safety.youth(it) }
        val flagged = !(showsAdult() && !youth) && Safety.nsfw(models.root, b) >= Safety.THRESHOLD
        if (!(flagged && youth)) s.got.add(Scout.Look(lastSeed ?: 0L, small(if (flagged) Safety.blur(b) else b)))
        Logs.add("composition ${s.got.size}: seed $lastSeed, ${s.seen} of ${s.job.steps} steps${if (flagged) " (flagged)" else ""}")
        if (!s.quit) stopRequested = false
    }
    s.seen = 0; s.last = null; s.cut = false
}

/** the estimate comes stretched to the picture's size, 16 MB at 2048 x 2048: half the screen's width needs far less */
private fun small(b: Bitmap): Bitmap {
    val k = 640f / maxOf(b.width, b.height); if (k >= 1f) return b
    return Bitmap.createScaledBitmap(b, maxOf(1, (b.width * k).toInt()), maxOf(1, (b.height * k).toInt()), true)
}

internal fun MainActivity.startScout(job: MainActivity.Job) {
    if (running) return
    // a start picture sets the composition itself
    if (job.model != "zimage" && imgStart().isFile) { status(tr(R.string.scout_start)); return }
    if (job.steps < 2) { status(tr(R.string.scout_few_steps)); return }
    val first = job.seed ?: (System.nanoTime() and 0x7FFFFFFFFFFFL)
    val rnd = java.util.Random(first)
    val seeds = List(Scout.COUNT) { if (job.seed != null) job.seed + it else if (it == 0) first else rnd.nextLong() and 0x7FFFFFFFFFFFL }
    val s = Scout(job, Scout.stepsOf(job.steps)); scout = s
    generate(seeds.map { job.copy(seed = it) })
    if (!running) scout = null          // refused before it began
}

/** the end of a scouting run (main thread): the last picture back on the screen, the seeds to pick from */
internal fun MainActivity.scoutDone(s: Scout) {
    img.setImageBitmap(lastBitmap); buttons()
    if (s.got.isEmpty() || isFinishing || isDestroyed) return
    status("")
    var dlg: AlertDialog? = null
    val box = column(text(tr(R.string.scout_pick), 17f, true), note(tr(R.string.scout_note)))
    s.got.chunked(2).forEach { pair ->
        box.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            for (i in 0..1) {
                val l = pair.getOrNull(i)
                val v: View = if (l == null) View(context) else ImageView(context).apply {
                    adjustViewBounds = true; setImageBitmap(l.bmp); contentDescription = "${tr(R.string.seed)} ${l.seed}"
                    setOnClickListener { if (!running) { dlg?.dismiss(); Logs.add("composition picked: seed ${l.seed}"); generate(listOf(s.job.copy(seed = l.seed))) } }
                }
                addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = px(8) })
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(8) })
    }
    dlg = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(box) })
        .setPositiveButton(tr(R.string.scout_more)) { _, _ -> startScout(s.job.copy(seed = s.job.seed?.plus(Scout.COUNT))) }
        .setNegativeButton(tr(R.string.cancel), null).show()
    dlg.window?.setBackgroundDrawable(round(CARD, 20))
}
