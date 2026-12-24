package dev.kroma.open

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * What a text or picture encoder gave, kept for the next picture with the same text, reference or start picture (1 to 11 s saved each time; the values are
 * kept as they are, so the picture is the same to the bit). In the app's cache folder, named by a hash of everything the values came from: the ids or the
 * pixels, the encoder's files and this install of the app, so nothing readable is kept and another encoder or engine is never mixed in. The oldest go
 * past [MAX] bytes, and what was not used for [DAYS] days. A picture can be told from its encoding: those go with the picture ([forget]).
 */
object EncKeep {
    /** the folder, and what tells one install of the app (its engine) from another; none: nothing is kept */
    @Volatile var dir: File? = null
    @Volatile var stamp = ""
    const val MAX = 256L shl 20; private const val ONE = 96L shl 20; private const val DAYS = 7; private const val PIC = ".pic.f32"

    fun init(ctx: android.content.Context) {
        stamp = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString() }.getOrDefault("")
        dir = File(ctx.cacheDir, "enc").takeIf { stamp.isNotEmpty() }
        kotlin.concurrent.thread(isDaemon = true) { runCatching { trim(0) } }
    }
    /** a file's or a folder's files' names, sizes and times */
    internal fun mark(f: File): String = if (f.isDirectory) f.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.joinToString(";") { "${it.name},${it.length()},${it.lastModified()}" } ?: "" else "${f.length()},${f.lastModified()}"
    private fun name(what: String, from: Array<out Any>): String {
        val md = MessageDigest.getInstance("SHA-256"); fun s(x: String) { val b = x.toByteArray(); md.update(ByteBuffer.allocate(4).putInt(b.size).array()); md.update(b) }
        s(what); s(stamp)
        for (p in from) when (p) {
            is File -> { s(p.path); s(mark(p)) }
            is IntArray -> { s("i${p.size}"); val bb = ByteBuffer.allocate(4 * minOf(p.size, 65536)); var i = 0
                while (i < p.size) { val n = minOf(65536, p.size - i); bb.clear(); bb.asIntBuffer().put(p, i, n); md.update(bb.array(), 0, 4 * n); i += n } }
            else -> s("${p.javaClass.simpleName}:$p")
        }
        return md.digest().joinToString("") { "%02x".format(it) } + if (what == "text") ".f32" else PIC
    }
    /** the values [make] gives for [what] made from [from] (texts, numbers, IntArrays, encoder files or folders), or those kept from before. Null and values that
     *  are not finite are given back and not kept */
    fun <T : FloatArray?> of(what: String, log: (String) -> Unit, vararg from: Any, make: () -> T): T {
        val d = dir ?: return make(); val f = File(d, name(what, from))
        if (f.length() > 0) runCatching {
            val a = read(f); f.setLastModified(System.currentTimeMillis()); log("  $what: the same as before, kept"); @Suppress("UNCHECKED_CAST") return a as T
        }.onFailure { f.delete() }
        val a = make()
        if (a != null && a.isNotEmpty() && a.size * 4L <= ONE && a.all { it.isFinite() }) runCatching { d.mkdirs(); trim(a.size * 4L); write(f, a) }
        return a
    }
    /** the encodings of pictures: a start, reference or control picture was taken off the screen, or a picture deleted */
    fun forget() { val d = dir ?: return; kotlin.concurrent.thread(isDaemon = true) { d.listFiles()?.forEach { if (it.name.endsWith(PIC)) it.delete() } } }
    private fun read(f: File): FloatArray = java.io.RandomAccessFile(f, "r").use { r ->
        val n = r.readInt(); require(n > 0 && f.length() == 4L + 4L * n) { "cut short" }
        val a = FloatArray(n); val bb = ByteBuffer.allocate(1 shl 20).order(ByteOrder.LITTLE_ENDIAN); var i = 0
        while (i < n) { val k = minOf(1 shl 18, n - i); r.readFully(bb.array(), 0, 4 * k); bb.clear(); bb.asFloatBuffer().get(a, i, k); i += k }
        a }
    private fun write(f: File, a: FloatArray) {
        val part = File("${f.path}.${Thread.currentThread().id}.part"); try {      // a name of its own: two may make the same one at once
            java.io.RandomAccessFile(part, "rw").use { r -> r.setLength(0); r.writeInt(a.size); val bb = ByteBuffer.allocate(1 shl 18).order(ByteOrder.LITTLE_ENDIAN); var i = 0
                while (i < a.size) { val n = minOf(1 shl 16, a.size - i); bb.clear(); bb.asFloatBuffer().put(a, i, n); r.write(bb.array(), 0, 4 * n); i += n } }
            if (!part.renameTo(f)) error("not kept")
        } finally { part.delete() }
    }
    /** room for [more] bytes: the unused and the oldest go */
    @Synchronized private fun trim(more: Long) {
        val now = System.currentTimeMillis(); var sum = more
        dir?.listFiles()?.filter { it.name.endsWith(".f32") || now - it.lastModified() > 3_600_000L }?.sortedByDescending { it.lastModified() }?.forEach { f -> sum += f.length(); if (sum > MAX || now - f.lastModified() > DAYS * 86_400_000L) f.delete() }
    }
}
