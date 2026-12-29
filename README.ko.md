[English](README.md) | **한국어**

<h1 align="center"><img src="docs/icon.png" alt="" width="44" align="absmiddle" /> Metheus</h1>

<p align="center"><a href="https://t.me/+hIkBf_hlX280NjM1"><img src="https://img.shields.io/badge/Telegram-Metheus-26A5E4?logo=telegram&logoColor=white" alt="텔레그램 그룹"></a></p>

Metheus(예전 이름 Kroma)는 Snapdragon 폰의 NPU로 이미지 생성 모델을 돌리는 안드로이드 앱입니다. 이미지 모델들을 fp16 가중치 그대로 돌릴 수 있고, 더 빠르게 돌리고 싶으면 INT8로 바꿔 쓸 수 있습니다. 프롬프트와 생성한 이미지는 외부로 전송되지 않습니다.

0.13.2는 베타입니다. 확인한 기기가 많지 않으니 문제가 생기면 알려 주세요.

[**Snapdragon용 다운로드**](../../releases/latest) · [**MediaTek용 다운로드**](../../releases/tag/d-v0.3.0) · [**작동 방식**](docs/HOW_IT_WORKS.md) · [**문제 신고**](../../issues)

![Metheus로 만든 이미지](docs/showcase.jpg)

*모두 이 앱으로 생성한 이미지입니다. Krea 2 Turbo 위주이며, Anima Turbo, FLUX.2 Klein 이미지가 섞여 있습니다. 결과는 프롬프트와 설정에 따라 달라집니다.*

## 특징

* fp16 원본이 기본이며, INT8(절반 용량, 더 빠름)이나 Q4로 바꿔 쓸 수 있습니다.
* 최대 2048×2048까지 생성합니다(Krea 2 fp16은 1536×1536, NPU 메모리가 작은 폰은 1408×1408까지).
* Anima Turbo는 1.1이 기본이며, 1.0과 1.2를 골라 쓸 수 있습니다.
* .safetensors·.gguf 파인튠은 폰에서 바로 변환합니다. FLUX.2 VAE도 같은 방법으로 가져와 MOSS-Image와 FLUX.2 Klein에 쓸 수 있습니다.
* LoRA(LoKr·DoRA 포함)는 파일이나 Civitai·Hugging Face 브라우저로 넣으며, 런타임 방식으로 적용합니다(최대 4096랭크, SDXL 512랭크).
* txt2img, img2img, 인페인팅(눌러서 물체를 마스크로 선택), 아웃페인팅, ×2 업스케일, FLUX.2 Klein 참조 편집(최대 3장)을 지원합니다.
* Mage-Flow로 이미지 1~3장을 문장으로 편집합니다. 모든 이미지 모델의 화면에서 쓸 수 있습니다.
* 자주 쓰는 프롬프트 조각을 템플릿으로 저장해 두고, 눌러서 켜고 끄거나 키워드로 불러옵니다.
* YuE2로 스타일과 가사를 넣어 보컬이 있는 곡을 만듭니다.
* 로컬 이미지 API(127.0.0.1:8081)로 SillyTavern 등 폰 안의 다른 앱이 이미지를 요청할 수 있습니다.
* 한·일·중·러 프롬프트를 폰 안에서 영어로 번역하고, Danbooru 태그를 추천합니다.
* 모델을 받은 뒤에는 인터넷 없이 쓸 수 있습니다. 계정도 서버도 없습니다.
* 앱은 영어, 한국어, 중국어 간체·번체, 일본어, 러시아어, 스페인어, 포르투갈어, 독일어, 프랑스어를 지원합니다.

![앱 화면](docs/screens.jpg)

## 모델

모델은 앱 안에서 골라 받을 수 있으며, 받기 전에 용량을 보여 줍니다.

|모델|주 용도|라이선스|
|---|---|---|
|Krea 2 Turbo|실사, 일반 일러스트|Krea 2 Community License|
|Anima Turbo|애니메이션 일러스트|CircleStone Non-Commercial License|
|SDXL Base 1.0|여러 파인튠의 베이스|CreativeML Open RAIL++-M|
|FLUX.2 Klein 4B Turbo|참조 이미지 편집|Apache 2.0|
|FLUX.2 Klein 9B Turbo|더 정확한 참조 이미지 편집|FLUX Non-Commercial License|
|MOSS-Image Turbo|실사, 애니메이션 일러스트|Apache 2.0|
|Z-Image Turbo|실사|Apache 2.0|
|Mage-Flow Edit-Turbo|문장으로 이미지 편집|MIT|
|YuE2|가사가 있는 곡|CC BY-NC 4.0|

## 지원 기기

RAM 12GB 이상인 Snapdragon 폰을 권장하며, RAM 8GB 기기에선 테스트되지 않았습니다. 이미지 모델은 앱의 자체 NPU 엔진인 [Kengine](https://github.com/Pixfanthav/Kengine)으로 돌며, 칩 제조사의 AI 런타임이나 SDK를 쓰지 않습니다.

Snapdragon 8 Gen 5 폰은 8 Elite Gen 5와 같은 엔진으로 시험 지원합니다. 8s Gen 4·8s Gen 3 폰은 INT8 전용 경로로 Anima, MOSS-Image, FLUX.2 Klein, Krea 2를 지원하고, Z-Image(1408×1408까지)와 SDXL INT8은 시험 지원합니다. 7 Gen 4 폰은 같은 INT8 전용 경로로 같은 모델을 시험 지원합니다. 7+ Gen 3 폰은 Anima만 시험 지원합니다. 이 칩들에서는 업스케일·YuE2를 제공하지 않으며, 7+ Gen 3에서는 Z-Image와 SDXL도 제공하지 않습니다. 시험 지원 칩은 아직 실기기에서 확인하지 못했습니다. 써 보신 분은 이미지 생성 여부에 관계없이 설정 → 로그 보내기로 로그를 공유해 주세요.

별도 판인 Metheus-D는 MediaTek Dimensity 9300 시리즈, 9400 시리즈, 9500 시리즈 기기의 NPU에서 Anima Turbo와 FLUX.2 Klein 4B Turbo를 돌립니다(Galaxy 태블릿의 9300+, 9400+, 9500에서 확인). 기술 실증판이며 자세한 내용은 [Metheus-D](README-D.md)를 보세요.

저희가 아는 한, Metheus는 2026년 12월 기준 휴대폰에서 이미지를 생성하는 가장 빠른 안드로이드 앱입니다. 같은 칩에서 같은 모델·크기·스텝으로 비교했을 때 다른 앱들이 공개한 시간보다 빠릅니다([비교](docs/RELATED-WORK.md)).

1024×1024 한 장의 생성 시간입니다.

**fp16**

|칩|해당 폰|Anima 10스텝|Klein 4B 4스텝|Klein 9B 4스텝|MOSS 8스텝|Krea 2 8스텝|SDXL 25스텝|
|---|---|---|---|---|---|---|---|
|Snapdragon 8 Elite Gen 5|Galaxy S26 Ultra 등|20.9초|16.2초|39.4초|43.4초|1분 47.9초|1분 12.2초|
|Snapdragon 8 Elite|Galaxy S25 시리즈 등|28.2초|22.1초|44.3초|1분 0.0초||1분 42초|
|Snapdragon 8 Gen 3|Galaxy S24 Ultra 등|34.6초|27.4초||1분 19.4초|||
|Snapdragon 8 Gen 2|Galaxy S23 시리즈 등|40.8초|34.8초|1분 12.0초|1분 31.7초|3분 27.4초|2분 25초|

**INT8**

|칩|해당 폰|Anima 10스텝|Klein 4B 4스텝|Klein 9B 4스텝|MOSS 8스텝|Krea 2 8스텝|Z-Image 8스텝|
|---|---|---|---|---|---|---|---|
|Snapdragon 8 Elite Gen 5|Galaxy S26 Ultra 등|18.2초|11.8초|23.7초|30.4초|50.9초|33.0초|
|Snapdragon 8 Elite|Galaxy S25 시리즈 등|24.2초|15.6초|27.0초|41.2초||42.2초|
|Snapdragon 8 Gen 3|Galaxy S24 Ultra 등|25.1초|18.1초||49.3초||50.3초|
|Snapdragon 8 Gen 2|Galaxy S23 시리즈 등|32.9초|24.6초|44.7초|1분 4.9초|1분 54.0초||

빈칸은 미측정 항목입니다. 발열이 있으면 더 느려질 수 있습니다. SDXL INT8은 Snapdragon 8 Gen 2에서 25스텝에 1분 48.0초 걸립니다. Z-Image는 텍스트 인코더를 Q8로만 제공하며, 그 상태로 측정했습니다.

YuE2는 곡이 길수록 시간이 크게 늘어납니다. Snapdragon 8 Gen 2(Galaxy S23 Ultra), 32스텝, Q8 기준:

|곡 길이|생성 시간|
|---|---|
|1분|6분 35초|
|2분 7초|17분 51초|
|2분 25초|22분 58초|
|2분 57초|38분 48초|

## 시작하기

1. [APK](../../releases/latest)를 받아 설치합니다.
1. 앱을 열고 언어를 고른 뒤 모델 라이선스에 동의합니다.
1. 받을 모델을 고릅니다. 모델마다 수 GB에서 수십 GB이므로 Wi-Fi에 연결하고 충전기를 꽂아 두는 편이 좋습니다.
1. 프롬프트를 입력하고 생성 버튼을 누릅니다.

## 콘텐츠 필터

모델 라이선스 조건에 따라 콘텐츠 필터를 넣었습니다. 성인 사용자는 설정에서 흐림 처리를 끌 수 있습니다.

## 문제가 생기면

* 설정 → 로그 보내기를 누르면 기기 정보와 시간 기록이 담긴 파일이 만들어집니다. 프롬프트는 들어가지 않습니다. 이 파일을 [Issues](../../issues)나 [텔레그램](https://t.me/+hIkBf_hlX280NjM1)에 올려 주세요.
* 이미지가 깨져 나오면 설정 → 진단 로그를 켜고 같은 이미지를 한 번 더 생성한 뒤 로그 보내기를 해 주세요. 모델의 어느 부분에서 문제가 생겼는지 로그에 남습니다.
* 생성하는 동안에는 앱이 화면을 켜 둡니다. 직접 폰을 잠그면 앱이 느린 코어로 넘어가 속도가 떨어집니다.
* 폰이 뜨겁거나 배터리가 20% 아래로 내려가면 느려집니다.

## 크레딧

Metheus는 아래 모델과 도구를 바탕으로 만들었습니다. 전체 목록과 라이선스 전문은 `app/src/main/assets/`의 `NOTICE.txt`, `*_LICENSE.txt`, `THIRD_PARTY.txt`에서 볼 수 있습니다.

* [Krea 2 Turbo](https://krea.ai/krea-2-licensing), Krea.ai
* [Anima](https://huggingface.co/circlestone-labs/Anima), CircleStone Labs (NVIDIA Cosmos 기반)
* [SDXL 1.0](https://huggingface.co/stabilityai/stable-diffusion-xl-base-1.0), Stability AI / 텍스트 인코더: CLIP(OpenAI), OpenCLIP(LAION) / fp16 VAE 수정: Ollin Boer Bohan
* [FLUX.2 Klein](https://huggingface.co/black-forest-labs), Black Forest Labs
* [MOSS-Image](https://huggingface.co/OpenMOSS-Team), OpenMOSS Team / [HaDeS MOSS Turbo](https://github.com/Devildonia/HaDeS-MOSS-Suite), HaDeS
* [Mage-Flow](https://huggingface.co/Comfy-Org/Mage-Flow), Microsoft, Comfy-Org 배포본 / MOSS-Image 캐릭터 참조: [SnapRef Moss v4](https://huggingface.co/0ppxnhximxr/SnapRef-Moss-v4), ArcAnima
* [Z-Image](https://huggingface.co/Tongyi-MAI/Z-Image-Turbo), Tongyi-MAI / VAE: [FLUX.1 오토인코더](https://huggingface.co/black-forest-labs/FLUX.1-schnell), Black Forest Labs
* [YuE2](https://huggingface.co/m-a-p), M-A-P
* 텍스트 인코더: [Qwen3, Qwen3-VL, Qwen3.5](https://huggingface.co/Qwen), Alibaba Cloud / VAE: [Qwen-Image VAE](https://huggingface.co/Qwen/Qwen-Image), Alibaba Cloud
* [PLaMo 3 Translate](https://huggingface.co/pfnet/plamo-3-translate-0.8b-GGUF), Preferred Networks (Built with PLaMo) / [EmbeddingGemma 2](https://huggingface.co/onnx-community/embeddinggemma-2-ONNX), Google / 태그 목록: [danbooru_wikis_full](https://huggingface.co/datasets/deepghs/danbooru_wikis_full), deepghs
* [Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN), Xintao Wang / [nsfw_image_detection](https://huggingface.co/Falconsai/nsfw_image_detection), Falconsai / [MobileSAM](https://github.com/ChaoningZhang/MobileSAM), Qualcomm AI Hub 변환본
* [ComfyUI](https://github.com/comfyanonymous/ComfyUI): 샘플러와 노이즈 스케줄 코드
* [llama.cpp / ggml](https://github.com/ggml-org/llama.cpp), [yue2.cpp](https://github.com/ServeurpersoCom/yue2.cpp), [ONNX Runtime](https://github.com/microsoft/onnxruntime)

## 빌드

[docs/BUILDING.md](docs/BUILDING.md)를 보세요. NPU 엔진은 다른 저장소인 [Kengine](https://github.com/Pixfanthav/Kengine)에서 개발합니다.

## 라이선스

앱은 GPL-3.0 라이선스를 따릅니다(`LICENSE`, `LICENSE.NOTE.md`). 모델은 저마다 라이선스가 따로 있으며, 전문은 `app/src/main/assets/`의 `NOTICE.txt`와 `*_LICENSE.txt`에 있습니다. Anima, FLUX.2 Klein 9B, YuE2는 비상업 용도로만 쓸 수 있습니다. Metheus는 독립 프로젝트로, 위 모델의 제작사가 만들거나 보증한 앱이 아닙니다.

Snapdragon은 Qualcomm Incorporated의 상표입니다. Metheus는 Qualcomm과 제휴 관계가 없으며 Qualcomm의 보증을 받지 않았습니다. MediaTek과 Dimensity는 MediaTek Inc.의 상표입니다. Metheus는 MediaTek과 제휴 관계가 없으며 MediaTek의 보증을 받지 않았습니다.

개발 과정에 AI가 사용되었습니다.
