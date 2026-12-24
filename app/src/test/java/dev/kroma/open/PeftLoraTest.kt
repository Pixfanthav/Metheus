package dev.kroma.open

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** what PEFT saves: a DoRA's magnitude by its own name, and the alpha in the adapter_config.json beside the file */
class PeftLoraTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "peft_lora_test")
    private fun value(k: Int, i: Int) = ((i * 7 + k * 13) % 97) / 64f
    private fun file(vararg l: Pair<String, IntArray>): File { dir.mkdirs(); val o = org.json.JSONObject(); var at = 0L
        for ((n, s) in l) { val b = s.fold(4L) { a, v -> a * v }; o.put(n, org.json.JSONObject().put("dtype", "F32").put("shape", org.json.JSONArray(s.toList())).put("data_offsets", org.json.JSONArray(listOf(at, at + b)))); at += b }
        val h = o.toString().toByteArray(); val f = File(dir, "x.safetensors")
        f.outputStream().buffered().use { w -> w.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(h.size.toLong()).array()); w.write(h)
            l.forEachIndexed { k, (_, s) -> val n = s.fold(1) { a, v -> a * v }; val bb = ByteBuffer.allocate(4 * n).order(ByteOrder.LITTLE_ENDIAN); for (i in 0 until n) bb.putFloat(value(k, i)); w.write(bb.array()) } }
        return f }
    private val q = "transformer.transformer_blocks.3.attn.to_q"
    private fun pair() = arrayOf("$q.lora_A.weight" to intArrayOf(2, 6144), "$q.lora_B.weight" to intArrayOf(6144, 2))
    private fun run(f: File): File { assertEquals("krea", LoraImport.detect(f)); val out = File(dir, "out").apply { deleteRecursively() }; assertEquals(1, LoraImport.convert(f, out).pairs); return out }
    private fun one(d: File, end: String) = ByteBuffer.wrap(d.listFiles { f -> f.name.endsWith(end) }!!.single().readBytes()).order(ByteOrder.LITTLE_ENDIAN)

    @Test fun theMagnitudeGoesAlong() {
        one(run(file(*pair(), "$q.lora_magnitude_vector" to intArrayOf(6144))), ".dora.f32").let { assertEquals(2, it.getInt(0)); assertEquals(6144, it.getInt(4)); assertEquals(value(2, 5), it.getFloat(8 + 20), 0f) }
        assertEquals(0, one(run(file(*pair(), "$q.dora_scale" to intArrayOf(6144, 1))), ".dora.f32").getInt(0)) }
    @Test fun alphaFromTheConfigBeside() {
        fun b(cfg: String?): Short { LoraImport.beside = cfg?.let { org.json.JSONObject(it) }; try { return one(run(file(*pair())), ".B.f16").getShort(18) } finally { LoraImport.beside = null } }
        val v = value(1, 9); assertEquals(LoraImport.half(v), b(null)); assertEquals(LoraImport.half(v * 2), b("""{"r":2,"lora_alpha":4}""")); assertEquals(LoraImport.half(v), b("""{"r":64,"lora_alpha":128}""")) }
}
