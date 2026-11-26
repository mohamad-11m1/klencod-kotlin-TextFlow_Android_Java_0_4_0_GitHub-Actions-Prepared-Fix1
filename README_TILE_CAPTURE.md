# TextFlow 0.3.1 — OCR retry and selection fix

## Fixes in this build
- Waits 1.2 seconds after starting MediaProjection before evaluating the first frame, allowing the consent Activity to close and the destination app to redraw.
- Does not permanently accept the first frame as the only frame.
- Retries OCR on later frames when the frame is blank or contains no recognized word boxes.
- Shows the selection overlay only after OCR returns actual word bounding boxes.
- Limits retries to avoid running OCR indefinitely on an unsupported/blank screen.
- Improves drag selection by sampling the finger path, reducing missed words during fast swipes.
- Closes the ML Kit recognizer and capture resources when the session ends.

## Current limitations
- ML Kit is still configured with its Latin recognizer. Arabic OCR is NOT included in this build.
- This remains a one-shot OCR selection overlay after a usable frame is recognized; it is not continuous live translation.
- Android's MediaProjection consent is still required for each session.
- Secure/DRM-protected screens may remain blank or unavailable. TextFlow does not bypass screen-capture protections.

## Test
1. Install/build the APK.
2. Grant Display over other apps permission.
3. Open a screen containing visible English text.
4. Tap the TextFlow Quick Settings tile and approve Android's capture prompt.
5. Wait briefly for the OCR result, then swipe across the detected words and tap Copy.


## 0.3.3 — Background launch fix
- Quick Settings launches CaptureActivity in an isolated empty-affinity task.
- The transient activity is excluded from recents and removed after consent.
- This is intended to return directly to the app that was underneath Quick Settings, rather than resuming TextFlow MainActivity.
- Android's MediaProjection consent dialog remains mandatory; TextFlow's home screen is not part of the capture workflow.
