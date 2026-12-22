package com.dave.asciispider;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.WindowInsets;
import android.view.WindowManager;

public final class SpiderWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine() { return new SpiderEngine(); }

    private final class SpiderEngine extends Engine {
        private SpiderLoop loop;

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            Context context = Build.VERSION.SDK_INT >= 29 ? getDisplayContext() : SpiderWallpaper.this;
            loop = new SpiderLoop(context, context.getSystemService(WindowManager.class).getDefaultDisplay(),
                    !isPreview(), null);
            holder.setFormat(PixelFormat.RGBA_8888);
            setOffsetNotificationsEnabled(false);
            setTouchEventsEnabled(true);
        }

        @Override public void onTouchEvent(MotionEvent e) { loop.input(e); }
        @Override public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean result) {
            if (WallpaperManager.COMMAND_TAP.equals(action)) loop.tap(x, y);
            return null;
        }

        @Override public void onApplyWindowInsets(WindowInsets insets) {
            loop.insets(Preview.padding(insets));
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            loop.attach(holder.getSurface(), width, height);
        }

        @Override public void onVisibilityChanged(boolean visible) { loop.visible(visible); }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder holder) { loop.redraw(); }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            loop.detach();
            super.onSurfaceDestroyed(holder);
        }

        @androidx.annotation.RequiresApi(27)
        @Override public WallpaperColors onComputeColors() {
            return new WallpaperColors(Color.valueOf(0xff07060b), Color.valueOf(0xffed6332),
                    Color.valueOf(0xff40f5ba));
        }

        @Override public void onDestroy() {
            loop.close();
            super.onDestroy();
        }
    }
}
