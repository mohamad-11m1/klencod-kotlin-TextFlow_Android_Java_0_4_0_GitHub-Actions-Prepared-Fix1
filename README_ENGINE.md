# TextFlow Engine milestone 0.2.0

Added:
- ML Kit Latin text-recognition dependency.
- Editable/selectable OCR result area.
- Copy-to-clipboard action.
- Explicit status describing the current capture pipeline limitation.

Important:
This milestone is **not yet end-to-end screen OCR**. The capture permission is requested, but the granted MediaProjection is not yet transferred into a foreground service and the captured frame is not yet fed to `recognizeBitmap`. This is required because the user must return to the educational app before its screen can be captured. Arabic OCR is also not included in this milestone; ML Kit's bundled Latin recognizer does not provide Arabic recognition.

Next required engineering steps:
1. Add a foreground service with `foregroundServiceType="mediaProjection"` and the matching permission.
2. Transfer the MediaProjection result code/data to that service, finish the consent activity, then capture a frame after the underlying app resumes.
3. Add Arabic OCR (Tesseract + ara traineddata) and map word bounding boxes to touch selection.
4. Add a genuine overlay selection layer and reliable stop/close lifecycle.

Do not describe this milestone as finished OCR or Arabic support.
