package dev.kroma.open

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** The model list: what every version reads, and what only the versions that can run it do */
class ModelListTest {
    private fun ids(s: String, level: Int) = Models.packObjs(JSONObject(s), level).map { it.getString("id") }
    @Test fun levels() {
        val m = """{"packs":[{"id":"krea"},{"id":"anima"}],"packs2":[{"id":"a","min":13},{"id":"b","min":100}],"sets":{}}"""
        assertEquals(listOf("krea", "anima", "a"), ids(m, 13)); assertEquals(listOf("krea", "anima", "a", "b"), ids(m, 100)); assertEquals(listOf("krea", "anima"), ids(m, 12))
        assertEquals(listOf("krea"), ids("""{"packs":[{"id":"krea"}],"sets":{}}""", 100))
    }
    /** the list made for the release (skipped where it is not): this app's packs all have their files, no path twice in a set */
    @Test fun made() {
        val f = java.io.File(System.getenv("KROMA_MANIFEST") ?: ""); org.junit.Assume.assumeTrue(f.isFile)
        val m = JSONObject(f.readText()); val sets = m.getJSONObject("sets"); val packs = Models.packObjs(m, Models.LEVEL).map { it.getString("id") }
        assertEquals(packs.size, packs.toSet().size); assertTrue(packs.containsAll(listOf("krea", "anima", "moss"))); assertEquals(Models.LEVEL >= 100, "ideo" in packs)
        for (p in packs) assertTrue(p, sets.getJSONArray(p).length() > 0)
        for (k in sets.keys()) { val a = sets.getJSONArray(k); val ps = (0 until a.length()).map { a.getJSONObject(it).getString("p") }; assertEquals(k, ps.size, ps.toSet().size) }
        assertTrue(sets.has("krea~edit2")); assertFalse("0.12 would offer it", sets.has("krea~edit"))
    }
}
