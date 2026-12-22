package com.dave.asciispider;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.graphics.Rect;
import android.os.Build;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowInsets;

import java.util.function.Consumer;

/** The same renderer and lifecycle as the service, including layout changes. */
final class Preview extends TextureView implements TextureView.SurfaceTextureListener {
    private Surface surface;
    private SpiderLoop loop;
    private int profile = -1;
    private boolean frozen, visible;
    Consumer<Boolean> error;

    Preview(Context c) {
        super(c);
        setContentDescription("ASCII Spider live wallpaper");
        setSurfaceTextureListener(this);
    }

    static Rect padding(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            var i = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            return new Rect(i.left, i.top, i.right, i.bottom);
        }
        return new Rect(insets.getStableInsetLeft(), insets.getStableInsetTop(),
                insets.getStableInsetRight(), insets.getStableInsetBottom());
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (loop != null && profile == -1) loop.insets(padding(insets));
        return insets;
    }

    @Override public void onVisibilityAggregated(boolean shown) {
        super.onVisibilityAggregated(shown);
        visible = shown;
        if (loop != null) loop.visible(shown);
    }

    void profile(int which) {
        profile = which;
        if (loop != null) loop.profile(which);
    }

    void freeze(boolean value) {
        frozen = value;
        if (loop != null) loop.freeze(value);
    }

    void retry() { if (loop != null) loop.refresh(); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (loop != null) loop.input(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int w, int h) {
        surface = new Surface(texture);
        loop = new SpiderLoop(getContext(), getDisplay(), false, failed -> post(() -> {
            if (getSurfaceTexture() == texture && error != null) error.accept(failed);
        }));
        loop.profile(profile);
        loop.freeze(frozen);
        loop.visible(visible && isShown());
        loop.attach(surface, w, h);
        requestApplyInsets();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int w, int h) {
        loop.attach(surface, w, h);
    }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) { }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        // Android can recreate the activity for the new wallpaper colours while a frame
        // is in flight. Keep ownership until the render thread finishes its last swap.
        Surface retiring = surface;
        loop.closePreview(() -> {
            retiring.release();
            texture.release();
        });
        loop = null;
        surface = null;
        return false;
    }
}
