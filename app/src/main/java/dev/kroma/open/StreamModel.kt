package dev.kroma.open

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A fine-tune converted while it comes down: kconv (--stream) reads the file the download is being written to, makes each block as soon
 * as its bytes are there, and gives those bytes' room back (holes in the .part, whose length stays). The phone needs about the converted
 * model and a window of the original, not both whole.
 *
 * Everything stays in the download folder until it is done, so a stopped run goes on from where it was: the .part, and [work]
 * ("<file>.engine") with the finished blocks and kconv's list of them. The two belong together and are thrown away together.
 */
class StreamModel(private val dst: File, private val work: File, private val cmd: (src: File, out: File) -> ProcessBuilder,
                           private val stop: () -> Boolean, private val log: (String) -> Unit = {}, private val onBlock: (Int, Int) -> Unit) {
    /** this file cannot be done this way: the whole file is needed first */
    class NotThisWay : Exception("whole file needed")
    /** not enough room: [need] and [free] bytes */
    class NoRoom(val need: Long, val free: Long) : Exception("no room: ${need shr 20} MB needed, ${free shr 20} MB free")
    private class StartOver : Exception("start over")
    /** ends the download loop ([LoraBrowse.download] passes it on instead of trying again) */
    class Halt : java.io.IOException("halt")

    private val part = File(dst.parentFile, dst.name + ".part")
    private val meta = File(dst.parentFile, dst.name + ".part.src")

    /** what the download loop is given: called after every piece written, with the bytes the file has; may wait, may end it */
    fun interface Gate { fun at(have: Long) }

    /** [fetch] downloads into [dst] (resumable), telling its gate, and [fresh] when it starts the file from its beginning although a part
     *  was there; [range] gets a few bytes of the file on their own. The model's kind; the engine's files are then in [work]. */
    fun run(fetch: (gate: Gate, fresh: () -> Unit) -> Unit, range: (off: Long, len: Int) -> ByteArray): String {
        var again = false
        while (true) try { return once(fetch, range) } catch (e: StartOver) {
            wipe(); if (again) throw IllegalStateException("the download and its conversion do not fit each other")
            again = true; log("  stream: starting over")
        }
    }

    fun wipe() { work.deleteRecursively(); part.delete(); meta.delete(); dst.delete() }

    private inner class Conv(src: File, range: (Long, Int) -> ByteArray) {
        val p: Process = cmd(src, work).redirectErrorStream(true).start()
        @Volatile var limit = 128L shl 20;      // until kconv has the header and says
        @Volatile var room: NoRoom? = null; @Volatile var side: Throwable? = null
        @Volatile var kind = ""; @Volatile var nb = 0; @Volatile var done = 0; val tail = ArrayDeque<String>()
        val reader = Thread({
            runCatching { p.inputStream.bufferedReader().forEachLine { l -> val w = l.trim().split(' ')
                when {
                    w[0] == "limit" -> w.getOrNull(1)?.toLongOrNull()?.let { limit = it }
                    w[0] == "want" && w.size == 3 -> Thread({ try {
                        val a = w[1].toLong(); val n = w[2].toInt(); val b = range(a, n); if (b.size != n) error("short")
                        val t = File(work, "side.tmp"); t.writeBytes(b); if (!t.renameTo(File(work, "side_${a}_$n.bin"))) error("rename")
                    } catch (e: Throwable) { side = e } }, "kconv-want").apply { isDaemon = true; start() }
                    w[0] == "space" && w.size == 3 -> room = NoRoom(w[1].toLongOrNull() ?: 0L, w[2].toLongOrNull() ?: 0L)
                    w[0] == "stream" -> log("  $l")
                    w[0] == "block" && "done" in l -> { done++; onBlock(done, nb) }
                    else -> { synchronized(tail) { tail.addLast(l); if (tail.size > 4) tail.removeFirst() }
                        Regex("(\\d+) blocks").find(l)?.let { nb = it.groupValues[1].toInt(); kind = Custom.kindOfLine(l); onBlock(0, nb) } }
                } } }
        }, "kconv-out").apply { isDaemon = true; start() }

        fun whole() = runCatching { p.outputStream.write('D'.code); p.outputStream.flush() }
        fun end() { p.destroy(); if (!p.waitFor(3, TimeUnit.SECONDS)) { p.destroyForcibly(); p.waitFor(5, TimeUnit.SECONDS) }
            runCatching { p.outputStream.close() }; reader.join(2000) }
        /** the exit read: throws unless the model is made */
        fun result() {
            val code = p.waitFor(); reader.join(5000)
            when (code) {
                0 -> if (nb > 0 && done >= nb) return
                5 -> throw room ?: NoRoom(0, 0)
                6 -> throw StartOver()
                8 -> throw NotThisWay()
            }
            val why = synchronized(tail) { tail.joinToString(" / ") }.ifEmpty { "converter exit $code" }
            // the storage full, or the system ended it: what is made stays, the next try goes on from there
            throw if (code == 7 || code == 9 || code > 128) java.io.IOException(why) else IllegalStateException(why)
        }
    }

    private fun once(fetch: (Gate, () -> Unit) -> Unit, range: (Long, Int) -> ByteArray): String {
        // blocks without the download they were made from (or the other way round, which kconv sees by the holes) are of no use
        if (!part.isFile && !dst.isFile && work.isDirectory) work.deleteRecursively()
        work.mkdirs()
        var c: Conv? = null; var restarted = false
        try {
            if (!dst.isFile) try {
                fetch({ have ->
                    if (restarted) throw Halt()
                    val k = c ?: Conv(part, range).also { c = it }      // the first bytes are in: the file is the one the download writes to
                    while (true) {
                        if (!k.p.isAlive || k.side != null) throw Halt()
                        if (have <= k.limit || stop()) break
                        Thread.sleep(50)
                    }
                }, { if (File(work, "stream.done").exists() || c != null) { restarted = true; throw Halt() } })
            } catch (e: Halt) {
                if (restarted) throw StartOver()
                val k = c ?: throw e
                k.side?.let { throw java.io.IOException("a part of the file could not be read: ${it.message}") }
                if (stop()) throw InterruptedException()
                k.result(); return k.kind()                             // all it needed was in before the file's end
            }
            val k = c ?: Conv(if (dst.isFile) dst else part, range).also { c = it }
            k.whole()
            while (!k.p.waitFor(200, TimeUnit.MILLISECONDS)) {
                if (stop()) throw InterruptedException()
                k.side?.let { throw java.io.IOException("a part of the file could not be read: ${it.message}") }
            }
            k.result(); return k.kind()
        } finally { c?.end() }
    }

    private fun Conv.kind(): String {
        if (kind != "klein") return kind
        val d = File(work, "klein.txt").readText().trim().split(Regex("\\s+")).getOrNull(3)?.toIntOrNull() ?: throw IllegalStateException("klein.txt unreadable")
        return if (d == 4096) "klein9" else kind
    }

    companion object {
        /** the bytes [f] (a file with holes, or a folder) really takes */
        fun taken(f: File): Long = if (f.isDirectory) f.walkBottomUp().filter { it.isFile }.sumOf { taken(it) }
            else if (!f.isFile) 0L else runCatching { android.system.Os.stat(f.path).st_blocks * 512 }.getOrDefault(f.length())
    }
}
