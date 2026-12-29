**English** | [한국어](README.ko.md)

<h1 align="center"><img src="docs/icon.png" alt="" width="44" align="absmiddle" /> Metheus</h1>

<p align="center"><a href="https://t.me/+hIkBf_hlX280NjM1"><img src="https://img.shields.io/badge/Telegram-Metheus-26A5E4?logo=telegram&logoColor=white" alt="Telegram group"></a></p>

Metheus (formerly Kroma) is an Android app that runs image generation models on the NPU of Snapdragon phones. It can run the image models with their fp16 weights as they are, or in INT8 when you want them faster. Prompts and generated images are never sent outside the phone.

0.13.2 is a beta: it has been checked on only a few phones, so please report what goes wrong.

[**Download for Snapdragon**](../../releases/latest) · [**Download for MediaTek**](../../releases/tag/d-v0.3.1) · [**Download for some Galaxy phones**](README-E.md) · [**How it works**](docs/HOW_IT_WORKS.md) · [**Report a problem**](../../issues)

![Images made with Metheus](docs/showcase.jpg)

*All images generated with this app. Mostly Krea 2 Turbo, with some Anima Turbo and FLUX.2 Klein images mixed in. Results vary with the prompt and the settings.*

## Features

* The original fp16 weights are the default; INT8 (half the size, faster) or Q4 are there to switch to.
* Pictures up to 2048×2048 (Krea 2 in fp16 up to 1536×1536; phones with less NPU memory up to 1408×1408).
* Anima Turbo comes in 1.1 by default, with 1.0 and 1.2 to choose from.
* .safetensors and .gguf fine-tunes are converted on the phone. A FLUX.2 VAE can be brought in the same way for MOSS-Image and FLUX.2 Klein.
* LoRAs (LoKr and DoRA included) come from a file or the Civitai and Hugging Face browsers, and are applied at run time (rank up to 4096, 512 for SDXL).
* txt2img, img2img, inpainting (a tap picks a thing for the mask), outpainting, ×2 upscale, and FLUX.2 Klein editing with up to 3 reference images.
* Mage-Flow edits 1 to 3 pictures from an instruction, on the screen of every picture model.
* Prompt templates: pieces of prompt you save, switched on and off with a tap or called with a keyword.
* YuE2 makes songs with vocals from a style and lyrics.
* A local picture API (127.0.0.1:8081) lets SillyTavern and other apps on the phone ask for pictures.
* Korean, Japanese, Chinese and Russian prompts are translated to English on the phone, and Danbooru tags are suggested.
* After the models are downloaded, the app works without internet. No account, no server.
* The app is available in English, Korean, Simplified and Traditional Chinese, Japanese, Russian, Spanish, Portuguese, German and French.

![The app](docs/screens.jpg)

## Models

You choose the models to download inside the app, and it shows the size before downloading.

|Model|Good for|License|
|---|---|---|
|Krea 2 Turbo|photorealism, general illustration|Krea 2 Community License|
|Anima Turbo|anime illustration|CircleStone Non-Commercial License|
|SDXL Base 1.0|the base of many fine-tunes|CreativeML Open RAIL++-M|
|FLUX.2 Klein 4B Turbo|editing with reference images|Apache 2.0|
|FLUX.2 Klein 9B Turbo|more accurate editing with reference images|FLUX Non-Commercial License|
|MOSS-Image Turbo|photorealism, anime illustration|Apache 2.0|
|Z-Image Turbo|photorealism|Apache 2.0|
|Mage-Flow Edit-Turbo|editing a picture from an instruction|MIT|
|YuE2|songs with lyrics|CC BY-NC 4.0|

## Supported phones

A Snapdragon phone with 12 GB of RAM or more is recommended; phones with 8 GB have not been tested. The image models run on the app's own NPU engine, [Kengine](https://github.com/Pixfanthav/Kengine), without a chip maker's AI runtime or SDK.

Snapdragon 8 Gen 5 phones have trial support on the same engine as the 8 Elite Gen 5. 8s Gen 4 and 8s Gen 3 phones are supported on an INT8-only path for Anima, MOSS-Image, FLUX.2 Klein and Krea 2, and have trial support for Z-Image up to 1408×1408 and for SDXL in INT8. 7 Gen 4 phones have trial support for the same models on the same path. 7+ Gen 3 phones have trial support for Anima only. The upscaler and YuE2 are not offered on these chips, and Z-Image and SDXL are not offered on 7+ Gen 3. The trial chips have not been confirmed on a real phone yet. If you try one, please share the log with Settings → Send the log, whether or not an image was generated.

Metheus-D, a separate edition, runs Anima Turbo and FLUX.2 Klein 4B Turbo on the NPU of MediaTek Dimensity 9300 series, 9400 series and 9500 series devices (checked on Galaxy tablets with the 9300+, 9400+ and 9500). It is a technical demonstration: see [Metheus-D](README-D.md).

Metheus-E, another separate edition, runs Anima Turbo and FLUX.2 Klein 4B Turbo on the NPU of the Galaxy S26, S26+, Z Flip8, Z Flip7 and S26 FE. It is a technical demonstration: see [Metheus-E](README-E.md).

As far as we know, Metheus is the fastest Android app for generating images on a phone as of December 2026: for the same model, size and steps on the same chip, it is faster than the times other apps publish ([comparison](docs/RELATED-WORK.md)).

Time for one 1024×1024 image:

**fp16**

|Chip|Example phones|Anima, 10 steps|Klein 4B, 4 steps|Klein 9B, 4 steps|MOSS, 8 steps|Krea 2, 8 steps|SDXL, 25 steps|
|---|---|---|---|---|---|---|---|
|Snapdragon 8 Elite Gen 5|Galaxy S26 Ultra etc.|20.9 s|16.2 s|39.4 s|43.4 s|1 min 47.9 s|1 min 12.2 s|
|Snapdragon 8 Elite|Galaxy S25 series etc.|28.2 s|22.1 s|44.3 s|1 min 0.0 s||1 min 42 s|
|Snapdragon 8 Gen 3|Galaxy S24 Ultra etc.|34.6 s|27.4 s||1 min 19.4 s|||
|Snapdragon 8 Gen 2|Galaxy S23 series etc.|40.8 s|34.8 s|1 min 12.0 s|1 min 31.7 s|3 min 27.4 s|2 min 25 s|

**INT8**

|Chip|Example phones|Anima, 10 steps|Klein 4B, 4 steps|Klein 9B, 4 steps|MOSS, 8 steps|Krea 2, 8 steps|Z-Image, 8 steps|
|---|---|---|---|---|---|---|---|
|Snapdragon 8 Elite Gen 5|Galaxy S26 Ultra etc.|18.2 s|11.8 s|23.7 s|30.4 s|50.9 s|33.0 s|
|Snapdragon 8 Elite|Galaxy S25 series etc.|24.2 s|15.6 s|27.0 s|41.2 s||42.2 s|
|Snapdragon 8 Gen 3|Galaxy S24 Ultra etc.|25.1 s|18.1 s||49.3 s||50.3 s|
|Snapdragon 8 Gen 2|Galaxy S23 series etc.|32.9 s|24.6 s|44.7 s|1 min 4.9 s|1 min 54.0 s||

Blank cells were not measured. Heat can make it slower. SDXL in INT8 takes 1 min 48.0 s for 25 steps on the Snapdragon 8 Gen 2. Z-Image was measured with its text encoder in Q8, the only form it comes in.

YuE2 takes much longer for a longer song. Times on a Snapdragon 8 Gen 2 (Galaxy S23 Ultra), 32 steps, Q8:

|Song length|Time|
|---|---|
|1 min|6 min 35 s|
|2 min 7 s|17 min 51 s|
|2 min 25 s|22 min 58 s|
|2 min 57 s|38 min 48 s|

## Getting started

1. Download the [APK](../../releases/latest) and install it.
1. Open the app, pick a language and agree to the model licenses.
1. Choose the models to download. Each model is several GB to tens of GB, so it is best to connect to Wi-Fi and plug in a charger.
1. Type a prompt and press Generate.

## Content filter

A content filter is included, as the model licenses require. Adults can turn off the blur in Settings.

## When something goes wrong

* Settings → Send the log creates a file with the device information and the timings. Your prompt is not in it. Post the file in [Issues](../../issues) or the [Telegram group](https://t.me/+hIkBf_hlX280NjM1).
* If images come out broken, turn on Settings → Diagnosis log, generate the same image once more, then Send the log. The log then shows which part of the model went wrong.
* The app keeps the screen on while it generates. If you lock the phone yourself, the app is moved to the slow cores and gets slower.
* If the phone is hot or the battery is below 20 %, it runs slower.

## Credits

Metheus is built on these models and tools. The full list and the complete license texts are in `NOTICE.txt`, `*_LICENSE.txt` and `THIRD_PARTY.txt` in `app/src/main/assets/`.

* [Krea 2 Turbo](https://krea.ai/krea-2-licensing), Krea.ai
* [Anima](https://huggingface.co/circlestone-labs/Anima), CircleStone Labs (built on NVIDIA Cosmos)
* [SDXL 1.0](https://huggingface.co/stabilityai/stable-diffusion-xl-base-1.0), Stability AI / text encoders: CLIP (OpenAI), OpenCLIP (LAION) / fp16 VAE fix: Ollin Boer Bohan
* [FLUX.2 Klein](https://huggingface.co/black-forest-labs), Black Forest Labs
* [MOSS-Image](https://huggingface.co/OpenMOSS-Team), OpenMOSS Team / [HaDeS MOSS Turbo](https://github.com/Devildonia/HaDeS-MOSS-Suite), HaDeS
* [Mage-Flow](https://huggingface.co/Comfy-Org/Mage-Flow), Microsoft, from the files Comfy-Org publishes / character reference for MOSS-Image: [SnapRef Moss v4](https://huggingface.co/0ppxnhximxr/SnapRef-Moss-v4), ArcAnima
* [Z-Image](https://huggingface.co/Tongyi-MAI/Z-Image-Turbo), Tongyi-MAI / VAE: [FLUX.1 autoencoder](https://huggingface.co/black-forest-labs/FLUX.1-schnell), Black Forest Labs
* [YuE2](https://huggingface.co/m-a-p), M-A-P
* Text encoders: [Qwen3, Qwen3-VL, Qwen3.5](https://huggingface.co/Qwen), Alibaba Cloud / VAE: [Qwen-Image VAE](https://huggingface.co/Qwen/Qwen-Image), Alibaba Cloud
* [PLaMo 3 Translate](https://huggingface.co/pfnet/plamo-3-translate-0.8b-GGUF), Preferred Networks (Built with PLaMo) / [EmbeddingGemma 2](https://huggingface.co/onnx-community/embeddinggemma-2-ONNX), Google / tag list: [danbooru_wikis_full](https://huggingface.co/datasets/deepghs/danbooru_wikis_full), deepghs
* [Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN), Xintao Wang / [nsfw_image_detection](https://huggingface.co/Falconsai/nsfw_image_detection), Falconsai / [MobileSAM](https://github.com/ChaoningZhang/MobileSAM), in Qualcomm AI Hub's export
* [ComfyUI](https://github.com/comfyanonymous/ComfyUI): sampler and noise schedule code
* [llama.cpp / ggml](https://github.com/ggml-org/llama.cpp), [yue2.cpp](https://github.com/ServeurpersoCom/yue2.cpp), [ONNX Runtime](https://github.com/microsoft/onnxruntime)

## Build

See [docs/BUILDING.md](docs/BUILDING.md). The NPU engine is developed in a separate repository, [Kengine](https://github.com/Pixfanthav/Kengine).

## License

The app is under the GPL-3.0 license (`LICENSE`, `LICENSE.NOTE.md`). Each model has its own license; the full texts are in `NOTICE.txt` and `*_LICENSE.txt` in `app/src/main/assets/`. Anima, FLUX.2 Klein 9B and YuE2 may be used for non-commercial purposes only. Metheus is an independent project, not made or endorsed by the makers of the models above.

Snapdragon is a trademark of Qualcomm Incorporated. Metheus is not affiliated with Qualcomm and is not endorsed by Qualcomm. MediaTek and Dimensity are trademarks of MediaTek Inc. Metheus is not affiliated with MediaTek and is not endorsed by MediaTek.

AI was used during development.
