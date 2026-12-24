package dev.kroma.open

import android.os.SharedMemory
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** [n] floats outside the Java heap (a direct ByteBuffer of Android's is counted in it), zeros at first. Not to be touched after [close]. */
class OffHeap(n: Int) : AutoCloseable {
    private var map: ByteBuffer? = SharedMemory.create("kroma", Math.multiplyExact(n, 4)).use { it.mapReadWrite() }
    val floats: FloatBuffer = map!!.order(ByteOrder.nativeOrder()).asFloatBuffer()
    override fun close() { map?.let { SharedMemory.unmap(it) }; map = null }
}
