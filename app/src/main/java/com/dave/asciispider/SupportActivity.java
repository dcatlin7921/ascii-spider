package com.dave.asciispider;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.LinearLayout;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class SupportActivity extends Page {
    private LinearLayout list;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String name = getIntent().getStringExtra("page");
        if (name == null) name = "Help & credits";
        list = scrolling(page(name));
        switch (name) {
            case "Stats" -> stats();
            case "Library licenses" -> {
                note(list, asset("THIRD_PARTY_NOTICES.txt", "See THIRD_PARTY_NOTICES.txt in the app assets."));
                note(list, asset("Apache-2.0.txt", "See Apache-2.0.txt in the app assets."));
            }
            case "What’s new" -> note(list, asset("changes.txt", "What’s new is unavailable."));
            case "Both screens" -> screens();
            default -> {
                heading(list, "Set the wallpaper");
                note(list, "Open ASCII Spider, choose a mode and tap Set wallpaper. Confirm the destination in Android’s picker. This is a silent, offline wallpaper without ads.");
                screens();
                heading(list, "Modes and gestures");
                note(list, "Auto Hunt prowls, skitters and leaps on its own. Stalker prowls and follows a drag for up to six seconds when React to touch is on.");
                note(list, "Tap in either mode for a silk-tethered jump toward your touch, three fang strikes and a retreat.");
                note(list, "Try gestures in the app preview if your launcher reserves them for home-screen actions.");
                heading(list, "Look and layout");
                note(list, "The Embers and venom sparks switch controls ambient embers and strike sparks. Character detail adjusts fur density, and Character edges can be sharp or smooth. Auto colour follows the mode. Set Colour strength to 0% for the original palette or fine-tune hue, saturation, brightness and contrast.");
                note(list, "Freeze holds the layout preview. Fit gives the spider the most room to roam, Zoom moves closer, and Fill gives it the largest scale. Vertical position shifts where the spider tends to roam. Black areas darken the clock or dock area. Avoid camera cutout uses the screen’s insets.");
                heading(list, "Motion & battery");
                note(list, "Battery aims for 15 fps, Daily for 30 and Showcase for up to 120. The slider sets a custom cap. The low-battery limit caps redraws at 30 fps when charge drops to 20%. Measured redraws shows the actual rate. Lower playback priority yields to other apps.");
                note(list, "Reduce motion slows movement and cuts shake, zoom and bright bursts. Android’s motion setting also applies. Hidden and sleeping screens pause. Turn off Pause on lock screen to animate while locked if Android allows it. If a battery manager stops the wallpaper, reapply it from the app.");
                heading(list, "Reporting a problem");
                note(list, "Use Export diagnostics in Settings to share a report with the person who provided the app. Include the screen, mode and what you saw. Nothing is sent automatically.");
                heading(list, "Privacy and backup");
                note(list, "Android backup and device transfer can include your settings and counters. A diagnostics report includes these, your device model, Android version, display sizes and frame timings. Reports use private cache storage. Choose a recipient in the share sheet to send a report.");
                action(list, "Library licenses", "Android libraries and Apache License 2.0",
                        () -> startActivity(new Intent(this, SupportActivity.class).putExtra("page", "Library licenses")));
                heading(list, "Credits");
                note(list, asset("CREDITS.txt", "Original ASCII jumping spider by Jesse C. Hale, 2026."));
                note(list, asset("LICENSE.txt", "See LICENSE.txt in the app assets."));
            }
        }
    }

    private void screens() {
        heading(list, "1   Cover screen");
        note(list, "Close the phone. Choose Cover in Layout, adjust the preview, then tap Done and Set wallpaper. Check the result behind your icons.");
        heading(list, "2   Inner screen");
        note(list, "Unfold and check the spider. Adjust Inner in Layout. If your launcher keeps separate wallpapers, use Set wallpaper again on that screen.");
    }

    private void stats() {
        list.removeAllViews();
        note(list, "Statistics come from the applied wallpaper. Each leap and each fang strike counts separately.");
        var counters = text(Reports.summary(this), 17, INK, false);
        counters.setLineSpacing(dp(8), 1);
        counters.setPadding(0, dp(12), 0, dp(18));
        list.addView(counters);
        action(list, "Export stats", "Share a JSON copy of your counters.", () -> Reports.share(this, false));
        action(list, "Import stats", "Keep the higher value for each counter.", () -> Reports.chooseImport(this));
        action(list, "Reset stats", "Keep your settings and the current scene.", () -> Reports.reset(this, this::stats));
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Reports.onResult(this, request, result, data, this::stats);
    }

    private String asset(String name, String fallback) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open(name), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            for (String line; (line = reader.readLine()) != null;) body.append(line).append('\n');
            String value = body.toString().trim();
            if (value.isEmpty() || value.indexOf('\ufffd') >= 0
                    || name.equals("changes.txt") && !value.startsWith(BuildConfig.VERSION_NAME))
                throw new IOException("Invalid bundled text");
            return value;
        } catch (IOException error) {
            Log.e("AsciiSpider", "Unable to read " + name, error);
            return fallback;
        }
    }
}
