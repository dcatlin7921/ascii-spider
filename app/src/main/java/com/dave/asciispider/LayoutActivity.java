package com.dave.asciispider;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import static android.view.ViewGroup.LayoutParams.*;

public final class LayoutActivity extends Page {
    private int displayProfile;
    private Preview preview;
    private boolean frozen;
    private FrameLayout stage;
    private LinearLayout list;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        var config = getResources().getConfiguration();
        float ratio = (float)Math.min(config.screenWidthDp, config.screenHeightDp)
                / Math.max(config.screenWidthDp, config.screenHeightDp);
        displayProfile = state != null ? state.getInt("profile") : ratio >= .70 ? 1 : 0;
        frozen = state != null && state.getBoolean("freeze");
        var page = page("Wallpaper layout");
        boolean wide = config.screenWidthDp >= 620 || config.screenHeightDp < 490;
        var body = stack(wide);
        page.addView(body, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        stage = new FrameLayout(this);
        stage.setBackground(rounded(PANEL, 18));
        preview = new Preview(this);
        preview.freeze(frozen);
        preview.setVisibility(View.INVISIBLE);
        stage.addView(preview, new FrameLayout.LayoutParams(1, 1, Gravity.CENTER));
        body.addView(stage, wide ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1)
                : new LinearLayout.LayoutParams(MATCH_PARENT, 0, .43f));
        stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) stage.post(this::size);
        });
        var right = stack(false);
        if (wide) right.setPadding(dp(18), 0, 0, 0);
        body.addView(right, wide ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1.3f)
                : new LinearLayout.LayoutParams(MATCH_PARENT, 0, .57f));
        list = scrolling(right);
        showProfile();
    }

    private void size() {
        if (stage.getWidth() == 0) return;
        double ratio = displayProfile == 0 ? 968.0 / 2376 : 2184.0 / 1968;
        int height = (int) Math.min(stage.getHeight() - dp(12), (stage.getWidth() - dp(12)) / ratio);
        int width = Math.max(1, (int)(height * ratio));
        height = Math.max(1, height);
        var params = preview.getLayoutParams();
        if (params.width != width || params.height != height)
            preview.setLayoutParams(new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
        preview.setVisibility(View.VISIBLE);
    }

    private void showProfile() {
        list.removeAllViews();
        preview.profile(displayProfile);
        size();
        var keys = displayProfile == 0 ? Prefs.COVER : Prefs.INNER;
        LinearLayout top = stack(true);
        top.setPadding(0, dp(10), 0, dp(8));
        top.addView(segments(new String[]{"Cover", "Inner"}, displayProfile, choice -> {
            displayProfile = choice;
            showProfile();
        }), flex());
        top.addView(new View(this), dp(8), 1);
        top.addView(button(frozen ? "Resume" : "Freeze", false, () -> {
            frozen = !frozen;
            preview.freeze(frozen);
            showProfile();
        }));
        list.addView(top);
        note(list, "Simulated " + (displayProfile == 0 ? "cover" : "inner") + " screen. Changes save immediately.");
        list.addView(segments(Prefs.FITS, keys[0].get(prefs), choice -> keys[0].set(prefs, choice)));
        note(list, "Fit gives the spider the most room to roam. Zoom brings it closer. Fill gives it the largest scale.");
        slider(list, keys[1], "Vertical position", "%", "Shift where the spider tends to roam between the clock and dock.");
        toggle(list, keys[2], "Black top area", "Darken the clock area.");
        toggle(list, keys[3], "Black bottom area", "Darken the dock area.");
        toggle(list, keys[4], "Avoid camera cutout", "Use the display’s system insets on the actual screen.");
        action(list, "Reset this screen", "Keep the other screen and all colour settings.", () -> {
            Prefs.reset(prefs, keys[0], keys[4]);
            showProfile();
        });
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("profile", displayProfile);
        state.putBoolean("freeze", frozen);
        super.onSaveInstanceState(state);
    }
}
