// Glyph atlas adapted from ASCII Spruce for Android (MIT).
package com.dave.asciispider;

import static com.dave.asciispider.Prefs.Key.*;
import android.content.SharedPreferences;
import static android.opengl.GLES30.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

/**
 * One atlas and one indexed draw for the whole scene. All colors in the atlas
 * are premultiplied by Android. Text is rasterized only when a context is made.
 */
final class Sprites implements SpiderArt.Ink {
    private int style, tune, palette, smooth;
    private final int randomScheme = 3 + new java.util.Random().nextInt(7);
    private static final int TILE = 64;
    private static final int STRIDE = 16; // x, y, atlas cell, normalized RGBA bytes
    private static final int LIMIT = 18000;
    private final int[] vertices = new int[LIMIT * 4 * STRIDE / 4];
    private final IntBuffer data = ByteBuffer.allocateDirect(LIMIT * 4 * STRIDE)
            .order(ByteOrder.nativeOrder()).asIntBuffer();
    private int used;
    private int viewport;

    private static final String VERTEX = """
            #version 300 es
            layout(location=0) in vec2 xy;
            layout(location=1) in float cell;
            layout(location=2) in vec4 tint;
            uniform vec2 viewport;
            uniform vec4 style; // scheme, weight, animation phase, mode
            uniform vec4 tune;  // hue, saturation, brightness, contrast
            vec3 shift(vec3 rgb, float angle) {
                vec3 axis = vec3(0.57735027);
                float c = cos(angle);
                return rgb*c + cross(axis, rgb)*sin(angle) + axis*dot(axis, rgb)*(1.-c);
            }
            vec3 grade(vec3 rgb) {
                if (style.y == 0. || cell == 1. || max(max(rgb.r, rgb.g), rgb.b) < 0.01) return rgb;
                int scheme = int(style.x);
                vec3 c = rgb;
                if (scheme == 1) c = shift(rgb, style.w == 1. ? -0.78 : 0.);
                if (scheme == 3) c = shift(rgb, -1.43) * vec3(.58,.64,.86);
                if (scheme == 4) c = vec3(rgb.r*1.19, rgb.g*.88 + rgb.r*.1, rgb.b*.48);
                if (scheme == 5) c = rgb.bgr * vec3(.8,1.05,1.) + vec3(0., rgb.r*.48, 0.);
                if (scheme == 6) c = shift(rgb, -0.99)*1.3;
                if (scheme == 7) c = vec3(rgb.r, rgb.r*.63 + rgb.g*.33, rgb.b*.49);
                if (scheme == 8) c = cell == 0. ? rgb.bgr : vec3(1.)-rgb;
                if (scheme == 9) c = rgb.brg;
                if (scheme == 10) c = shift(rgb, style.z);
                c = shift(c, tune.x);
                c = mix(vec3(dot(c,vec3(.2126,.7152,.0722))), c, tune.y);
                c = ((c-.5)*tune.w + .5)*tune.z;
                return mix(rgb, clamp(c,0.,1.),style.y);
            }
            out vec2 uv;
            out lowp vec4 color;
            void main() {
                vec2 corner = vec2(gl_VertexID & 1, (gl_VertexID >> 1) & 1);
                gl_Position = vec4(xy / viewport * vec2(2.,-2.) + vec2(-1.,1.), 0., 1.);
                vec2 tile = vec2(mod(cell, 16.), floor(cell / 16.));
                // At mip level 3 a half texel spans four original pixels. Keep
                // samples inside their own cell even next to the solid rectangle.
                float pad = cell < 2. ? .5 : 4.;
                uv = (tile + (pad + (64. - 2. * pad) * corner) / 64.) / vec2(16., 8.);
                color = vec4(grade(tint.rgb) * tint.a, tint.a);
            }
            """;
    private static final String FRAGMENT = """
            #version 300 es
            precision highp float;
            in vec2 uv;
            in lowp vec4 color;
            uniform sampler2D atlas;
            uniform int soften;
            out vec4 pixel;
            void main() {
                pixel = texture(atlas, uv, soften == 1 ? 0.85 : 0.) * color;
            }
            """;

    void init() {
        int vs = compile(GL_VERTEX_SHADER, VERTEX);
        int fs = compile(GL_FRAGMENT_SHADER, FRAGMENT);
        int program = glCreateProgram();
        glAttachShader(program, vs);
        glAttachShader(program, fs);
        glLinkProgram(program);
        glDeleteShader(vs);
        glDeleteShader(fs);
        int[] id = new int[1];
        glGetProgramiv(program, GL_LINK_STATUS, id, 0);
        if (id[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
        glUseProgram(program);
        viewport = glGetUniformLocation(program, "viewport");
        style = glGetUniformLocation(program, "style");
        tune = glGetUniformLocation(program, "tune");
        smooth = glGetUniformLocation(program, "soften");
        glGenTextures(1, id, 0);
        glBindTexture(GL_TEXTURE_2D, id[0]);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 3);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        Bitmap atlas = makeAtlas();
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, atlas, 0);
        atlas.recycle();
        glGenerateMipmap(GL_TEXTURE_2D);

        glGenBuffers(1, id, 0);
        glBindBuffer(GL_ARRAY_BUFFER, id[0]);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, STRIDE, 0);
        glVertexAttribPointer(1, 1, GL_FLOAT, false, STRIDE, 8);
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, STRIDE, 12);
        for (int i = 0; i < 3; i++) glEnableVertexAttribArray(i);
        // Upload topology once. Reuse the staging buffer for each frame's vertices.
        data.clear();
        for (int i = 0; i < LIMIT * 4; i += 4) {
            data.put(i).put(i + 1).put(i + 2).put(i + 2).put(i + 1).put(i + 3);
        }
        data.flip();
        glGenBuffers(1, id, 0);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, id[0]);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, data.remaining() * 4, data, GL_STATIC_DRAW);
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        int error = glGetError();
        if (error != GL_NO_ERROR) throw new IllegalStateException("GL init " + error);
    }

    private static int compile(int type, String src) {
        int id = glCreateShader(type);
        glShaderSource(id, src);
        glCompileShader(id);
        int[] ok = new int[1];
        glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }

    private float strength;
    void configure(SharedPreferences p) {
        palette = COLOR.get(p);
        if (palette == 2) palette = randomScheme;
        strength = STRENGTH.get(p) / 100f;
        glUniform4f(tune, (float)Math.toRadians(HUE.get(p)), SAT.get(p) / 100f,
                BRIGHT.get(p) / 100f, CONTRAST.get(p) / 100f);
        glUniform1i(smooth, SMOOTH.get(p));
    }

    void begin(Scene scene) {
        used = 0;
        glClearColor(.009f, .006f, .019f, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        glUniform4f(style, palette, strength, (float)(scene.time * .18 % (2 * Math.PI)), scene.mode);
    }

    @Override public void glyph(double x, double y, double size, char ch, int rgb, double alpha) {
        float side = (float)(size * 56 / 48);
        add((float)x, (float)y, side, side, ch == '·' ? 2 : ch, rgb, (float)alpha);
    }

    @Override public void light(double x, double y, double w, double h, int rgb, double alpha) {
        add((float)x, (float)y, (float)w, (float)h, 0, rgb, (float)alpha);
    }

    @Override public void black(double left, double top, double right, double bottom) {
        add((float)((left + right)*.5), (float)((top + bottom)*.5), (float)(right-left),
                (float)(bottom-top), 1, 0, 1);
    }

    private void add(float x, float y, float w, float h, int cell, int rgb, float alpha) {
        if (alpha <= 0 || w <= 0 || h <= 0) return;
        int tint = Integer.reverseBytes((rgb << 8) | Math.round(Math.min(1, alpha) * 255));
        int tile = Float.floatToRawIntBits(cell);
        int left = Float.floatToRawIntBits(x - w * .5f);
        int right = Float.floatToRawIntBits(x + w * .5f);
        int top = Float.floatToRawIntBits(y - h * .5f);
        int bottom = Float.floatToRawIntBits(y + h * .5f);
        vertex(left, top, tile, tint);
        vertex(right, top, tile, tint);
        vertex(left, bottom, tile, tint);
        vertex(right, bottom, tile, tint);
    }

    private void vertex(int x, int y, int tile, int tint) {
        vertices[used++] = x;
        vertices[used++] = y;
        vertices[used++] = tile;
        vertices[used++] = tint;
    }

    void flush(int w, int h) {
        glViewport(0, 0, w, h);
        glUniform2f(viewport, w, h);
        data.clear();
        data.put(vertices, 0, used);
        data.flip();
        glBufferData(GL_ARRAY_BUFFER, used * 4, data, GL_STREAM_DRAW);
        glDrawElements(GL_TRIANGLES, used / 16 * 6, GL_UNSIGNED_INT, 0);
    }

    private static Bitmap makeAtlas() {
        Bitmap bitmap = Bitmap.createBitmap(16 * TILE, 8 * TILE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(48);
        p.setColor(Color.WHITE);
        Rect bounds = new Rect();
        for (int i = 33; i <= 126; i++) {
            String s = String.valueOf((char)i);
            p.getTextBounds(s, 0, 1, bounds);
            c.drawText(s, (i % 16) * TILE + 32 - bounds.exactCenterX(),
                    (i / 16) * TILE + 32 - bounds.exactCenterY(), p);
        }
        p.setShader(new RadialGradient(32, 32, 31,
                new int[]{0xffffffff, 0x85ffffff, 0x00ffffff},
                new float[]{0, .46f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 64, 64, p);
        p.setShader(null);
        c.drawRect(64, 0, 128, 64, p);
        c.drawCircle(160, 32, 5, p);
        return bitmap;
    }
}
