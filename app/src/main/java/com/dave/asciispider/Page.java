package com.dave.asciispider;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.*;

abstract class Page extends AppCompatActivity {
    static final int INK = 0xfffff5f0, MUTED = 0xffc5b8b7, ACCENT = 0xffffbd6a;
    static final int DARK = 0xff261301, PANEL = 0xe621191d;
    SharedPreferences prefs;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        prefs = Prefs.of(this);
    }

    int dp(int d) { return Math.round(getResources().getDisplayMetrics().density * d); }

    void safe(View view, int gutter) {
        view.setOnApplyWindowInsetsListener((v, w) -> {
            var p = Preview.padding(w);
            v.setPadding(p.left + dp(gutter), p.top + dp(6), p.right + dp(gutter), p.bottom + dp(10));
            return w;
        });
    }

    LinearLayout stack(boolean row) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) box.setGravity(Gravity.CENTER_VERTICAL);
        return box;
    }

    LinearLayout.LayoutParams flex() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
    }

    TextView text(String value, int size, int color, boolean medium) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setLineSpacing(dp(2), 1);
        return t;
    }

    MaterialButton button(String label, boolean primary, Runnable click) {
        MaterialButton b = new MaterialButton(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(primary ? 17 : 15);
        b.setTextColor(primary ? DARK : INK);
        b.setBackgroundTintList(ColorStateList.valueOf(primary ? ACCENT : PANEL));
        b.setCornerRadius(dp(28));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(primary ? 59 : 50));
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setInsetTop(dp(2));
        b.setInsetBottom(dp(2));
        b.setOnClickListener(v -> click.run());
        return b;
    }

    GradientDrawable rounded(int color, int radius) {
        var bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    LinearLayout segments(String[] labels, int selected, IntConsumer change) {
        LinearLayout group = stack(true);
        group.setBackground(rounded(0xe620191c, 28));
        group.setPadding(dp(3), 0, dp(3), 0);
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            MaterialButton b = button(labels[i], false, () -> {
                select(group, which);
                change.accept(which);
            });
            b.setPadding(dp(3), dp(6), dp(3), dp(6));
            b.setLetterSpacing(0);
            b.setTextSize(14);
            b.setMinHeight(dp(52));
            b.setInsetTop(dp(3));
            b.setInsetBottom(dp(3));
            group.addView(b, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        }
        select(group, selected);
        return group;
    }

    void select(LinearLayout group, int selected) {
        for (int i = 0; i < group.getChildCount(); i++) {
            MaterialButton child = (MaterialButton) group.getChildAt(i);
            boolean active = selected == i;
            child.setSelected(active);
            child.setTextColor(active ? ACCENT : MUTED);
            child.setBackgroundTintList(ColorStateList.valueOf(active ? 0xff483120 : 0));
        }
    }

    LinearLayout page(String title) {
        LinearLayout body = stack(false);
        safe(body, 18);
        LinearLayout top = stack(true);
        var heading = text(title, 25, INK, true);
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        top.addView(heading, flex());
        top.addView(button("Done", false, this::finish));
        top.setPadding(0, 0, 0, dp(8));
        body.addView(top);
        setContentView(body);
        return body;
    }

    LinearLayout scrolling(LinearLayout parent) {
        ScrollView scroll = new ScrollView(this);
        scroll.setId(R.id.page_scroll);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = stack(false);
        scroll.addView(list);
        parent.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        return list;
    }

    void heading(LinearLayout box, String label) {
        TextView title = text(label, 18, ACCENT, true);
        title.setPadding(0, dp(24), 0, dp(5));
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);
        box.addView(title);
    }

    void note(LinearLayout box, String value) {
        var t = text(value, 14, MUTED, false);
        t.setPadding(0, dp(4), 0, dp(9));
        box.addView(t);
    }

    LinearLayout row(LinearLayout parent, String label, String help, Runnable click) {
        LinearLayout container = stack(true);
        container.setPadding(0, dp(11), 0, dp(11));
        container.setMinimumHeight(dp(56));
        var column = stack(false);
        column.addView(text(label, 16, INK, true));
        if (!help.isEmpty()) {
            TextView summary = text(help, 14, MUTED, false);
            summary.setPadding(0, dp(3), dp(6), 0);
            column.addView(summary);
        }
        container.addView(column, flex());
        if (click != null) {
            container.setOnClickListener(v -> click.run());
            var attrs = obtainStyledAttributes(new int[]{android.R.attr.selectableItemBackground});
            container.setBackground(attrs.getDrawable(0));
            attrs.recycle();
        }
        parent.addView(container);
        return container;
    }

    void action(LinearLayout parent, String label, String help, Runnable click) {
        var container = row(parent, label, help, click);
        container.addView(text("›", 25, MUTED, false));
    }

    void toggle(LinearLayout parent, Prefs.Key key, String label, String help) {
        MaterialSwitch sw = new MaterialSwitch(this);
        sw.setChecked(key.on(prefs));
        sw.setContentDescription(label);
        sw.setOnCheckedChangeListener((v, yes) -> {
            key.set(prefs, yes ? 1 : 0);
            changed(key);
        });
        row(parent, label, help, sw::toggle).addView(sw);
    }

    void choice(LinearLayout parent, Prefs.Key key, String label, String help, String[] choices) {
        TextView value = text(choices[key.get(prefs)], 15, ACCENT, true);
        value.setMaxWidth(dp(144));
        value.setGravity(Gravity.END);
        var container = row(parent, label, help, () -> new MaterialAlertDialogBuilder(this)
                .setTitle(label).setSingleChoiceItems(choices, key.get(prefs), (d, i) -> {
                    key.set(prefs, i);
                    value.setText(choices[i]);
                    changed(key);
                    d.dismiss();
                }).setNegativeButton(android.R.string.cancel, null).show());
        container.addView(value);
    }

    void slider(LinearLayout parent, Prefs.Key key, String label, String unit, String help) {
        var value = text(key.get(prefs) + unit, 15, ACCENT, true);
        row(parent, label, help, null).addView(value);
        SeekBar bar = new SeekBar(this);
        bar.setMin(key.min);
        bar.setMax(key.max);
        bar.setProgress(key.get(prefs));
        bar.setContentDescription(label);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
            @Override public void onProgressChanged(SeekBar b, int n, boolean fromUser) {
                if (!fromUser) return;
                key.set(prefs, n);
                value.setText(getString(R.string.number_unit, n, unit));
                changed(key);
            }
        });
        parent.addView(bar, MATCH_PARENT, dp(48));
    }

    void changed(Prefs.Key key) { }

    void open(Class<?> activity) { startActivity(new Intent(this, activity)); }
}
