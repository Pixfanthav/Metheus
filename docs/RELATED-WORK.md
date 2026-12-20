# Speed compared with other apps

Review date: **20 December 2026**.

This page backs the claim in the README: as far as we know, Metheus is the fastest Android app for generating images on a phone. It compares our times with the times other apps publish for the same model, picture size and number of steps, on the same chip.

## How the comparison is made

* Chip: Snapdragon 8 Elite (Galaxy S25 series).
* Picture size: 1024×1024.
* Steps: the same for both apps (Anima Turbo 10, FLUX.2 Klein 4, Z-Image Turbo 8, MOSS-Image 8, Krea 2 Turbo 8).
* Our times are the ones in the README's speed table: one picture, with the phone cooled down before it. They were measured with Metheus 0.9.0 to 0.10.0 and have not been measured again since; later versions may be faster.
* The other app's times are the latest it has published.
* The other app's times are taken from its own published documents, at a fixed commit, as they are written there. Where it publishes more than one time for the same setting, the faster one is used.
* The other app's documents do not say whether its times include loading the model, so the conditions may not be exactly the same.

## Nightmare Mobile

Sources:

* [README, line 71](https://github.com/AbrahamPaulJ/nightmare-mobile/blob/3d8b647b577c7348165d2cac1e9d68f62fcf899b/README.md#L71) (MOSS-Image)
* [guide/pages/features.md, line 27](https://github.com/AbrahamPaulJ/nightmare-mobile/blob/3d8b647b577c7348165d2cac1e9d68f62fcf899b/guide/pages/features.md#L27) (the other models)

Both are given for a Galaxy S25 at 1024×1024, in 16-bit and in INT8.

**INT8**

|Model|Metheus|Nightmare Mobile|Metheus is faster by|
|---|---|---|---|
|Anima Turbo, 10 steps|24.2 s|38 s|1.57×|
|FLUX.2 Klein 4B, 4 steps|15.6 s|21 s|1.35×|
|FLUX.2 Klein 9B, 4 steps|27.0 s|41 s|1.52×|
|Z-Image Turbo, 8 steps|42.2 s|57 s|1.35×|
|MOSS-Image, 8 steps|41.2 s|46 s|1.12×|

**fp16 (16-bit)**

|Model|Metheus|Nightmare Mobile|Metheus is faster by|
|---|---|---|---|
|Anima Turbo, 10 steps|28.2 s|43 s|1.52×|
|FLUX.2 Klein 4B, 4 steps|22.1 s|29 s|1.31×|
|FLUX.2 Klein 9B, 4 steps|44.3 s|59 s|1.33×|
|MOSS-Image, 8 steps|60.0 s|62 s|1.03×|

**Krea 2 Turbo, 8 steps (sampling only)**

Nightmare Mobile publishes only the sampling time for Krea 2, so the 8 steps are compared without the text encoder and the VAE. Our times are from a Galaxy S25 Ultra with Metheus 0.10.0; as a whole picture they were 2 min 27 s in fp16 and 1 min 21 s in INT8.

|Weights|Metheus|Nightmare Mobile|Metheus is faster by|
|---|---|---|---|
|INT8|65 s|163 s|2.5×|
|fp16 (16-bit)|134 s|282 s|2.1×|

## Other apps reviewed

|App|What it publishes|
|---|---|
|[Local Dream](https://github.com/xororz/local-dream)|SD 1.5 and SDXL, and since 3.0.0 (alpha) Anima Turbo, Z-Image Turbo, FLUX.2 Klein, Krea 2 and other DiT models, mostly with 4-bit weights; its release notes give no times for them|
|[HexAnima](https://github.com/ayanoby/hexanima)|Anima on the Snapdragon 8 Gen 1 and 8+ Gen 1 only; no times on the 8 Elite|
|[Off Grid AI](https://getoffgridai.co/articles/how-to-run-flux-2-klein-on-your-android-phone-in-2026-offline-ai-images-no-cloud/)|FLUX.2 Klein on the CPU on Snapdragon phones; several minutes a picture|

## Scope

This is a review of public documents on the date above, not proof that no faster app exists. Times change with every release, ours and theirs. If you know of an app with faster published times for the same model, size and steps, please [open an issue](https://github.com/Pixfanthav/Metheus/issues) and this page will be corrected.
