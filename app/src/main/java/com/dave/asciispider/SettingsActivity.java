package com.dave.asciispider;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import static android.view.ViewGroup.LayoutParams.*;
import static com.dave.asciispider.Prefs.Key.*;

public final class SettingsActivity extends Page {
    private LinearLayout list, advanced, presets;
    private TextView cap;
    private boolean expanded;
    private String layouts;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        expanded = state != null && state.getBoolean("more");
        var body = page("Settings");
        if (getResources().getConfiguration().screenHeightDp > 540) {
            Preview preview = new Preview(this);
            preview.profile(Frame.SWATCH);
            body.addView(preview, MATCH_PARENT, dp(132));
        }
        list = scrolling(body);
        fill();
    }

    private String layouts() {
        return "Cover · " + Prefs.FITS[COVER_FIT.get(prefs)] + "     Inner · " + Prefs.FITS[INNER_FIT.get(prefs)];
    }

    @Override protected void onResume() {
        super.onResume();
        if (!layouts().equals(layouts)) fill();
        updateMotion();
    }

    private void fill() {
        list.removeAllViews();
        heading(list, "Playback");
        choice(list, MODE, "Mode", "Auto Hunt leaps and skitters. Stalker prowls and follows drags when touch is on.", Prefs.MODES);

        heading(list, "Spider");
        toggle(list, TOUCH, "React to touch", "Tap to trigger a jump strike in either mode, or drag to guide Stalker.");
        toggle(list, PARTICLES, "Embers and venom sparks", "Show ambient embers and sparks during strikes.");

        heading(list, "Look");
        choice(list, DETAIL, "Character detail", "Adjust the density of the spider’s fur.",
                new String[]{"Light", "Standard", "Fine"});
        choice(list, SMOOTH, "Character edges", "Keep text crisp or soften it.", new String[]{"Sharp", "Smooth"});
        choice(list, COLOR, "Colour scheme", "Auto matches the mode. Rainbow cycles slowly.", Prefs.COLORS);
        slider(list, STRENGTH, "Colour strength", "%", "At 0% the original colours stay intact.");
        action(list, "Fine-tune colour", "Adjust hue, saturation, brightness and contrast.", () -> {
            expanded = !expanded;
            updateAdvanced();
        });
        advanced = stack(false);
        list.addView(advanced);
        updateAdvanced();
        action(list, "Reset colour", "Restore the original palette.", () -> {
            Prefs.reset(prefs, COLOR, CONTRAST);
            fill();
        });

        heading(list, "Screens");
        layouts = layouts();
        action(list, "Wallpaper layout", layouts, () -> open(LayoutActivity.class));
        action(list, "Set up both screens", "Check your cover and inner home screens.", () -> support("Both screens"));

        heading(list, "Motion & battery");
        presets = segments(new String[]{"Battery", "Daily", "Showcase"}, -1, index -> {
            FPS.set(prefs, new int[]{15, 30, 120}[index]);
            fill();
        });
        list.addView(presets);
        slider(list, FPS, "Redraw cap", " fps", "Redraw speed depends on your display. The spider moves at the same speed.");
        cap = text("", 14, ACCENT, true);
        list.addView(cap);
        updateMotion();
        toggle(list, BATTERY, "Low-battery limit", "Limit redraws to 30 fps at 1–20% charge.");
        toggle(list, LOCK, "Pause on lock screen", "Hold the frame until you unlock. Screen off always pauses.");
        toggle(list, REDUCE, "Reduce motion", "Slow movement and reduce shake, zoom and bright bursts. Android’s motion setting also applies.");
        toggle(list, PRIORITY, "Lower playback priority", "Yield to other apps. Motion may stutter.");
        toggle(list, COUNTER, "Measured redraws", "Show frames per second on the wallpaper.");

        heading(list, "Support");
        action(list, "Stats", "View, share, import or reset wallpaper statistics.", () -> support("Stats"));
        action(list, "Help & credits", "Gestures, setup and credits.", () -> support("Help & credits"));
        action(list, "What’s new", "ASCII Spider " + BuildConfig.VERSION_NAME, () -> support("What’s new"));
        action(list, "Export diagnostics", "Share device model, settings and frame timings as JSON.",
                () -> Reports.share(this, true));
        action(list, "Reset appearance", "Restore the artwork and both screen layouts.", () -> reset(false));
        action(list, "Reset to defaults", "Restore all settings. Keep your statistics.", () -> reset(true));
    }

    @Override void changed(Prefs.Key key) {
        if (key == STRENGTH && (STRENGTH.get(prefs) <= 1 || advanced.getChildCount() <= 1)) updateAdvanced();
        if (key == FPS || key == BATTERY) updateMotion();
    }

    private void updateAdvanced() {
        advanced.setVisibility(expanded ? View.VISIBLE : View.GONE);
        advanced.removeAllViews();
        if (!expanded) return;
        if (STRENGTH.get(prefs) == 0) {
            note(advanced, "Raise colour strength above 0% to use these controls.");
            return;
        }
        slider(advanced, HUE, "Hue", "°", "Rotate the colour wheel.");
        slider(advanced, SAT, "Saturation", "%", "Control colour intensity.");
        slider(advanced, BRIGHT, "Brightness", "%", "Lighten or darken the symbols.");
        slider(advanced, CONTRAST, "Contrast", "%", "Change the separation between light and dark.");
    }

    private void updateMotion() {
        int selected = FPS.get(prefs);
        select(presets, selected == 15 ? 0 : selected == 30 ? 1 : selected == 120 ? 2 : -1);
        int effective = Prefs.cap(this, prefs, getWindowManager().getDefaultDisplay().getRefreshRate());
        cap.setText(getString(R.string.effective_fps, effective));
    }

    private void support(String page) {
        startActivity(new Intent(this, SupportActivity.class).putExtra("page", page));
    }

    private void reset(boolean all) {
        new MaterialAlertDialogBuilder(this).setTitle(all ? "Reset all settings?" : "Reset appearance?")
                .setMessage(all ? "Restore Auto Hunt and both default layouts. Your statistics stay."
                        : "The artwork and both layouts reset. Keep the mode, touch, motion and statistics.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Reset", (d, which) -> {
                    if (all) prefs.edit().clear().apply();
                    else Prefs.reset(prefs, PARTICLES, INNER_SAFE);
                    fill();
                }).show();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("more", expanded);
        super.onSaveInstanceState(state);
    }
}
