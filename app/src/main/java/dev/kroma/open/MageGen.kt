package dev.kroma.open

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import java.io.File
import java.nio.FloatBuffer

/**
 * Mage-Flow Edit-Turbo (microsoft/Mage, MIT): picture editing with 1 to 3 reference pictures, in Krea 2's edit place.
 *
 *  files  : mage/engine (kconv's 12 double-stream blocks with mage.txt, moss_aux.f16/json: the layers outside the blocks),
 *           mage/kte (the encoder's 36th layer and its final norm over Krea 2's krea/kte: one Qwen3-VL-4B, the same file),
 *           mage/vae (Mage's VAE as ONNX, run on the CPU), and Krea 2's krea/vis (the vision tower) and krea/embed.f16
 *  text   : the release's edit template, "Image k: " and each picture's vision rows before the instruction, through all 36 layers
 *           and the final norm, positions 0, 1, 2 ... (the release passes 1D positions), the first [drop] rows (the system prompt) left out
 *  rows   : text (padded to 64) | the picture being made | each reference (the same size, clean latents) | padding to the engine's length
 *  steps  : the release's 4 at shift 6, Euler; the modulations depend on the step alone and are kept on disk per sigma
 */
class MageGen(private val root: File, private val log: (String) -> Unit = {}) : AutoCloseable {
    companion object {
        const val D = 3072; const val C = 128; const val NB = 12; const val TD = 2560; const val STEPS = 4
        private const val IM_START = 151644; private const val IM_END = 151645; private const val VIS_START = 151652; private const val VIS_END = 151653
        private const val SYS = "system\nDescribe the key features of the input image (color, shape, size, texture, objects, background), then explain " +
            "how the user's text instruction should alter or modify the image. Generate a new image that meets the user's requirements while " +
            "maintaining consistency with the original input where appropriate."
        /** the instruction's tokens at most (the rows hold the references too) */
        const val BODY = 512
        fun dir(root: File) = File(root, "mage")
        /** the folder with the 36th layer in the format (FP16 or Q8: the same shape, so told by its size) of Krea 2's encoder: mage/kte, or mage/kte_alt with the other */
        private fun last(root: File): File { val n = File(root, "krea/kte/kte_l34.w").length(); return listOf("mage/kte", "mage/kte_alt").map { File(root, it) }.let { l -> l.firstOrNull { n > 0 && File(it, "kte_l35.w").length() == n } ?: l[0] } }
        fun present(root: File) = File(root, "mage/engine/mage.txt").isFile && File(root, "mage/engine/moss_aux.f16").isFile &&
            File(last(root), "kte_l35.w").isFile && File(root, "mage/vae/mage_vae_enc.onnx").isFile && File(root, "mage/vae/mage_vae_dec.onnx").isFile &&
            File(root, "krea/kte/kte_l0.w").isFile && File(root, "krea/embed.f16").isFile && KreaEdit.present(root)
        /** the release's schedule: 1 - i / n through its static shift 6 s / (1 + 5 s), and 0 */
        fun sigmas(n: Int) = DoubleArray(n + 1) { i -> if (i == n) 0.0 else (1.0 - i.toDouble() / n).let { s -> 6 * s / (1 + 5 * s) } }
        /** the rows the engine takes at most: the 8s chips' INT8 attention fits 8704 in its 4 MB; elsewhere as far as was run (9344, three
         *  768 x 768 references on an 8 Gen 2) */
        fun rowCap(chip: Chip?) = if (chip?.noFp16 == true) 8704 else 9472
        /** even chunk count for b blocks of 32 rows, as the FP16 attention picks it (the largest even divisor up to 16) */
        private fun evenKcb(b: Int): Int { var c = minOf(b, 16) and 1.inv(); while (c > 2 && b % c != 0) c -= 2; return c }
        /** [n] rows padded to what every attention path takes: 64s, at least 8 chunks, and on 4 MB VTCM (slabs of 176 blocks) the
         *  second slab too (less padding than MossGen.rows, e.g. 4800 stays 4800) */
        fun rows(n: Int): Int {
            var l = (n + 63) / 64 * 64
            while (true) { val b = l / 32; if (evenKcb(b) >= 8 && (b <= 176 || evenKcb(b - 176) >= 8)) return l; l += 64 }
        }
        /** the size the edit runs at: the one asked for, smaller (the same shape, sides in 16s) until the rows fit [cap] */
        fun fit(w: Int, h: Int, refs: Int, textRows: Int, cap: Int): Pair<Int, Int> {
            var k = 1.0
            while (true) {
                val ww = maxOf(256, (Math.round(w * k / 16) * 16).toInt()); val hh = maxOf(256, (Math.round(h * k / 16) * 16).toInt())
                if (rows(textRows + (1 + refs) * (ww / 16) * (hh / 16)) <= cap || ww == 256 || hh == 256) return ww to hh
                k *= 0.97
            }
        }
        private fun bf16(x: Float): Float { val b = java.lang.Float.floatToRawIntBits(x); return java.lang.Float.intBitsToFloat((b + 0x7FFF + ((b ushr 16) and 1)) and 0xFFFF0000.toInt()) }
    }

    private val eng = File(root, "mage/engine")
    private val aux = Engine.mossAux(File(eng, "moss_aux.f16")) ?: error("moss_aux.f16 missing in $eng")
    private val shapes = HashMap<String, Pair<IntArray, Long>>()
    init {
        val js = org.json.JSONObject(File(eng, "moss_aux.json").readText()).getJSONObject("tensors")
        for (k in js.keys()) { val e = js.getJSONObject(k); val sh = e.getJSONArray("shape"); shapes[k] = IntArray(sh.length()) { sh.getInt(it) } to e.getLong("offset") }
    }
    private fun vec(name: String): FloatArray {
        val (sh, off) = shapes[name] ?: error("no $name"); val n = sh.fold(1) { a, b -> a * b }
        return java.io.RandomAccessFile(File(eng, "moss_aux.f16"), "r").use { f -> val b = ByteArray(n * 2); f.seek(off); f.readFully(b)
            val bb = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN); FloatArray(n) { android.util.Half.toFloat(bb.getShort(it * 2)) } }
    }
    /** x [m x K] through the Linear [name] and its bias (the Q8 ones too: the engine tells them by their offset) */
    private fun lin(name: String, x: FloatArray, m: Int): FloatArray {
        val (sh, off) = shapes["$name.weight"] ?: error("no $name.weight")
        return aux.linear(off, shapes["$name.bias"]?.second ?: -1L, sh[0], sh[1], x, m)
    }
    private fun silu(a: FloatArray) = FloatArray(a.size) { a[it] / (1f + Math.exp(-a[it].toDouble()).toFloat()) }

    // ---------------------------------------------------------------- text
    /** the ids (-1 for each vision row), the rows the release leaves out, and the vision rows in order */
    class Prompt(val ids: IntArray, val drop: Int, val vis: List<KreaEdit.Vis>) { val rows get() = ids.size - drop }
    fun prompt(tok: QwenTok, instruction: String, vis: List<KreaEdit.Vis>): Prompt {
        val ids = ArrayList<Int>()
        fun add(s: String) { tok.encode(s).forEach { ids.add(it.toInt()) } }
        var body = tok.encode(instruction).map { it.toInt() }
        if (body.size > BODY) { log(tr(R.string.prompt_too_long_only_the, BODY, body.size)); body = body.take(BODY) }
        ids.add(IM_START); add(SYS); ids.add(IM_END); add("\n"); ids.add(IM_START)
        // what lies between two special tokens is encoded as one text, as the release's tokenizer sees it
        val drop = ids.size + 2                                          // "user", "\n"
        for ((k, v) in vis.withIndex()) { add((if (k == 0) "user\n" else "") + "Image ${k + 1}: "); ids.add(VIS_START); repeat(v.m) { ids.add(-1) }; ids.add(VIS_END) }
        if (vis.isEmpty()) add("user\n")
        body.forEach { ids.add(it) }; ids.add(IM_END); add("\n"); ids.add(IM_START); add("assistant\n")
        if (drop != 64) log("  mage: system prompt $drop tokens (the release counts 64)")
        return Prompt(ids.toIntArray(), drop, vis)
    }
    private fun bits(a: FloatArray) = IntArray(a.size) { a[it].toRawBits() }
    /** the encoder's last hidden state after its final norm, the rows past [Prompt.drop]: [rows x 2560] */
    fun encode(p: Prompt): FloatArray {
        val base = File(root, "krea/kte"); val over = last(root)
        // one weight format per encoder: the 36th layer has to be in the one Krea 2's 35 are in ([last])
        val l35 = File(over, "kte_l35.w").length(); val l34 = File(base, "kte_l34.w").length()
        require(l34 > 0 && l35 == l34) { "Mage's text layer (${l35 shr 20} MB) is not in the format of Krea 2's encoder (${l34 shr 20} MB a layer)" }
        val t0 = System.currentTimeMillis(); val n = p.ids.size
        val nv = p.vis.sumOf { it.m }; val v = FloatArray(nv * TD); val ds = FloatArray(3 * nv * TD); var at = 0
        for (x in p.vis) { System.arraycopy(x.merged, 0, v, at * TD, x.m * TD)
            for (l in 0 until 3) System.arraycopy(x.ds, l * x.m * TD, ds, (l * nv + at) * TD, x.m * TD); at += x.m }
        val pos = IntArray(3 * n) { it % n }
        val all = EncKeep.of("text", log, "mage", base, over, File(root, "krea/embed.f16"), p.ids, *p.vis.flatMap { x -> listOf(bits(x.merged), bits(x.ds)) }.toTypedArray()) { (Engine.openKteEx(over, base) ?: error("the text encoder could not open mage/kte over krea/kte")).use {
            it.encodeGrounded(File(root, "krea/embed.f16"), p.ids, v, pos, ds, 1, TD) } }
        log("  text encoder: $n tokens ($nv vision rows), ${p.rows} kept · ${(System.currentTimeMillis() - t0) / 1000.0}s")
        return all.copyOfRange(p.drop * TD, n * TD)
    }

    // ---------------------------------------------------------------- VAE (ONNX Runtime, CPU)
    private val env = OrtEnvironment.getEnvironment()
    private fun opts() = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4); setMemoryPatternOptimization(false); setCPUArenaAllocator(false) }
    /** a reference at w x h -> its latent tokens [(h/16)(w/16) x 128], channel last */
    fun encodeRef(b: Bitmap, w: Int, h: Int): FloatArray {
        val s = if (b.width == w && b.height == h) b else Bicubic.resize(b, w, h)
        val px = IntArray(w * h); s.getPixels(px, 0, w, 0, 0, w, h); if (s !== b) s.recycle()
        return EncKeep.of("reference", log, "mage", File(root, "mage/vae/mage_vae_enc.onnx"), px, w, h) {
        val img = FloatArray(3 * w * h)
        for (i in 0 until w * h) { val p = px[i]; img[i] = ((p shr 16) and 255) / 127.5f - 1f; img[w * h + i] = ((p shr 8) and 255) / 127.5f - 1f; img[2 * w * h + i] = (p and 255) / 127.5f - 1f }
        val gh = h / 16; val gw = w / 16; val n = gh * gw
        val z = env.createSession(File(root, "mage/vae/mage_vae_enc.onnx").absolutePath, opts()).use { se ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(img), longArrayOf(1, 3, h.toLong(), w.toLong())).use { t ->
                se.run(mapOf("image" to t)).use { r -> (r[0] as OnnxTensor).floatBuffer.let { fb -> FloatArray(fb.remaining()).also { fb.get(it) } } } } }
        require(z.size == C * n) { "mage vae: ${z.size} values for ${w}x$h" }
        FloatArray(n * C) { val i = it / C; val c = it % C; z[c * n + i] } }
    }
    fun decode(tgt: FloatArray, gh: Int, gw: Int): Bitmap {
        val n = gh * gw; val lat = FloatArray(C * n) { val c = it / n; val i = it % n; tgt[i * C + c] }
        val H = gh * 16; val W = gw * 16
        val rgb = env.createSession(File(root, "mage/vae/mage_vae_dec.onnx").absolutePath, opts()).use { se ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(lat), longArrayOf(1, C.toLong(), gh.toLong(), gw.toLong())).use { t ->
                se.run(mapOf("latent" to t)).use { r -> (r[0] as OnnxTensor).floatBuffer.let { fb -> FloatArray(fb.remaining()).also { fb.get(it) } } } } }
        val hw = H * W; require(rgb.size == 3 * hw) { "mage vae: ${rgb.size} values for ${W}x$H" }
        fun u(f: Float) = Math.round(127.5f * (f.coerceIn(-1f, 1f) + 1f)).coerceIn(0, 255)
        val px = IntArray(hw) { (0xFF shl 24) or (u(rgb[it]) shl 16) or (u(rgb[hw + it]) shl 8) or u(rgb[2 * hw + it]) }
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888)
    }

    // ---------------------------------------------------------------- the time path
    /** silu(temb) for [sigma]: the release's bf16 frequency table and sigma, times 1000, [cos | sin] */
    private fun siluTemb(sigma: Float): FloatArray {
        val e = FloatArray(256); val ts = bf16(sigma)
        for (i in 0 until 128) { val f = bf16(Math.exp(((-Math.log(10000.0)).toFloat() * i / 128f).toDouble()).toFloat()); val a = ts * f * 1000f
            e[i] = Math.cos(a.toDouble()).toFloat(); e[128 + i] = Math.sin(a.toDouble()).toFloat() }
        val h1 = silu(lin("time_text_embed.timestep_embedder.linear_1", e, 1))
        return silu(lin("time_text_embed.timestep_embedder.linear_2", h1, 1))
    }
    /** the 12 blocks' modulations [12 x (txt 6 D | img 6 D)], as the engine takes them; kept on disk per sigma and aux file */
    private fun modulations(sigma: Float, st: FloatArray): FloatArray {
        val f = File(root, "mage/tvcache/tv_%08x_%x.f32".format(java.lang.Float.floatToRawIntBits(sigma), File(eng, "moss_aux.f16").length()))
        if (f.length() == 4L * NB * 12 * D) runCatching { val bb = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            return FloatArray(bb.remaining()).also { bb.get(it) } }
        val t0 = System.currentTimeMillis(); val tv = FloatArray(NB * 12 * D)
        for (b in 0 until NB) { System.arraycopy(lin("transformer_blocks.$b.txt_mod.1", st, 1), 0, tv, b * 12 * D, 6 * D)
            System.arraycopy(lin("transformer_blocks.$b.img_mod.1", st, 1), 0, tv, b * 12 * D + 6 * D, 6 * D) }
        runCatching { f.parentFile?.mkdirs(); val bb = java.nio.ByteBuffer.allocate(tv.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); bb.asFloatBuffer().put(tv)
            val tmp = File(f.path + ".part"); tmp.writeBytes(bb.array()); tmp.renameTo(f) }
        log("  modulations for sigma %.4f · %d ms (kept)".format(sigma, System.currentTimeMillis() - t0))
        return tv
    }

    /** split-half RoPE [L x 64]: text and padding none; frame k (0 the picture being made, 1.. the references) at axes 16 / 56 / 56,
     *  rows and columns centred (scale_rope) */
    private fun rope(cos: FloatBuffer, sin: FloatBuffer, T: Int, L: Int, frames: Int, gh: Int, gw: Int) {
        fun inv(d: Int) = DoubleArray(d / 2) { 1.0 / Math.pow(10000.0, 2.0 * it / d) }
        val f0 = inv(16); val f1 = inv(56); val f2 = inv(56)
        fun idx(n: Int, i: Int) = (i - (n - n / 2)).toDouble()          // [-(n - n/2) .. -1, 0 .. n/2 - 1]
        val row = FloatArray(64); val one = FloatArray(64) { 1f }; val zero = FloatArray(64)
        cos.rewind(); sin.rewind()
        for (p in 0 until T) { cos.put(one); sin.put(zero) }
        for (k in 0 until frames) for (y in 0 until gh) for (x in 0 until gw) {
            val a = DoubleArray(64) { j -> when { j < 8 -> k * f0[j]; j < 36 -> idx(gh, y) * f1[j - 8]; else -> idx(gw, x) * f2[j - 36] } }
            for (j in 0 until 64) row[j] = Math.cos(a[j]).toFloat(); cos.put(row)
            for (j in 0 until 64) row[j] = Math.sin(a[j]).toFloat(); sin.put(row)
        }
        while (cos.position() < L * 64) { cos.put(one); sin.put(zero) }
        cos.rewind(); sin.rewind()
    }

    // ---------------------------------------------------------------- sampling
    private val bufs = ArrayList<java.nio.ByteBuffer>()
    private fun fbuf(floats: Long) = Engine.direct(floats * 4).also { bufs.add(it) }.asFloatBuffer()
    private var k2: Engine.K2? = null

    /**
     * The edit: [txt] the encoder's kept rows [S x 2560], [refs] the references' latent tokens at the picture's size [gw x gh tokens].
     * [onStep] (step, blocks done of 12). Returns the final latent tokens [(gh gw) x 128].
     */
    fun generate(txt: FloatArray, S: Int, refs: List<FloatArray>, gh: Int, gw: Int, seed: Long, stop: () -> Boolean, onStep: (Int, Int) -> Unit): FloatArray? {
        val lt = gh * gw; val nr = refs.size; val T = (S + 63) / 64 * 64; val Lu = T + (1 + nr) * lt; val L = rows(Lu)
        log("  mage: rows text $S -> $T + picture $lt + references ${nr}x$lt -> $L")
        val txtRows = lin("txt_in", run { val w = vec("txt_norm.weight"); val o = FloatArray(S * TD)
            for (r in 0 until S) { var s = 0.0; for (c in 0 until TD) { val v = txt[r * TD + c]; s += v * v }
                val m = (1.0 / Math.sqrt(s / TD + 1e-6)).toFloat(); for (c in 0 until TD) o[r * TD + c] = txt[r * TD + c] * m * w[c] }; o }, S)
        val refRows = if (nr == 0) null else fbuf(nr.toLong() * lt * D).also { rb -> for (z in refs) rb.put(lin("img_in", z, lt)); rb.rewind() }
        val seq = fbuf(L.toLong() * D); val cos = fbuf(L * 64L); val sin = fbuf(L * 64L); val tvB = fbuf(NB * 12L * D)
        rope(cos, sin, T, L, 1 + nr, gh, gw)
        k2 = Engine.openK2(eng, L, log = log) ?: error(Engine.loraError ?: "the engine could not open mage/engine")
        val rng = java.util.Random(seed)
        val tgt = FloatArray(lt * C) { rng.nextGaussian().toFloat() }
        // debug builds: a reference run's starting noise ([lt x 128] f32, mage/test_noise.f32), to compare with a PC run picture for picture
        File(root, "mage/test_noise.f32").takeIf { BuildConfig.DEBUG && it.length() == 4L * lt * C }?.let { f ->
            val bb = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); bb.get(tgt); log("  mage: test noise from ${f.name}") }
        val sig = sigmas(STEPS); val prof = Engine.OpProf()
        val zeros = FloatArray(D)
        for (i in 0 until STEPS) {
            if (stop()) return null
            val t0 = System.currentTimeMillis(); val s = sig[i].toFloat()
            val st = siluTemb(s)
            tvB.rewind(); tvB.put(modulations(s, st)); tvB.rewind()
            seq.rewind(); seq.put(txtRows, 0, S * D); repeat(T - S) { seq.put(zeros) }
            seq.put(lin("img_in", tgt, lt)); refRows?.let { it.rewind(); seq.put(it) }
            while (seq.hasRemaining()) seq.put(zeros, 0, minOf(D, seq.remaining()))
            seq.rewind()
            Engine.withProgress({ k2!!.progress() }, NB, { b -> onStep(i, b) }) {
                k2!!.step(seq, tvB, cos, sin, S, T, if (Lu < L) Lu else 0, if (Lu < L) L else 0) }
            prof.add(); onStep(i, NB)
            // the head on the picture's rows: LayerNorm (no affine) * (1 + scale) + shift, then proj_out
            val no = lin("norm_out.linear", st, 1)                              // [scale | shift]
            val out = FloatArray(lt * D); seq.position(T * D); seq.get(out); seq.rewind()
            for (r in 0 until lt) { var m = 0.0; for (c in 0 until D) m += out[r * D + c]; m /= D
                var v = 0.0; for (c in 0 until D) { val d = out[r * D + c] - m; v += d * d }
                val k = (1.0 / Math.sqrt(v / D + 1e-6)).toFloat(); val mf = m.toFloat()
                for (c in 0 until D) out[r * D + c] = (out[r * D + c] - mf) * k * (1f + no[c]) + no[D + c] }
            val vel = lin("proj_out", out, lt)
            val dt = (sig[i + 1] - sig[i]).toFloat(); for (j in tgt.indices) tgt[j] += dt * vel[j]
            log("  step ${i + 1}: ${(System.currentTimeMillis() - t0) / 1000.0}s" + Logs.stats(tgt))
            if (i == 0) Engine.nofp16Info()?.let { log("  $it (dit)") }
        }
        prof.line()?.let(log)
        return tgt
    }

    override fun close() { k2?.close(); k2 = null; bufs.forEach { Engine.freeDirect(it) }; bufs.clear(); aux.close() }
}
