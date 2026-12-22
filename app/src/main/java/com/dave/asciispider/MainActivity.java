package com.dave.asciispider;

import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import static android.view.ViewGroup.LayoutParams.*;
import static com.dave.asciispider.Prefs.Key.*;

public final class MainActivity extends Page {
    private LinearLayout modes;
    private TextView hint;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        Preview preview = new Preview(this);
        root.addView(preview, MATCH_PARENT, MATCH_PARENT);
        LinearLayout overlay = stack(false);
        safe(overlay, 18);
        root.addView(overlay, MATCH_PARENT, MATCH_PARENT);
        var config = getResources().getConfiguration();
        boolean shortView = config.screenHeightDp < 520;
        LinearLayout header = stack(true);
        TextView title = text("ASCII Spider", 26, INK, true);
        title.setAutoSizeTextTypeUniformWithConfiguration(16, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setMaxLines(2);
        header.addView(title, flex());
        header.addView(button("Layout", false, () -> open(LayoutActivity.class)));
        header.addView(new View(this), dp(8), 1);
        header.addView(button("Settings", false, () -> open(SettingsActivity.class)));
        overlay.addView(header);
        hint = text("", 15, MUTED, false);
        hint.setPadding(0, dp(6), 0, 0);
        if (!shortView) overlay.addView(hint);
        overlay.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        modes = segments(Prefs.MODES, MODE.get(prefs), selected -> {
            MODE.set(prefs, selected);
            describe();
        });
        var set = button("Set wallpaper", true, this::apply);
        LinearLayout controls = stack(shortView);
        if (shortView) {
            controls.addView(modes, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 2));
            controls.addView(new View(this), dp(12), 1);
            controls.addView(set, flex());
        } else {
            controls.addView(modes);
            controls.addView(new View(this), 1, dp(14));
            controls.addView(set);
        }
        int available = config.screenWidthDp - 36;
        var box = new LinearLayout.LayoutParams(available > 680 ? dp(680) : MATCH_PARENT, WRAP_CONTENT);
        box.gravity = Gravity.CENTER_HORIZONTAL;
        overlay.addView(controls, box);
        var confirm = text("Confirm in Android’s wallpaper picker", 13, MUTED, false);
        confirm.setGravity(Gravity.CENTER);
        confirm.setPadding(0, dp(7), 0, dp(3));
        overlay.addView(confirm);
        var retry = button("Preview unavailable · Retry", false, preview::retry);
        retry.setVisibility(View.GONE);
        preview.error = failed -> retry.setVisibility(failed ? View.VISIBLE : View.GONE);
        root.addView(retry, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        select(modes, MODE.get(prefs));
        describe();
    }

    private void describe() {
        boolean hunt = MODE.get(prefs) == Scene.HUNT;
        if (!TOUCH.on(prefs)) {
            hint.setText(hunt ? "The spider hunts and jumps on its own." : "The spider prowls without jumping.");
        } else {
            hint.setText(hunt ? "Hunts on its own. Tap to aim a jump." : "Drag to lead the spider. Tap to jump.");
        }
    }

    private void apply() {
        try {
            startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            new ComponentName(this, SpiderWallpaper.class)));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (ActivityNotFoundException | SecurityException noChooser) {
                Toast.makeText(this, "Choose ASCII Spider in your phone’s wallpaper settings.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }
}
