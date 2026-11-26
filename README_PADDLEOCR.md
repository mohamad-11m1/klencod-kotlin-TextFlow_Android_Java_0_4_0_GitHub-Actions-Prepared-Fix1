# TextFlow 0.4.0 — PaddleOCR Arabic/English

## SDK integration
- The complete official PaddleOCR Android SDK source from `deploy/ppocr-android/ppocr-sdk` is included locally as `:ppocr-sdk`.
- Gradle no longer downloads SDK source files while evaluating `settings.gradle`.
- The SDK is configured as a local Android library module and uses ONNX Runtime Android 1.21.1, OpenCV 4.5.3, and Kotlin coroutines 1.9.0.

## Model storage and first run
- ONNX model files are downloaded at runtime into the app-private directory `files/textflow-ocr-models/`; they are not stored in the project assets and are not packaged into the APK.
- Detection and recognition ONNX files are SHA-256 verified after download.
- The recognition YAML configuration is stored alongside the recognition model.
- An internet connection is required the first time OCR initializes. Later runs reuse the downloaded files.
- The SDK integration was extended to accept absolute app-private model/config file paths while retaining its original asset-path behavior.

## Recognition
- Arabic/English line recognition uses the PP-OCRv5 Arabic mobile recognition model.
- Text detection uses a PP-OCRv5 mobile detector ONNX conversion.
- Selection remains line-level, not individual words.
- Existing screen capture, Quick Settings tile, overlay selection, copy and close flows are retained.

## Build
- JDK 17 is required.
- Gradle resolves the Maven dependencies from Google Maven Central.
- No model or SDK source download is performed during Gradle settings evaluation. Model download happens in-app when OCR is initialized.

## Limitations
- OCR quality depends on text size, contrast, and image quality.
- Android secure/DRM surfaces are not bypassed; screen capture remains subject to Android's system consent and platform restrictions.
