package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Test

class TemplateTest {
    @Test fun pieces() {
        assertEquals("a, b c, d", Template.join(listOf(" a, ", "", "b c", " d ,")))
        assertEquals("masterpiece, bes…", Template.named(" ", "masterpiece, best quality"))
        assertEquals("sky", Template.named(" sky ", "blue sky"))
        assertEquals(setOf("a1", "b2"), Template.ids("a1 b2 ")); assertEquals(emptySet<String>(), Template.ids(null))
    }
    @Test fun called() {
        val l = listOf(Template("a", "", "x", "", "photo"), Template("b", "", "y", "", "photo2"), Template("c", "", "z", "", "사진1"), Template("d", "", "w", "", "写真"), Template("e", "", "v"))
        fun f(s: String) = Template.called(l, s)
        assertEquals("a cat" to setOf("a"), f("Photo, a cat")); assertEquals("a cat, red" to setOf("a"), f("a cat, photo, red")); assertEquals("a cat," to setOf("a"), f("a cat, photo"))
        assertEquals("a photography of a cat" to emptySet<String>(), f("a photography of a cat")); assertEquals("a cat" to setOf("b"), f("photo2 a cat")); assertEquals("a cat" to setOf("a", "b"), f("photo photo2 a cat"))
        assertEquals("빨간 목도리" to setOf("c"), f("사진1 빨간 목도리")); assertEquals("사진10 목도리" to emptySet<String>(), f("사진10 목도리")); assertEquals("红衣少女" to setOf("d"), f("红衣写真少女"))
        assertEquals("" to setOf("a"), f("photo")); assertEquals("__photo__ cat" to emptySet<String>(), f("__photo__ cat")); assertEquals("a big cat" to setOf("a"), f("a photo big photo cat"))
        val r = Template.read(Template.write(l)); assertEquals(listOf("photo", "photo2", "사진1", "写真", ""), r.map { it.word })
    }
    @Test fun around() {
        assertEquals("a cat", Template.around("", "a cat", "")); assertEquals("", Template.around("", "", "")); assertEquals("best, a cat", Template.around("best", "a cat", ""))
        assertEquals("best, a cat, soft light", Template.around("best", "a cat, ", "soft light")); assertEquals("best, soft light", Template.around("best", " ", "soft light"))
        assertEquals("A cat sits. Soft light.", Template.around("", "A cat sits.", "Soft light.")); assertEquals("Keep it. Add a hat", Template.around("Keep it.", "Add a hat", "", true)); assertEquals("Keep it., Add a hat", Template.around("Keep it.", "Add a hat", ""))
    }
}
