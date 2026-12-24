package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergedTest {
    @Test fun fileNames() {
        for (n in listOf("juggernaut_moss_turbo", "moss-dmd2", "x_8steps_v1", "x-4step", "Moss_Lightning", "x_8_steps")) assertTrue(n, Custom.looksMerged(n))
        for (n in listOf("juggernaut_moss", "moss_v8", "x_28steps", "x_48steps", "moss_anime_1.4")) assertFalse(n, Custom.looksMerged(n))
    }
    @Test fun mark() {
        val root = java.nio.file.Files.createTempDirectory("merged").toFile()
        try {
            java.io.File(Custom.root(root), "a").mkdirs()
            assertFalse(Custom.merged(root, "")); assertFalse(Custom.merged(root, "a"))
            Custom.setMerged(root, "a", true); assertTrue(Custom.merged(root, "a"))
            Custom.setMerged(root, "a", false); assertFalse(Custom.merged(root, "a"))
        } finally { root.deleteRecursively() }
    }
    @Test fun settingsWithoutTheLora() { assertEquals("euler", Advanced.MOSS_MERGED.sampler); assertEquals(1f, Advanced.MOSS_MERGED.cfg, 0f); assertEquals(8, Advanced.MOSS_MERGED.steps) }
}
