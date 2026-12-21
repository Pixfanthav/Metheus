# Metheus-D compared with other apps

Review date: **21 December 2026**.

This page backs the claim in the [Metheus-D page](../README-D.md): as far as we know, Metheus-D is the first open-source app that generates 1024×1024 images on a Dimensity NPU without root.

## How the review is made

* Only public documents are used: each app's README at a fixed commit, as it is written there.
* An app counts only if all of these hold: its source code is public under an open-source license, it makes still images, the image model runs on a Dimensity NPU at 1024×1024, and it works without root.

## Apps reviewed

|App|License|Dimensity NPU|Largest image on the NPU|Root|Source|
|---|---|---|---|---|---|
|Metheus-D|GPL-3.0|yes|1024×1024|not needed|[Metheus-D page](../README-D.md)|
|NPU Image Studio|GPL-3.0|yes, Dimensity 9400+|256×256 (larger sizes run on the CPU)|not needed|[README, lines 7, 31 to 37](https://github.com/kumarsaransh55/NPU-Image-Studio/blob/f20675d3f1ed5bbe978079c72e7b1c744d9363b6/README.md#L7)|
|comfyui-android|Apache-2.0|yes, in the full version|not stated|needed for the NPU|[README, lines 26 to 32](https://github.com/KiraAnon/comfyui-android/blob/5137dfa3ea427c02197070b7040ed5eb105f3755/README.md#L26)|
|LLM Hub|PolyForm Noncommercial (not open source)|yes, for video (LTX-Video, SANA-Video)|video only|not needed|[README, lines 83 and 131](https://github.com/timmyy123/LLM-Hub/blob/0cfe01f308fd054307febf0b8980ea86e8db0639/README.md#L131)|
|Local Dream|CC BY-NC 4.0 (not open source)|no, the NPU path is Snapdragon only|none|not needed|[README, lines 5, 21 to 24](https://github.com/xororz/local-dream/blob/00951649851e83544dea43512686a41d3a9c3820/README.md#L21)|
|Off Grid|MIT|no, the NPU path is Snapdragon only|none|not needed|[README, line 100](https://github.com/off-grid-ai/OGAM/blob/8ec6f408f458b7a110522ac5c7639bafaba9c14b/README.md#L100)|

## Also checked

* **Local Dream pull request #384** (opened 16 December 2026) added Anima on Dimensity NPUs to Local Dream. Its NPU runtime was not in the pull request: it had to be taken from another app's APK. The maintainer closed it without merging on 17 December 2026, for that reason. Local Dream itself has no Dimensity NPU path. [Pull request #384](https://github.com/xororz/local-dream/pull/384)
* **MTK Paint** (`com.anima.npu`) generates anime images on Dimensity NPUs, but its source code is not public. The open-source [anima-open](https://github.com/lianer196/anima-open/blob/dd9ba47c1817c2bf1aa624c99b4a098cd1a5a645/README.md#L15) re-implements only its tokenizer and scheduler; running the model on the NPU is left out (lines 15 to 24).

## Scope

This is a review of public documents on the date above, not proof that no such app exists. If you know of an open-source app that generates 1024×1024 images on a Dimensity NPU without root, please [open an issue](../../../issues) and this page will be corrected.
