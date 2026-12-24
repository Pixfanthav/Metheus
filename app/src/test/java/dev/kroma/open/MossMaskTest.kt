package dev.kroma.open

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MossMaskTest {
    @Test fun halvesTheGridKeepingTheMostPainted() {
        val m = FloatArray(4 * 6); m[1 * 6 + 1] = 0.5f; m[2 * 6 + 4] = 1f; m[3 * 6 + 5] = 0.25f
        assertArrayEquals(floatArrayOf(0.5f, 0f, 0f, 0f, 0f, 1f), MossGen.mask16(m, 4, 6), 0f)
    }
    @Test fun encoderIsItsOwnThenKleins() {
        val r = Files.createTempDirectory("enc").toFile()
        fun put(d: String, vararg f: String) = f.forEach { File(r, "$d/vae/$it").apply { parentFile!!.mkdirs(); writeText("x") } }
        put("moss_bundle", "vae_bn.json"); assertNull(MossGen.encoderDir(r))
        put("klein_bundle", "vae_bn.json", "fvenc.w"); assertNull(MossGen.encoderDir(r))      // half of it is not enough
        put("klein_bundle", "fvenc.prm"); assertEquals(File(r, "klein_bundle/vae"), MossGen.encoderDir(r))
        put("moss_bundle", "fvenc.w", "fvenc.prm"); assertEquals(File(r, "moss_bundle/vae"), MossGen.encoderDir(r))
        r.deleteRecursively()
    }
}
