package dev.kroma.open

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class EncKeepTest {
    private val d = File(System.getProperty("java.io.tmpdir"), "kroma_enc"); private val te = File(d.parentFile, "kroma_enc_te")
    @Before fun on() { d.deleteRecursively(); te.deleteRecursively(); te.mkdirs(); File(te, "a.w").writeText("abc"); EncKeep.dir = d; EncKeep.stamp = "1" }
    @After fun off() { EncKeep.dir = null; EncKeep.stamp = ""; d.deleteRecursively(); te.deleteRecursively() }
    private var made = 0
    private fun ask(ids: IntArray, v: FloatArray? = floatArrayOf(1.5f, -0f, Float.MIN_VALUE)): FloatArray? = EncKeep.of("text", {}, te, ids, 7) { made++; v }

    @Test fun keptToTheBit() {
        val a = ask(intArrayOf(1, 2))!!; val b = ask(intArrayOf(1, 2))!!
        assertEquals(1, made); assertArrayEquals(a.map { it.toRawBits() }.toIntArray(), b.map { it.toRawBits() }.toIntArray())
        val big = FloatArray(200_001) { it * 0.37f }; val x = EncKeep.of("pic", {}, 1) { big }; val y = EncKeep.of<FloatArray>("pic", {}, 1) { error("made again") }; assertArrayEquals(x, y, 0f)
    }
    @Test fun madeAgainWhenAnythingChanges() {
        ask(intArrayOf(1, 2)); ask(intArrayOf(1, 3)); assertEquals(2, made); ask(intArrayOf(1, 2, 0)); assertEquals(3, made)
        File(te, "a.w").writeText("abcd"); ask(intArrayOf(1, 2)); assertEquals(4, made)
        File(te, "format.txt").writeText("q8"); ask(intArrayOf(1, 2)); assertEquals(5, made)
        EncKeep.stamp = "2"; ask(intArrayOf(1, 2)); assertEquals(6, made)
        EncKeep.of("other", {}, te, intArrayOf(1, 2), 7) { made++; floatArrayOf(1f) }; assertEquals(7, made)
    }
    @Test fun picturesForgotten() {
        ask(intArrayOf(1)); EncKeep.of("picture", {}, 1) { floatArrayOf(1f) }; EncKeep.of("reference", {}, 2) { floatArrayOf(1f) }; assertEquals(3, d.listFiles()!!.size)
        EncKeep.forget(); val t0 = System.currentTimeMillis(); while (d.listFiles()!!.size > 1 && System.currentTimeMillis() - t0 < 3000) Thread.sleep(10)
        assertEquals(1, d.listFiles()!!.size); ask(intArrayOf(1)); assertEquals(1, made)
    }
    @Test fun atOnce() {
        val big = FloatArray(300_000) { it.toFloat() }; val l = (0 until 8).map { Thread { repeat(20) { k -> assertEquals(299_999f, EncKeep.of("text", {}, k % 3) { big }[299_999], 0f) } }.apply { start() } }; l.forEach { it.join() }
        for (k in 0..2) assertArrayEquals(big, EncKeep.of<FloatArray>("text", {}, k) { error("made again") }, 0f); assertEquals(3, d.listFiles()!!.size)
    }
    @Test fun notKept() {
        ask(intArrayOf(5), floatArrayOf(1f, Float.NaN)); ask(intArrayOf(5), floatArrayOf(1f)); assertEquals(2, made)
        assertNull(ask(intArrayOf(6), null)); assertNotNull(ask(intArrayOf(6))); assertEquals(4, made)
        ask(intArrayOf(8)); d.listFiles()!!.forEach { f -> f.writeBytes(f.readBytes().copyOf(6)) }; assertEquals(3, ask(intArrayOf(8))!!.size); assertEquals(6, made)
        EncKeep.dir = null; ask(intArrayOf(8)); ask(intArrayOf(8)); assertEquals(8, made)
    }
}
