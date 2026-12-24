package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolsTest {
    @Test fun sizes() {
        assertEquals(832 to 1216, toolSize(832, 1216, 832, 1216))          // as made
        assertEquals(832 to 1216, toolSize(1664, 2432, 832, 1216))         // drawn x2: the size it was made at
        assertEquals(1024 to 1024, toolSize(2048, 2048, 0, 0))             // nothing known: about a megapixel
        assertEquals(1024 to 1024, toolSize(4000, 4000, 1216, 832))        // put back into a picture of another shape
    }
}
