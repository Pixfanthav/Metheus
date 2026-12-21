[Metheus](README.md) | **Metheus-D**

<h1 align="center">Metheus-D</h1>

Metheus-D is an Android app that generates images on the NPU of MediaTek Dimensity devices. It is the Dimensity edition of [Metheus](README.md). It runs without root, as an ordinary app. Prompts and generated images are never sent outside the device.

As far as we know, as of December 2026, Metheus-D is the first open-source app that generates 1024×1024 images on a Dimensity NPU without root ([comparison](docs/RELATED-WORK-D.md)).

Metheus-D is a technical demonstration. It offers fewer models than Metheus, it has been checked on only a few devices, and updates are not promised.

[**Download the APK**](../../releases/tag/d-v0.1.1) · [**Source code**](https://github.com/Pixfanthav/Metheus-D) · [**Report a problem**](../../issues) · [**Comparison with other apps**](docs/RELATED-WORK-D.md)

## Features

* Anima Turbo and FLUX.2 Klein 4B Turbo, with their fp16 weights as they are.
* The model is prepared for the NPU on the device itself, once. This adds up to about half a minute to the first picture.
* Pictures up to 1024×1024.
* After the models are downloaded, the app works without internet. No account, no server.

## Supported chips

So far Metheus-D has been checked on Galaxy tablets only, with the Dimensity 9300+, 9400+ and 9500.

|Chip|Example devices|Anima|Klein 4B|
|---|---|---|---|
|Dimensity 9300 series|Galaxy Tab S10+, S10 Ultra|works|works|
|Dimensity 9400 series|Galaxy Tab S11, S11 Ultra|works|works|
|Dimensity 9500 series|Galaxy Tab S12+, S12 Ultra|works|works|

Other Dimensity chips, and devices from other makers, are not tested. If you try one, please share the log (see below), whether or not an image was generated.

## Speed

Time for one 1024×1024 image, 4 steps, fp16, measured in the app:

|Chip|Anima|Klein 4B|
|---|---|---|
|Dimensity 9500|1 min 7 s (7.5 s per step)|1 min 56 s (15.6 s per step)|
|Dimensity 9400+|1 min 36 s (13.0 s per step)|2 min 39 s (21 s per step)|

More chips will be added as they are measured.

## How it works

* The image model runs on the NPU through the device's own NPU runtime, which the app opens at run time. No vendor library is included in the APK.
* The engine is in [Metheus-D](https://github.com/Pixfanthav/Metheus-D), in `app/src/d/cpp`. The text encoder and the VAE run on the CPU for now; for Anima on Dimensity 9500, about half of the time is the VAE.

## When something goes wrong

Settings → Send the log creates a file with the device information and the timings. Your prompt is not in it. Post the file in [Issues](../../issues) and write "Metheus-D" in the title.

## License

The app is under the GPL-3.0 license; its source code is in [Metheus-D](https://github.com/Pixfanthav/Metheus-D). The models have their own licenses, listed in [Metheus](README.md#license). Anima may be used for non-commercial purposes only.

MediaTek and Dimensity are trademarks of MediaTek Inc. Metheus-D is not affiliated with MediaTek and is not endorsed by MediaTek.

AI was used during development.
