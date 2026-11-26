# TextFlow — GitHub Actions build

This project is configured to build a debug APK using GitHub Actions.

## Build
1. Upload the contents of this project to a GitHub repository (the project root must contain `settings.gradle`, `build.gradle`, `app/`, and `ppocr-sdk/`).
2. Push to `main` or `master`, or open **Actions → Android Debug APK → Run workflow**.
3. Wait for the workflow to finish.
4. Download the `TextFlow-0.4.0-debug` artifact from the workflow run.

## Build environment
- JDK 17
- Gradle 8.9
- Android SDK Platform 35
- Android Build Tools 35.0.0

## Notes
- The workflow builds a debug APK, not a signed release APK.
- PaddleOCR ONNX models are downloaded by the app at runtime; they are not bundled into the APK.
- The first OCR initialization requires internet access on the Android device.
- No signing key or GitHub secret is required for this debug build.
