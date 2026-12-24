package dev.kroma.open

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** what a checkpoint's header says it is stored as: the 8-bit forms kconv reads against the packed ones it does not */
class ModelSrcTest {
    private var at = 0L
    private fun t(name: String, dtype: String, bytes: Long) = "\"$name\":{\"dtype\":\"$dtype\",\"shape\":[1],\"data_offsets\":[$at,${at + bytes}]}".also { at += bytes }
    private fun hdr(vararg t: String, meta: String = "") = "{" + (if (meta.isEmpty()) "" else "\"__metadata__\":{\"_quantization_metadata\":\"$meta\"},") + t.joinToString(",") + "}"
    private fun layer(dtype: String, scale: String, scaleBytes: Long) = arrayOf(t("a.weight", dtype, 1000000), t("a.weight_scale", scale, scaleBytes), t("a.comfy_quant", "U8", 72))

    @Test fun int8() {
        assertEquals("int8", ModelSrc.fromHeader(hdr(*layer("I8", "F32", 4000)), "x_int8_convrot.safetensors"))
        assertEquals("int8", ModelSrc.fromHeader(hdr(*layer("I8", "F32", 4000)), "no hint.safetensors"))
        assertTrue(ModelSrc.readable("int8"))
    }
    @Test fun int8WithoutScales() = assertFalse(ModelSrc.readable(ModelSrc.fromHeader(hdr(t("a.weight", "I8", 1000000), t("a.scale", "BF16", 4000)), "sdnq-int8.safetensors")))
    @Test fun fourBitsInInt8Bytes() {
        assertFalse(ModelSrc.readable(ModelSrc.fromHeader(hdr(*layer("I8", "F32", 4000)), "x_w4a4.safetensors")))
        assertFalse(ModelSrc.readable(ModelSrc.fromHeader(hdr(*layer("I8", "F32", 4000), meta = "{\\\"layers\\\":{\\\"a\\\":{\\\"format\\\":\\\"convrot_w4a4\\\"}}}"), "x.safetensors")))
    }
    /** ComfyUI's layer descriptions are U8: an fp8 file with them is still fp8 */
    @Test fun fp8() = assertEquals("fp8", ModelSrc.fromHeader(hdr(*layer("F8_E4M3", "F32", 4)), "x-Global-FP8.safetensors"))
    @Test fun mxfp8() {
        assertEquals("mxfp8", ModelSrc.fromHeader(hdr(*layer("F8_E4M3", "U8", 31250)), "x.safetensors"))
        assertEquals("mxfp8", ModelSrc.fromHeader(hdr(*layer("F8_E4M3", "F32", 4)), "x_mxfp8.safetensors"))
    }
    /** a page without a readable header: the name alone */
    @Test fun byName() { assertEquals("int8", ModelSrc.nameFmt("m_int8_convrot.safetensors")); assertEquals("int4", ModelSrc.nameFmt("svdquant-int4.safetensors")) }
    @Test fun bestFirst() = assertEquals(listOf("bf16", "fp8", "int8", "q4_0"),
        ModelSrc.offered(listOf("q4_0", "int8", "bf16", "fp8").map { ModelSrc.Src("m-$it.safetensors", 1000, it) }).map { it.fmt })
}
