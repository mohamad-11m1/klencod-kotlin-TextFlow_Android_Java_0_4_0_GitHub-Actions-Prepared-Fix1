# TextFlow 0.3.2 — Capture diagnostics

This build is for diagnosing the actual MediaProjection frame and OCR output.

1. Build and install the APK.
2. Start TextFlow from Quick Settings while a screen with visible English text is open.
3. Find the saved image in Gallery / Photos under Pictures/TextFlowDebug.
4. Check Logcat using tag `TextFlowOCR`.
5. Send the saved capture image and the `TextFlowOCR` log lines.

The diagnostic image may contain anything visible on the captured screen. Review it before sharing.

Current OCR engine is Latin-only. Arabic OCR is not yet included. This build does not bypass FLAG_SECURE or DRM capture restrictions.
