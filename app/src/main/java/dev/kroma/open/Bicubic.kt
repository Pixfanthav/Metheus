package dev.kroma.open

import android.graphics.Bitmap

/**
 * Pillow's BICUBIC resize (a = -0.5, the kernel widened by the scale when shrinking, horizontal pass then vertical, 8 bits
 * between and after), for models trained on pictures that Pillow made smaller. Mage-Flow resizes its references this way,
 * both for the VAE and for the vision tower; Android's filtered scaling is bilinear and moves the vision rows a lot.
 */
object Bicubic {
    private fun k(x0: Double): Double { val x = Math.abs(x0); val a = -0.5
        return if (x < 1) ((a + 2) * x - (a + 3)) * x * x + 1 else if (x < 2) (((x - 5) * x + 8) * x - 4) * a else 0.0 }

    /** for each output pixel: first input pixel, and the weights from there */
    private fun coeffs(inN: Int, outN: Int): Pair<IntArray, Array<DoubleArray>> {
        val scale = inN.toDouble() / outN; val fs = maxOf(scale, 1.0); val support = 2.0 * fs; val ss = 1.0 / fs
        val first = IntArray(outN)
        val ws = Array(outN) { xx ->
            val c = (xx + 0.5) * scale
            val lo = maxOf((c - support + 0.5).toInt(), 0); val hi = minOf((c + support + 0.5).toInt(), inN)
            first[xx] = lo
            val w = DoubleArray(hi - lo) { k((it + lo - c + 0.5) * ss) }; val s = w.sum()
            if (s != 0.0) for (i in w.indices) w[i] /= s
            w
        }
        return first to ws
    }
    private fun clip(v: Double): Int { val r = Math.floor(v + 0.5).toInt(); return if (r < 0) 0 else if (r > 255) 255 else r }

    /** [src] to [w] x [h], RGB only (alpha opaque) */
    fun resize(src: Bitmap, w: Int, h: Int): Bitmap {
        val sw = src.width; val sh = src.height
        if (sw == w && sh == h) return src
        val px = IntArray(sw * sh); src.getPixels(px, 0, sw, 0, 0, sw, sh)
        // horizontal: [sh x w]
        val tmp = IntArray(sh * w * 3)
        val (fx, wx) = coeffs(sw, w)
        for (y in 0 until sh) for (x in 0 until w) {
            var r = 0.0; var g = 0.0; var b = 0.0; val c = wx[x]; val o = y * sw + fx[x]
            for (i in c.indices) { val p = px[o + i]; r += c[i] * ((p shr 16) and 255); g += c[i] * ((p shr 8) and 255); b += c[i] * (p and 255) }
            val t = (y * w + x) * 3; tmp[t] = clip(r); tmp[t + 1] = clip(g); tmp[t + 2] = clip(b)
        }
        // vertical: [h x w]
        val out = IntArray(w * h)
        val (fy, wy) = coeffs(sh, h)
        for (y in 0 until h) { val c = wy[y]
            for (x in 0 until w) {
                var r = 0.0; var g = 0.0; var b = 0.0
                for (i in c.indices) { val t = ((fy[y] + i) * w + x) * 3; r += c[i] * tmp[t]; g += c[i] * tmp[t + 1]; b += c[i] * tmp[t + 2] }
                out[y * w + x] = (0xFF shl 24) or (clip(r) shl 16) or (clip(g) shl 8) or clip(b)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /** long edge at most [max], the other side rounded as Python's int(round(...)) does for these sizes */
    fun capLongEdge(src: Bitmap, max: Int): Bitmap {
        val l = maxOf(src.width, src.height); if (l <= max) return src
        val s = max.toDouble() / l
        return resize(src, maxOf(1, Math.round(src.width * s).toInt()), maxOf(1, Math.round(src.height * s).toInt()))
    }
}
