package com.textflow.app;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.content.ContentValues;
import android.provider.MediaStore;
import android.os.Environment;
import android.util.Log;
import java.io.OutputStream;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.annotation.Nullable;

import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";

    private static volatile boolean running = false;
    private static final int MAX_OCR_ATTEMPTS = 12;
    private static final long OCR_INTERVAL_MS = 900L;
    private static final long FIRST_FRAME_DELAY_MS = 1200L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private HandlerThread captureThread;
    private Handler captureHandler;
    private OverlaySelectionView overlay;
    private WindowManager windowManager;
    private volatile boolean ocrReady = false;

    // Accessed on the capture thread except where noted.
    private volatile boolean processingFrame = false;
    private volatile boolean overlayShown = false;
    private volatile boolean shuttingDown = false;
    private long lastOcrTime = 0L;
    private int ocrAttempts = 0;
    private boolean debugFrameSaved = false;

    public static boolean isRunning() { return running; }

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification n = new Notification.Builder(this, "textflow_capture")
            .setContentTitle("TextFlow يعمل")
            .setContentText("جارٍ قراءة الشاشة والبحث عن النص")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .build();
        startForeground(41, n);
        running = true;
        PaddleOcrBridge.initialize(this,
            () -> {
                ocrReady = true;
                Log.i("TextFlowPaddle", "PaddleOCR_READY Arabic+English line OCR");
            },
            error -> {
                Log.e("TextFlowPaddle", "PaddleOCR_INIT_FAILED: " + error);
                Toast.makeText(this, "تعذر تجهيز محرك OCR: " + error,
                    Toast.LENGTH_LONG).show();
            });
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }

        int code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent data = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if (code != Activity.RESULT_OK || data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            MediaProjectionManager manager =
                (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(code, data);
            if (projection == null) {
                stopSelf();
                return START_NOT_STICKY;
            }

            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() {
                    stopSelf();
                }
            }, mainHandler);

            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            ((android.view.WindowManager)getSystemService(WINDOW_SERVICE))
                .getDefaultDisplay().getRealMetrics(metrics);

            int width = metrics.widthPixels;
            int height = metrics.heightPixels;
            int density = metrics.densityDpi;

            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3);
            captureThread = new HandlerThread("TextFlowCapture");
            captureThread.start();
            captureHandler = new Handler(captureThread.getLooper());
            reader.setOnImageAvailableListener(this::processNextFrame, captureHandler);

            // The consent Activity must disappear and the destination app must redraw
            // before the first frame is evaluated. The old code processed the consent/
            // transition frame once and permanently stopped looking for text.
            captureHandler.postDelayed(() -> {
                if (shuttingDown || projection == null || reader == null) return;
                try {
                    display = projection.createVirtualDisplay(
                        "TextFlowDisplay",
                        width,
                        height,
                        density,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        reader.getSurface(),
                        null,
                        captureHandler
                    );
                } catch (Exception e) {
                    mainHandler.post(() -> {
                        Toast.makeText(this, "تعذر بدء التقاط الشاشة", Toast.LENGTH_LONG).show();
                        stopSelf();
                    });
                }
            }, FIRST_FRAME_DELAY_MS);

        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void processNextFrame(ImageReader source) {
        if (shuttingDown || overlayShown || processingFrame || !ocrReady) return;

        long now = SystemClock.elapsedRealtime();
        if (now - lastOcrTime < OCR_INTERVAL_MS) return;

        Image image = null;
        try {
            image = source.acquireLatestImage();
            if (image == null) return;

            lastOcrTime = now;
            processingFrame = true;

            Image.Plane plane = image.getPlanes()[0];
            ByteBuffer buffer = plane.getBuffer();
            int pixelStride = plane.getPixelStride();
            int rowStride = plane.getRowStride();
            int rowPadding = rowStride - pixelStride * image.getWidth();
            int paddedWidth = image.getWidth() + Math.max(0, rowPadding / pixelStride);

            Bitmap padded = Bitmap.createBitmap(
                paddedWidth, image.getHeight(), Bitmap.Config.ARGB_8888);
            buffer.rewind();
            padded.copyPixelsFromBuffer(buffer);

            Bitmap bitmap = Bitmap.createBitmap(
                padded, 0, 0, image.getWidth(), image.getHeight());
            padded.recycle();

            int imageWidth = image.getWidth();
            int imageHeight = image.getHeight();
            image.close();
            image = null;

            mainHandler.post(() -> recognize(bitmap, imageWidth, imageHeight));

        } catch (Exception e) {
            processingFrame = false;
            if (image != null) image.close();
        }
    }

    private void recognize(Bitmap bitmap, int imageWidth, int imageHeight) {
        if (shuttingDown || !ocrReady) {
            bitmap.recycle();
            processingFrame = false;
            return;
        }
        if (!debugFrameSaved) {
            debugFrameSaved = true;
            saveDiagnosticFrame(bitmap);
        }
        PaddleOcrBridge.recognize(bitmap, lines -> {
            bitmap.recycle();
            processingFrame = false;
            if (shuttingDown || overlayShown) return;
            StringBuilder detectedText = new StringBuilder();
            for (PaddleTextLine line : lines) {
                if (detectedText.length() < 1200) detectedText.append(line.getText()).append(" | ");
            }
            Log.i("TextFlowOCR", "PADDLE_RESULT lines=" + lines.size()
                + " image=" + imageWidth + "x" + imageHeight + " text=" + detectedText);
            if (!lines.isEmpty()) {
                overlayShown = true;
                if (reader != null) reader.setOnImageAvailableListener(null, null);
                showSelection(lines, imageWidth, imageHeight);
                return;
            }
            ocrAttempts++;
            Log.w("TextFlowOCR", "PaddleOCR found no text on attempt " + ocrAttempts);
            if (ocrAttempts >= MAX_OCR_ATTEMPTS) {
                Toast.makeText(this,
                    "لم يتم العثور على أسطر نصية. افحص الصورة المحفوظة في Pictures/TextFlowDebug.",
                    Toast.LENGTH_LONG).show();
                stopSelf();
            }
        }, error -> {
            bitmap.recycle();
            processingFrame = false;
            ocrAttempts++;
            Log.e("TextFlowOCR", "PADDLE_FAILURE attempt=" + ocrAttempts + " " + error);
            if (ocrAttempts >= MAX_OCR_ATTEMPTS) {
                Toast.makeText(this, "فشل OCR: " + error, Toast.LENGTH_LONG).show();
                stopSelf();
            }
        });
    }

    private void showSelection(java.util.List<PaddleTextLine> result, int imageWidth, int imageHeight) {
        try {
            overlay = new OverlaySelectionView(this, result, imageWidth, imageHeight,
                () -> stopSelf());
            windowManager = (WindowManager)getSystemService(WINDOW_SERVICE);

            int type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
            params.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
            windowManager.addView(overlay, params);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر إظهار واجهة تحديد النص", Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }


    private void saveDiagnosticFrame(Bitmap bitmap) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "TextFlow_Capture_Debug_" + System.currentTimeMillis() + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TextFlowDebug");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            android.net.Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IllegalStateException("MediaStore returned null URI");
            try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                if (stream == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw new IllegalStateException("Could not write diagnostic PNG");
                }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
            }
            Log.i("TextFlowOCR", "DEBUG_FRAME_SAVED uri=" + uri);
            mainHandler.post(() -> Toast.makeText(this,
                "تم حفظ صورة الالتقاط في Pictures/TextFlowDebug", Toast.LENGTH_LONG).show());
        } catch (Exception e) {
            Log.e("TextFlowOCR", "DEBUG_FRAME_SAVE_FAILED", e);
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                "textflow_capture", "TextFlow screen reading",
                NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE))
                .createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        shuttingDown = true;
        running = false;
        mainHandler.removeCallbacksAndMessages(null);

        try {
            if (overlay != null && windowManager != null) windowManager.removeView(overlay);
        } catch (Exception ignored) {}

        try { if (reader != null) reader.setOnImageAvailableListener(null, null); }
        catch (Exception ignored) {}
        try { if (display != null) display.release(); } catch (Exception ignored) {}
        try { if (reader != null) reader.close(); } catch (Exception ignored) {}
        try { if (projection != null) projection.stop(); } catch (Exception ignored) {}
        try { if (captureThread != null) captureThread.quitSafely(); } catch (Exception ignored) {}
        try { PaddleOcrBridge.release(); } catch (Exception ignored) {}

        stopForeground(true);
        super.onDestroy();
    }

    @Nullable @Override public android.os.IBinder onBind(Intent intent) { return null; }
}
