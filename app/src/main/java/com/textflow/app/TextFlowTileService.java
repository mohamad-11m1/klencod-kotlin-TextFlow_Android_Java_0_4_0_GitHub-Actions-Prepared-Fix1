package com.textflow.app;

import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class TextFlowTileService extends TileService {
    @Override public void onClick() {
        super.onClick();
        Intent intent = new Intent(this, CaptureActivity.class);
        // Use an isolated transient task so finishing the consent Activity
        // returns to the app that was underneath Quick Settings, not TextFlow.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
            | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            | Intent.FLAG_ACTIVITY_NO_ANIMATION
            | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        startActivityAndCollapse(intent);
    }

    @Override public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(ScreenCaptureService.isRunning()
                ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }
}
