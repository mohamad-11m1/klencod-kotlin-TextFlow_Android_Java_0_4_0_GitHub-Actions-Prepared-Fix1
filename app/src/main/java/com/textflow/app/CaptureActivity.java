package com.textflow.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

public class CaptureActivity extends Activity {
    private static final int REQUEST_CAPTURE = 701;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        // A second tile tap while the overlay is active stops the session.
        if (ScreenCaptureService.isRunning()) {
            stopSession();
            return;
        }

        // Overlay permission is a one-time setup requirement. It cannot be silently granted.
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this,
                "اسمح لـ TextFlow بالظهور فوق التطبيقات مرة واحدة، ثم استخدم الأيقونة السريعة.",
                Toast.LENGTH_LONG).show();
            Intent settings = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
            startActivity(settings);
            finish();
            return;
        }

        MediaProjectionManager manager =
            (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_CAPTURE) return;
        if (resultCode == RESULT_OK && data != null) {
            Intent service = new Intent(this, ScreenCaptureService.class);
            service.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
            service.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
        } else {
            Toast.makeText(this, "لم يتم منح إذن التقاط الشاشة", Toast.LENGTH_SHORT).show();
        }
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finish();
        overridePendingTransition(0, 0);
    }

    private void stopSession() {
        stopService(new Intent(this, ScreenCaptureService.class));
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finish();
        overridePendingTransition(0, 0);
    }
}
