[Metheus](README.md) | **Metheus-E**

<h1 align="center">Metheus-E</h1>

Metheus-E is an Android app that generates images on the NPU built into the phones listed below. It is an edition of [Metheus](README.md). It runs without root, as an ordinary app. Prompts and generated images are never sent outside the phone.

As far as we know, as of December 2026, Metheus-E is the first app from outside the phone maker, and the first open-source app, that generates images on the NPU of these phones ([comparison](docs/RELATED-WORK-E.md)).

Metheus-E is a technical demonstration. It offers fewer models than Metheus, it has been checked on only a few phones, and updates are not promised.

[**Download the APK**](../../releases/tag/e-v0.1.1) · [**Source code**](https://github.com/Pixfanthav/Metheus-E) · [**Report a problem**](../../issues) · [**Comparison with other apps**](docs/RELATED-WORK-E.md)

## Features

* Anima Turbo and FLUX.2 Klein 4B Turbo, with their fp16 weights as they are.
* The model is prepared for the phone's NPU on the phone itself, once, right after the download. This takes a few minutes; later pictures start right away.
* Pictures up to 1024×1024.
* After the models are downloaded, the app works without internet. No account, no server.

## Supported phones

|Phone|Model number|Anima|Klein 4B|
|---|---|---|---|
|Galaxy S26, S26+|SM-S942N, SM-S947N|works|works|
|Galaxy Z Flip8|SM-F776B, SM-F776N|works|works|
|Galaxy Z Flip7|SM-F766N|works|works|
|Galaxy S26 FE|SM-S741N|expected to work, not checked yet|expected to work, not checked yet|

Other model numbers of these phones have not been checked. Phones that are not in this table are not supported by this edition; many of them are supported by [Metheus](README.md#supported-phones) itself. If you try one of the phones above, please share the log (see below), whether or not an image was generated.

## Speed

Time for one 1024×1024 image, 4 steps, fp16, measured in the app after the first picture:

|Phone|Anima|Klein 4B|
|---|---|---|
|Galaxy Z Flip8|50 s (8.5 to 9.3 s per step)|1 min 44 s|
|Galaxy Z Flip7|56 s (11.4 to 11.9 s per step)|about 1 min 50 s (20 s per step)|

More phones will be added as they are measured.

## How it works

* The image model runs on the NPU through the phone's own NPU runtime, which the app opens at run time.
* The engine is in [Metheus-E](https://github.com/Pixfanthav/Metheus-E), in `app/src/e/native`. The text encoder runs on the CPU.

## When something goes wrong

Settings → Send the log creates a file with the device information and the timings. Your prompt is not in it. Post the file in [Issues](../../issues) and write "Metheus-E" in the title.

## License

The app is under the GPL-3.0 license with a linking exception for the phone's NPU runtime libraries; its source code is in [Metheus-E](https://github.com/Pixfanthav/Metheus-E). The models have their own licenses, listed in [Metheus](README.md#license). Anima may be used for non-commercial purposes only.

AI was used during development.
