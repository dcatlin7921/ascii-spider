// EGL lifecycle adapted from ASCII Spruce for Android (MIT). See CREDITS.txt.

package com.dave.asciispider;

import static android.opengl.EGL14.*;

import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.view.Surface;

/** Each surface owns its EGL context on a dedicated rendering thread. */
final class GlWindow {
    private static EGLDisplay shared;
    private static int clients;
    private EGLDisplay display;
    private EGLContext context = EGL_NO_CONTEXT;
    private EGLSurface window = EGL_NO_SURFACE;
    final Sprites sprites = new Sprites();

    private static synchronized EGLDisplay acquire() {
        if (clients == 0) {
            shared = eglGetDisplay(EGL_DEFAULT_DISPLAY);
            check(shared != EGL_NO_DISPLAY && eglInitialize(shared, null, 0, null, 0));
        }
        clients++;
        return shared;
    }

    private static synchronized void release() {
        if (--clients == 0) {
            eglTerminate(shared);
            shared = null;
        }
    }

    boolean ready() {
        return window != EGL_NO_SURFACE;
    }

    void open(Surface surface) {
        display = acquire();
        int[] attributes = {
                EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RENDERABLE_TYPE, 0x40, // ES3
                EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8,
                EGL_ALPHA_SIZE, 8, EGL_NONE
        };
        EGLConfig[] options = new EGLConfig[1];
        int[] count = new int[1];
        check(eglChooseConfig(display, attributes, 0, options, 0, 1, count, 0) && count[0] > 0);
        context = eglCreateContext(display, options[0], EGL_NO_CONTEXT,
                new int[]{EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE}, 0);
        check(context != EGL_NO_CONTEXT);
        window = eglCreateWindowSurface(display, options[0], surface, new int[]{EGL_NONE}, 0);
        check(window != EGL_NO_SURFACE);
        check(eglMakeCurrent(display, window, window, context));
        sprites.init();
    }

    void present() {
        check(eglSwapBuffers(display, window));
    }

    void close() {
        if (display == null) return;
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (window != EGL_NO_SURFACE) eglDestroySurface(display, window);
        if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
        release();
        eglReleaseThread();
        display = null;
        window = EGL_NO_SURFACE;
        context = EGL_NO_CONTEXT;
    }

    private static void check(boolean success) {
        if (!success) throw new IllegalStateException("EGL error 0x" + Integer.toHexString(eglGetError()));
    }
}
