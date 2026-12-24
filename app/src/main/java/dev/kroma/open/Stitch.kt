package dev.kroma.open

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Part of a picture redrawn and put back: the start picture cut with the frame (CropDialog) remembers the picture it was cut
 * from and where, and the finished picture is scaled back into that place, its inner edges faded into the original. Outside
 * the frame the original's pixels stay as they were.
 *
 * Kept in the cache beside the start picture: stitch_src.img (the original) and stitch.json (the frame in its pixels, and the
 * length and time of the start picture it belongs to). A start picture changed any other way (picked again, "use as start",
 * the graph) no longer matches, and nothing is put back.
 */
object Stitch {
    private const val MAX_SIDE = 4096          // a larger original is read and put together at this size
    data class At(val l: Int, val t: Int, val w: Int, val h: Int)

    private fun src(cache: File) = File(cache, "stitch_src.img")
    private fun meta(cache: File) = File(cache, "stitch.json")

    fun forget(cache: File) { src(cache).delete(); meta(cache).delete() }

    /** the frame in the original, when [start] is still the picture cut from it */
    fun at(cache: File, start: File): At? = runCatching {
        if (!start.isFile || !src(cache).isFile) return null
        val j = org.json.JSONObject(meta(cache).readText())
        if (j.getLong("len") != start.length() || j.getLong("mod") != start.lastModified()) return null
        At(j.getInt("l"), j.getInt("t"), j.getInt("w"), j.getInt("h"))
    }.getOrNull()

    /**
     * Before [start] is overwritten with a cut: the original kept (or, when [start] is already a cut of one, the original it
     * came from), and the cut's place in it. [l], [t], [w], [h] are in [start]'s own pixels ([fw] x [fh]).
     */
    fun begin(cache: File, start: File, fw: Int, fh: Int, l: Int, t: Int, w: Int, h: Int): At? = runCatching {
        val old = at(cache, start)
        if (old != null) {
            val kx = old.w.toFloat() / fw; val ky = old.h.toFloat() / fh
            At(old.l + Math.round(l * kx), old.t + Math.round(t * ky), maxOf(1, Math.round(w * kx)), maxOf(1, Math.round(h * ky)))
        } else {
            start.copyTo(src(cache), overwrite = true)
            At(l, t, w, h)
        }
    }.getOrNull()

    /** after the cut is written: it is the start picture the frame belongs to */
    fun commit(cache: File, start: File, a: At) {
        meta(cache).writeText(org.json.JSONObject().put("l", a.l).put("t", a.t).put("w", a.w).put("h", a.h)
            .put("len", start.length()).put("mod", start.lastModified()).toString())
    }

    /**
     * [out] put back into the original. [fit]: the start picture was fitted inside [out] (outpaint), so only that middle part
     * is its place; else it covered [out], whose whole is the middle of the frame. Null when there is nothing to put back.
     */
    fun onto(cache: File, start: File, out: Bitmap, fit: Boolean, log: (String) -> Unit): Bitmap? = runCatching {
        val a = at(cache, start) ?: return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(src(cache).absolutePath, o)
        if (o.outWidth <= 0) return null
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / s > MAX_SIDE) s *= 2
        val base = BitmapFactory.decodeFile(src(cache).absolutePath, BitmapFactory.Options().apply { inSampleSize = s; inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888 })
            ?: return null
        val k = base.width.toFloat() / o.outWidth
        // the frame in the original as read
        var fl = a.l * k; var ft = a.t * k; var fw = a.w * k; var fh = a.h * k
        // the part of [out] that stands for the frame, and the part of the frame that [out] stands for
        var sl = 0f; var st = 0f; var sw = out.width.toFloat(); var sh = out.height.toFloat()
        if (fit) {
            val z = minOf(out.width / fw, out.height / fh)
            sw = fw * z; sh = fh * z; sl = (out.width - sw) / 2; st = (out.height - sh) / 2
        } else {
            val z = maxOf(out.width / fw, out.height / fh)
            val cw = out.width / z; val ch = out.height / z
            fl += (fw - cw) / 2; ft += (fh - ch) / 2; fw = cw; fh = ch
        }
        val L = Math.round(fl).coerceIn(0, base.width - 1); val T = Math.round(ft).coerceIn(0, base.height - 1)
        val W = Math.round(fw).coerceIn(1, base.width - L); val H = Math.round(fh).coerceIn(1, base.height - T)
        val part0 = Bitmap.createBitmap(out, Math.round(sl).coerceIn(0, out.width - 1), Math.round(st).coerceIn(0, out.height - 1),
            Math.round(sw).coerceIn(1, out.width - Math.round(sl).coerceIn(0, out.width - 1)), Math.round(sh).coerceIn(1, out.height - Math.round(st).coerceIn(0, out.height - 1)))
        val part = scale(part0, W, H).also { if (it !== part0 && part0 !== out) part0.recycle() }
        // the inner edges faded over a few percent of the frame; an edge on the original's border is not faded
        val f = (minOf(W, H) * 0.06f).coerceIn(4f, 48f)
        val inL = L > 0; val inT = T > 0; val inR = L + W < base.width; val inB = T + H < base.height
        val g = IntArray(W * H); part.getPixels(g, 0, W, 0, 0, W, H)
        val b = IntArray(W * H); base.getPixels(b, 0, W, L, T, W, H)
        for (y in 0 until H) for (x in 0 until W) {
            var d = Float.MAX_VALUE
            if (inL) d = minOf(d, x + 0.5f); if (inR) d = minOf(d, W - x - 0.5f)
            if (inT) d = minOf(d, y + 0.5f); if (inB) d = minOf(d, H - y - 0.5f)
            val i = y * W + x
            if (d >= f) { b[i] = g[i]; continue }
            val u = d / f; val a1 = u * u * (3 - 2 * u)
            val p = b[i]; val q = g[i]
            fun mix(sh: Int) = Math.round(((p shr sh) and 255) * (1 - a1) + ((q shr sh) and 255) * a1)
            b[i] = (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }
        base.setPixels(b, 0, W, L, T, W, H)
        if (part !== out) part.recycle()
        log("stitch: ${out.width}x${out.height} into ${base.width}x${base.height} at $L,$T ${W}x$H, fade ${f.toInt()}px" + if (s > 1) ", original read at 1/$s" else "")
        base
    }.onFailure { log("stitch: ${it.message}") }.getOrNull()

    /** [b] to [w] x [h]; a large shrink in halves first, so it is not just every n-th pixel */
    private fun scale(b: Bitmap, w: Int, h: Int): Bitmap {
        if (b.width == w && b.height == h) return b
        var c = b
        while (c.width / 2 >= w && c.height / 2 >= h) { val n = Bitmap.createScaledBitmap(c, c.width / 2, c.height / 2, true); if (c !== b) c.recycle(); c = n }
        val r = Bitmap.createScaledBitmap(c, w, h, true); if (c !== b && c !== r) c.recycle(); return r
    }
}
