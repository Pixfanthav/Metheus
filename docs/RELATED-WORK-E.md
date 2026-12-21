# Metheus-E compared with other apps

Review date: **21 December 2026**.

This page backs the claim in the [Metheus-E page](../README-E.md): as far as we know, Metheus-E is the first app from outside the phone maker, and the first open-source app, that generates images on the NPU of the phones it supports.

## How the review is made

* Only public documents are used: each app's README at a fixed commit, or the maker's support page, as it is written there.
* An app counts if its documents say that it generates images on the NPU of the phones listed on the [Metheus-E page](../README-E.md#supported-phones).

## Apps reviewed

|App|License|Where it generates images on the phones Metheus-E supports|Source|
|---|---|---|---|
|Metheus-E|GPL-3.0 with a linking exception|NPU|[Metheus-E page](../README-E.md)|
|Local Dream|CC BY-NC 4.0|CPU or GPU (its NPU path is for Snapdragon only)|[README, lines 5, 21 to 24](https://github.com/xororz/local-dream/blob/00951649851e83544dea43512686a41d3a9c3820/README.md#L21)|
|Off Grid|MIT|CPU (its NPU path is for Snapdragon only)|[README, line 100](https://github.com/off-grid-ai/OGAM/blob/8ec6f408f458b7a110522ac5c7639bafaba9c14b/README.md#L100)|
|SDAI|AGPL-3.0|CPU, GPU (OpenCL, Vulkan), or a device that Android picks through NNAPI (see below)|[README, lines 78 to 83, 139, 233](https://github.com/ShiftHackZ/SDAI-KMP/blob/83f38992e623d2d1f510365a387a29aa0993e2b1/README.md#L78)|
|MNN Chat|Apache-2.0|CPU or GPU (OpenCL)|[diffusion README, lines 24, 49](https://github.com/alibaba/MNN/blob/5da9dca341b3629d2199a9c4bbd2f2350aa60ade/transformers/diffusion/README.md#L24)|
|Stable Diffusion On Device (Xiaomi)|MIT|CPU (its NPU branch is for Snapdragon only)|[README, lines 16 to 21, 57 to 60](https://github.com/XiaoMi/StableDiffusionOnDevice/blob/65f09ae58a7c4a4c14aaeaaeaf5f5376a72f8b74/README.md#L16)|
|NPU Image Studio|GPL-3.0|CPU (its NPU path is for Dimensity only)|[README, line 45](https://github.com/kumarsaransh55/NPU-Image-Studio/blob/f20675d3f1ed5bbe978079c72e7b1c744d9363b6/README.md#L45)|
|LLM Hub|PolyForm Noncommercial|GPU or CPU (its NPU paths are for Snapdragon, Dimensity and Tensor)|[README, lines 76, 131 and 132](https://github.com/timmyy123/LLM-Hub/blob/0cfe01f308fd054307febf0b8980ea86e8db0639/README.md#L131)|
|EdgeFusion (research paper, CVPR 2024 workshop)|no app and no source code found|512×512 on the NPU of an earlier phone of the same maker, in a research setting|[arXiv 2404.11925](https://arxiv.org/abs/2404.11925)|
|The phone maker's Creative studio (formerly Drawing assist)|built into the phone|on the maker's server: the sketch is sent to a server, and a network connection and an account are needed|[support page](https://www.samsung.com/uk/support/mobile-devices/how-to-use-creative-studio-drawing-assist-on-the-samsung-galaxy-device/)|

## Notes

* **SDAI and NNAPI.** SDAI's ONNX Runtime path has an optional NNAPI setting that lets Android choose "accelerator and CPU devices" for the model (README, line 233). Which device runs the model is then decided by the phone's system, and the README does not say that the NPU of these phones runs it.
* **EdgeFusion.** A research paper that generated 512×512 images on this kind of NPU in under a second. It is a result in a paper, not an app that people can install, and we found no published code for it. Metheus-E generates 1024×1024 images as an app, with its source published.
* **Open source.** Local Dream (CC BY-NC 4.0) and LLM Hub (PolyForm Noncommercial) publish their source, but their licenses are not open-source licenses, because they forbid commercial use.

## Scope

This is a review of public documents on the date above, not proof that no such app exists. If you know of an app from outside the phone maker that generates images on the NPU of these phones, please [open an issue](../../../issues) and this page will be corrected.
