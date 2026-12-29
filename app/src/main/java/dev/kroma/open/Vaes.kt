package dev.kroma.open

import android.app.AlertDialog
import android.graphics.Bitmap
import java.io.File

/**
 * VAE decoders the user brings, chosen in the LoRA window: FLUX.2's full-size decoder or a fine-tune of it, a .safetensors with diffusers' or
 * ComfyUI's names, converted on the phone by kconv like a model. MOSS-Image and FLUX.2 Klein share its latent, so one choice serves
 * them all; their own is FLUX.2's small decoder. Only the user's own files: none is offered for download.
 * Each lives in <models>/vae_custom/<name>: xvae.w, xvae.prm, vae_bn.json. The start picture's encoder stays the model's own.
 */
object Vaes {
    /** what [Custom.convert] answers for such a file (no model's id) */
    const val KIND = "flux2_vae"
    /** the models that decode with it */
    val MODELS = setOf("moss", "klein", "klein9")
    private fun runs() = Chip.detect()?.smallVtcm != true
    /** whether pictures of the model [m] can go through one here */
    fun of(m: String) = m in MODELS && runs()
    fun root(models: File) = File(models, "vae_custom")
    private fun whole(d: File) = File(d, "xvae.w").isFile && File(d, "xvae.prm").isFile && File(d, "vae_bn.json").isFile
    fun list(models: File): List<File> = (root(models).listFiles()?.filter { it.isDirectory && whole(it) } ?: emptyList()).sortedBy { it.name.lowercase() }
    /** the one that decodes, null for the model's own (always on a chip with 4 MB of VTCM) */
    fun chosen(models: File): File? = if (!runs()) null else Advanced.custom(KIND).takeIf { it.isNotEmpty() }?.let { n -> list(models).firstOrNull { it.name == n } }
    /** a file that by its name and size is a VAE: the format question is a model's (a decoder is always kept in fp16) */
    fun looks(name: String, bytes: Long) = name.contains("vae", true) && bytes in 1..(1L shl 30)

    /** kconv's files in [out] moved into place as [name] (a number added when it is taken); the name it got */
    fun adopt(models: File, out: File, name: String): String {
        require(whole(out)) { "the VAE's files are incomplete" }
        val r = root(models).apply { mkdirs() }; var n = name; var i = 2
        while (File(r, n).exists()) n = "${name}_${i++}"
        if (!out.renameTo(File(r, n))) throw java.io.IOException("could not move the converted VAE into place")
        return n
    }

    /** the undone, unpatched latent [32 x H x W] -> the picture, in tiles past 1280 px ([Engine.xlVaeAny]) */
    fun decode(dir: File, z: FloatArray, H: Int, W: Int): Bitmap {
        val rgb = Engine.xlVaeAny(dir.absolutePath, z, 32, H, W); val n = 64 * H * W
        for (v in rgb) require(v.isFinite()) { "the VAE gave values that are not numbers" }
        fun b(v: Float) = Math.round((v * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f)
        return Bitmap.createBitmap(IntArray(n) { i -> (0xff shl 24) or (b(rgb[i]) shl 16) or (b(rgb[n + i]) shl 8) or b(rgb[2 * n + i]) }, 8 * W, 8 * H, Bitmap.Config.ARGB_8888)
    }
}

/** which VAE decodes MOSS-Image's and Klein's pictures: the model's own or one brought in; the chosen one can be deleted here */
internal fun MainActivity.vaePicker(changed: () -> Unit) {
    val l = Vaes.list(models.root); val now = Vaes.chosen(models.root)
    AlertDialog.Builder(this).setTitle(tr(R.string.vae_title))
        .setSingleChoiceItems((listOf(tr(R.string.vae_own)) + l.map { it.name }).toTypedArray(), l.indexOfFirst { it == now } + 1) { d, i ->
            Advanced.setCustom(Vaes.KIND, if (i == 0) "" else l[i - 1].name); Logs.add("vae: ${if (i == 0) "the model's own" else l[i - 1].name}"); d.dismiss(); changed() }
        .setPositiveButton(tr(R.string.vae_file)) { _, _ -> if (!running) startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*"), MainActivity.PICK_MODEL) }
        .setNegativeButton(tr(R.string.cancel), null)
        .apply { if (now != null) setNeutralButton(tr(R.string.delete)) { _, _ ->
            AlertDialog.Builder(this@vaePicker).setTitle(tr(R.string.delete_from_this_phone, now.name))
                .setPositiveButton(tr(R.string.delete)) { _, _ -> if (!running) { Advanced.setCustom(Vaes.KIND, ""); now.deleteRecursively(); Logs.add("vae deleted"); changed() } }
                .setNegativeButton(tr(R.string.cancel), null).show() } }
        .show()
}
