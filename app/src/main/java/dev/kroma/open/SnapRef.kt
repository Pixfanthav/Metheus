package dev.kroma.open

import android.graphics.Bitmap
import java.io.File
import java.security.MessageDigest

/**
 * SnapRef Moss v4 (0ppxnhximxr / ArcAnima, Apache 2.0): a picture of a character that MOSS-Image reads once and draws again in a new scene.
 *
 * The files (moss_bundle/snapref) are made on the phone from the release's one file, fetched from its makers when the reference is first
 * asked for: read/ (the LoRA for reading the picture), role.f32, snapref_draw.bin (LoraImport.convertSnapRef). The picture as read
 * (every layer's keys and values, 0.3 to 1 GB) stays in ref.kv beside them, so the next pictures with the same reference, model and
 * LoRAs start at once; the prompt, seed, size and strength do not matter to it.
 */
object SnapRef {
    const val REPO = "0ppxnhximxr/SnapRef-Moss-v4"
    const val FILE = "snapref_moss_v4_fp8.safetensors"
    const val URL = "https://huggingface.co/$REPO/resolve/6f274820fce56ba6ab8cf9bc03b631057bd6de9f/$FILE"
    const val SHA = "b8ab715273184e04524ac20be11fde44883d8a54acb3a330a5953fae3584eae9"
    const val MB = 706; const val NAME = "SnapRef Moss v4"

    fun dir(root: File) = File(root, "moss_bundle/snapref")
    fun draw(root: File) = File(dir(root), "snapref_draw.bin")
    private fun kv(root: File) = File(dir(root), "ref.kv")
    private fun key(root: File) = File(dir(root), "ref.key")
    /** the drawing file is written last: with it, all of them are there */
    fun present(root: File) = draw(root).isFile && File(dir(root), "role.f32").isFile && File(dir(root), "read/info.json").isFile
    /** the picture read last, gone with its picture */
    fun forget(root: File) { key(root).delete(); kv(root).delete(); File(dir(root), "ref.kv.part").delete() }

    // ---------------------------------------------------------------- the picture, as the adapter's training prepared it (its core/imaging.py)
    const val MAX_PIXELS = 524_288          // 2,048 tokens of 16 x 16
    /** the size a [w] x [h] picture is read at: its shape kept, never enlarged, both sides multiples of 16 */
    fun sizeFor(w: Int, h: Int): Pair<Int, Int> {
        val s = minOf(1.0, Math.sqrt(MAX_PIXELS.toDouble() / (w.toDouble() * h)))
        return maxOf(16, (w * s).toInt() / 16 * 16) to maxOf(16, (h * s).toInt() / 16 * 16)
    }
    /** [px] opaque pixels [w] x [h] (multiples of 16); [keep] the 16 x 16 tokens that hold the character, all of them when nothing says otherwise */
    class Pic(val px: IntArray, val w: Int, val h: Int, val keep: IntArray) { val rh get() = h / 16; val rw get() = w / 16 }

    /** [argb] [w] x [h], its transparency put on white; what is transparent, or not in [paint] (0..255 a pixel, the painted character), is
     *  still seen while the picture is read but not kept */
    fun prepare(argb: IntArray, w: Int, h: Int, paint: IntArray? = null): Pic {
        val (rw, rh) = sizeFor(w, h); val s = maxOf(rw.toDouble() / w, rh.toDouble() / h)
        val nw = maxOf(rw, Math.ceil(w * s).toInt()); val nh = maxOf(rh, Math.ceil(h * s).toInt())
        // the fourth channel carries the mask through the same resize and cut
        val on = IntArray(w * h) { i -> val p = argb[i]; val a = p ushr 24
            fun c(sh: Int) = if (a == 255) (p shr sh) and 255 else (((p shr sh) and 255) * a + 255 * (255 - a) + 127) / 255
            (minOf(a, paint?.get(i) ?: 255) shl 24) or (c(16) shl 16) or (c(8) shl 8) or c(0) }
        val masked = on.any { (it ushr 24) < 250 }
        val big = resize(on, w, h, nw, nh); val x0 = (nw - rw) / 2; val y0 = (nh - rh) / 2
        val cut = IntArray(rw * rh) { i -> big[(y0 + i / rw) * nw + x0 + i % rw] }
        val tw = rw / 16; val sum = LongArray(tw * (rh / 16)); for (i in cut.indices) sum[i / rw / 16 * tw + i % rw / 16] += (cut[i] ushr 24).toLong()
        val all = IntArray(sum.size) { it }
        val keep = if (!masked) all else all.filter { sum[it] * 2 >= 255L * 256 }.ifEmpty { all.filter { sum[it] > 0 } }.ifEmpty { all.toList() }.toIntArray()
        for (i in cut.indices) cut[i] = cut[i] or (0xFF shl 24)
        return Pic(cut, rw, rh, keep)
    }
    /** Pillow's LANCZOS on four 8-bit channels, one direction after the other */
    private fun resize(src: IntArray, w: Int, h: Int, nw: Int, nh: Int): IntArray {
        fun sinc(x: Double) = if (x == 0.0) 1.0 else Math.sin(Math.PI * x) / (Math.PI * x)
        fun line(inN: Int, outN: Int): Array<Pair<Int, DoubleArray>> { val sc = inN.toDouble() / outN; val fs = maxOf(sc, 1.0); val sup = 3 * fs
            return Array(outN) { x -> val c = (x + 0.5) * sc; val lo = maxOf((c - sup + 0.5).toInt(), 0); val hi = minOf((c + sup + 0.5).toInt(), inN)
                val k = DoubleArray(hi - lo) { val d = (it + lo - c + 0.5) / fs; if (d > -3 && d < 3) sinc(d) * sinc(d / 3) else 0.0 }; val t = k.sum(); for (i in k.indices) k[i] /= t; lo to k } }
        fun pass(a: IntArray, n: Int, outN: Int, m: Int, step: Int, row: Int, ostep: Int, orow: Int): IntArray {
            val ks = line(n, outN); val o = IntArray(outN * m)
            for (j in 0 until m) for (x in 0 until outN) { val (lo, k) = ks[x]; var v = 0
                for (sh in intArrayOf(24, 16, 8, 0)) { var t = 0.0; for (i in k.indices) t += k[i] * ((a[j * row + (lo + i) * step] ushr sh) and 255)
                    v = v or (Math.floor(t + 0.5).toInt().coerceIn(0, 255) shl sh) }
                o[j * orow + x * ostep] = v }
            return o
        }
        val a = if (nw == w) src else pass(src, w, nw, h, 1, w, 1, nw)
        return if (nh == h) a else pass(a, h, nh, nw, nw, 1, nw, 1)
    }

    /**
     * The reference ready to draw with: the one read last when the picture, the model and its LoRAs are the same, else read now. [set]: the LoRAs the picture is
     * drawn with (the reading one goes after them). [full]: called with (needed, free) bytes when there is no room for it, which ends the run.
     */
    fun open(root: File, g: MossGen, eng: File, pic: Pic, set: List<Pair<File, Float>>, enc: File, free: Long, full: (Long, Long) -> Nothing, stopped: () -> Boolean,
             log: (String) -> Unit, onBlock: (Int) -> Unit): Engine.MossRef {
        // in a folder of its own: beside the drawing set it would take that one's place in the engine's LoRA cache
        val rs = LoraSet.write(File(dir(root), ".read_set.txt"), set + (File(dir(root), "read") to 1f))
        val w0 = File(eng, "weights_b0.f16")
        val md = MessageDigest.getInstance("SHA-256"); val bb = java.nio.ByteBuffer.allocate(4 * (pic.px.size + pic.keep.size))
        pic.px.forEach { bb.putInt(it) }; pic.keep.forEach { bb.putInt(it) }; md.update(bb.array())
        md.update("|${pic.w}x${pic.h}|${eng.absolutePath}|${w0.length()}|${w0.lastModified()}|${LoraSet.tag(rs)}".toByteArray())
        val want = md.digest().joinToString("") { "%02x".format(it) }
        if (runCatching { key(root).readText() }.getOrNull() == want) Engine.openMossRef(kv(root), draw(root))?.let { log("  reference: the one read before, ${pic.keep.size} tokens"); return it }
        val had = kv(root).length(); forget(root)
        val need = 42L * 2 * MossGen.rows(pic.keep.size) * MossGen.D * 2
        if (free + had < need + ROOM) full(need + ROOM, free + had)
        val t0 = System.currentTimeMillis()
        val lat = KleinGen.encodeStart(Bitmap.createBitmap(pic.px, pic.w, pic.h, Bitmap.Config.ARGB_8888), enc, pic.w, pic.h, log) ?: error("the reference picture could not be encoded")
        val rb = java.nio.ByteBuffer.wrap(File(dir(root), "role.f32").readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN); val role = FloatArray(MossGen.D) { rb.getFloat(it * 4) }
        val r = g.readRef(lat, pic.rh, pic.rw, pic.keep, role, rs, draw(root), kv(root), onBlock)
        if (r == null) { forget(root); if (stopped()) throw InterruptedException("stopped"); error("the reference picture could not be read" + Engine.lastErr().let { if (it.isEmpty()) "" else " ($it)" }) }
        key(root).writeText(want)
        log("  reference: ${pic.w}x${pic.h}, ${pic.keep.size} of ${pic.rh * pic.rw} tokens kept, ${kv(root).length() shr 20} MB · ${(System.currentTimeMillis() - t0) / 1000.0}s")
        return r
    }
    private const val ROOM = 500L shl 20
}
