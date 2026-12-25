package com.example.focus.service;

import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.FocusPresetEngine;

/**
 * Android Quick Settings pull-down tile for 1-tap Focus Preset switching:
 * Normal -> Study -> Deep Work -> Sleep -> Normal.
 */
@RequiresApi(api = Build.VERSION_CODES.N)
public class FocusQuickTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        FocusPreferences prefs = new FocusPreferences(this);
        int current = prefs.getActiveFocusPreset();
        int next = FocusPresetEngine.getNextPreset(current);
        FocusPresetEngine.applyPreset(this, prefs, next);

        FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
        if (svc != null) {
            svc.refreshOverlayState();
        }
        updateTile();
        Toast.makeText(getApplicationContext(),
                "Focus Mode: " + FocusPresetEngine.getPresetName(next), Toast.LENGTH_SHORT).show();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        FocusPreferences prefs = new FocusPreferences(this);
        int preset = prefs.getActiveFocusPreset();
        String name = FocusPresetEngine.getPresetName(preset);

        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_bw_block));
        tile.setLabel(preset == FocusPresetEngine.PRESET_NORMAL ? "Focus Mode" : "Focus: " + name);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(preset == FocusPresetEngine.PRESET_NORMAL ? "Tap to enable" : "Tap to switch");
        }
        tile.setState(preset == FocusPresetEngine.PRESET_NORMAL ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        tile.updateTile();
    }
}
