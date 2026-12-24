package dev.kroma.open

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class SnapRefTest {
    @Test fun sizes() {
        assertEquals(592 to 864, SnapRef.sizeFor(1000, 1450)); assertEquals(720 to 720, SnapRef.sizeFor(1024, 1024))
        assertEquals(496 to 304, SnapRef.sizeFor(500, 310)); assertEquals(16 to 16, SnapRef.sizeFor(5, 5))
        for (w in 16..3000 step 37) for (h in 16..3000 step 41) { val (a, b) = SnapRef.sizeFor(w, h); assertTrue(a % 16 == 0 && b % 16 == 0 && a * b <= SnapRef.MAX_PIXELS) }
    }
    @Test fun keepsWhatIsOpaqueOrPainted() {
        val w = 64; val h = 32; val white = IntArray(w * h) { -1 }
        assertEquals(8, SnapRef.prepare(white, w, h).keep.size)                                            // nothing masked: all
        val left = IntArray(w * h) { if (it % w < 32) 0xFF102030.toInt() else 0x00000000 }
        val p = SnapRef.prepare(left, w, h); assertArrayEquals(intArrayOf(0, 1, 4, 5), p.keep)
        assertEquals(0xFF102030.toInt(), p.px[0]); assertEquals(-1, p.px[63])                              // transparency is white, the picture opaque
        assertArrayEquals(intArrayOf(3), SnapRef.prepare(white, w, h, IntArray(w * h) { if (it % w >= 48 && it / w < 16) 255 else 0 }).keep)
        assertArrayEquals(intArrayOf(2), SnapRef.prepare(white, w, h, IntArray(w * h) { if (it % w == 40 && it / w == 3) 255 else 0 }).keep)   // a dot: its token
        assertEquals(8, SnapRef.prepare(white, w, h, IntArray(w * h)).keep.size)
    }
    /** against the release's own preparation and numpy on a PC: KROMA_SNAPREF_DIR holds in.rgba, in.txt, out.rgb, keep.bin */
    @Test fun sameAsTheRelease() {
        val d = System.getenv("KROMA_SNAPREF_DIR")?.let { File(it) }; assumeTrue(d != null)
        val (w, h) = File(d, "in.txt").readText().trim().split(" ").map { it.toInt() }; val b = File(d, "in.rgba").readBytes()
        fun u(i: Int) = b[i].toInt() and 255
        val p = SnapRef.prepare(IntArray(w * h) { (u(it * 4 + 3) shl 24) or (u(it * 4) shl 16) or (u(it * 4 + 1) shl 8) or u(it * 4 + 2) }, w, h)
        val o = File(d, "out.rgb").readBytes(); assertEquals(o.size, p.px.size * 3); var mx = 0; var n = 0
        for (i in p.px.indices) for (c in 0..2) { val e = Math.abs(((p.px[i] shr (16 - 8 * c)) and 255) - (o[i * 3 + c].toInt() and 255)); if (e > 0) n++; mx = maxOf(mx, e) }
        val k = File(d, "keep.bin").readBytes(); val want = k.indices.filter { k[it].toInt() != 0 }.toIntArray()
        println("snapref picture ${p.w}x${p.h} max $mx, off $n of ${o.size}, keep ${p.keep.size}"); assertTrue(mx <= 1); assertArrayEquals(want, p.keep)
    }
    @Test fun convertsTheRelease() {
        val src = System.getenv("KROMA_SNAPREF_FILE")?.let { File(it) }; assumeTrue(src != null)
        LoraImport.convertSnapRef(src!!, File(System.getenv("KROMA_SNAPREF_DIR")!!, "conv").apply { mkdirs() })
    }
}
