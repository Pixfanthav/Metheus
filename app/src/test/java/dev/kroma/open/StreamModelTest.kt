package dev.kroma.open

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicLong

/**
 * The download, the converter and what goes between them, together: a local server that breaks lines, a Linux build of kconv through WSL.
 * Runs only with KROMA_WSL_KCONV (kconv's path in WSL), KROMA_WSL_DIR (a folder there), KROMA_STREAM_SRC (a model on this PC) and
 * KROMA_STREAM_REF (its ordinary conversion to i8).
 */
class StreamModelTest {
    private fun env(n: String) = System.getenv("KROMA_$n").orEmpty()
    private lateinit var data: ByteArray; private lateinit var dir: File; private lateinit var url: String; private lateinit var srv: ServerSocket
    private val sent = AtomicLong(); @Volatile private var cutEvery = 0L; @Volatile private var tag = "\"a\""; @Volatile private var ranges = true

    companion object { private var cached: ByteArray? = null }
    @org.junit.After fun down() { if (::srv.isInitialized) srv.close() }

    @Before fun up() {
        assumeTrue(env("WSL_KCONV").isNotEmpty())
        data = cached ?: File(env("STREAM_SRC")).readBytes().also { cached = it }
        require(Regex("/root/[a-z0-9]+").matches(env("WSL_DIR"))) { env("WSL_DIR") }      // it is emptied
        dir = File("//wsl.localhost/Ubuntu-24.04" + env("WSL_DIR")); ProcessBuilder("wsl", "-e", "sh", "-c", "rm -rf ${env("WSL_DIR")}; mkdir -p ${env("WSL_DIR")}").start().waitFor(); assertTrue("$dir", dir.isDirectory)
        srv = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1")); url = "http://127.0.0.1:${srv.localPort}/d"
        Thread { while (true) { val c = runCatching { srv.accept() }.getOrNull() ?: break; Thread { runCatching { c.use { serve(it) } } }.apply { isDaemon = true; start() } } }.apply { isDaemon = true; start() }
    }
    private fun serve(c: Socket) {
        val rd = c.getInputStream().bufferedReader(); val path = rd.readLine()?.split(' ')?.getOrNull(1) ?: return
        val hs = generateSequence { rd.readLine()?.takeIf { it.isNotEmpty() } }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val o = c.getOutputStream(); fun head(st: String, vararg h: String) = o.write((listOf("HTTP/1.1 $st", "Connection: close") + h).joinToString("\r\n", postfix = "\r\n\r\n").toByteArray())
        if (path == "/d") { head("302 Found", "Location: ${url.dropLast(1)}f", "Content-Length: 0"); return }
        val r = hs["range"]; val ifr = hs["if-range"]; var a = 0; var b = data.size
        val part = ranges && r != null && (ifr == null || ifr == tag)
        if (part) { val (p, q) = r!!.removePrefix("bytes=").split('-'); a = p.toInt(); if (q.isNotEmpty()) b = q.toInt() + 1 }
        if (a >= data.size) { head("416 Range Not Satisfiable", "Content-Range: bytes */${data.size}", "Content-Length: 0"); return }
        head(if (part) "206 Partial Content" else "200 OK", "ETag: $tag", "Content-Length: ${b - a}", *(if (part) arrayOf("Content-Range: bytes $a-${b - 1}/${data.size}") else emptyArray()))
        var at = a
        while (at < b) { val n = minOf(1 shl 16, b - at); o.write(data, at, n); at += n; sent.addAndGet(n.toLong()); if (cutEvery > 0 && b - a > (1 shl 20) && at - a > cutEvery) return }
        o.flush()
    }
    private fun wsl(f: File) = env("WSL_DIR") + "/" + f.relativeTo(dir).path.replace('\\', '/')
    private val dst get() = File(dir, "m.safetensors"); private val work get() = File(dir, "m.safetensors.engine")
    private fun go(stop: () -> Boolean, kconv: String = env("WSL_KCONV"), block: (Int, Int) -> Unit = { _, _ -> }): String {
        val h = LoraBrowse.Hit("m", "", 0, data.size shr 20, "m.safetensors", url, "")
        return StreamModel(dst, work, { s, o -> ProcessBuilder("wsl", "-e", "env", "KX_SPARE=0", "KX_WIN=16777216", kconv, "--stream", wsl(s), wsl(o), "4", "i8") }, stop, { println(it) }, block)
            .run({ g, fr -> LoraBrowse.download(h, dst, stop, 4096, resume = true, gate = g, fresh = fr) { _, _ -> } }) { o, n -> LoraBrowse.range(h, o, n) }
    }
    private fun same() = File(env("STREAM_REF")).listFiles()!!.forEach { r -> assertArrayEquals(r.name, r.readBytes(), File(work, r.name).readBytes()) }

    @Test fun straight() { assertEquals("moss", go({ false })); same(); println("sent ${sent.get() shr 20} of ${data.size shr 20} MB") }
    @Test fun brokenLines() { cutEvery = 40L shl 20; go({ false }); same() }
    @Test fun pausedThreeTimes() {
        for (at in listOf(2, 5, 9)) { var d = 0
            try { go({ d >= at }) { n, _ -> d = n }; fail("not stopped") } catch (_: InterruptedException) {} catch (e: java.io.IOException) { assertEquals("stopped", e.message) }
            assertTrue(File(work, "stream.done").readLines().size > 1) }
        go({ false }); same()
    }
    @Test fun anotherFileUnderTheSameName() {
        var d = 0; runCatching { go({ d >= 4 }) { n, _ -> d = n } }
        tag = "\"b\""; go({ false }); same()                 // If-Range no longer fits: the server sends it all, everything starts over
    }
    @Test fun noRanges() { var d = 0; runCatching { go({ d >= 4 }) { n, _ -> d = n } }
        ranges = false; if (File(env("STREAM_SRC")).name.contains("int8")) return; go({ false }); same() }
    @Test fun refused() { data = ByteArray(5 shl 20) { 1 }
        try { go({ false }); fail() } catch (e: IllegalStateException) { println(e.message) } }
    /** SDXL is not made of blocks: the ordinary way, with what has come down kept */
    @Test fun wholeFileNeeded() {
        val n = listOf("input_blocks.0.0.weight", "label_emb.0.0.weight"); val h = n.withIndex().joinToString(",", "{", "}") { (i, k) -> "\"model.diffusion_model.$k\":{\"dtype\":\"F16\",\"shape\":[1024,1024],\"data_offsets\":[${i shl 21},${(i + 1) shl 21}]}" }
        data = java.nio.ByteBuffer.allocate(8 + h.length + (2 shl 21)).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(h.length.toLong()).put(h.toByteArray()).array()
        try { go({ false }); fail() } catch (e: StreamModel.NotThisWay) {}
        assertTrue(dst.isFile || File(dir, "m.safetensors.part").isFile)
    }
}
