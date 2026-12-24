package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutTest {
    @Test fun steps() {
        assertEquals(3, Scout.stepsOf(8)); assertEquals(3, Scout.stepsOf(10)); assertEquals(1, Scout.stepsOf(4)); assertEquals(8, Scout.stepsOf(50))
        // the last step gives no preview: the cut has to come before it
        for (n in 2..50) assertTrue("$n", Scout.stepsOf(n) in 1 until n)
    }
}
