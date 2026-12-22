package com.dave.asciispider;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Offline thumbnail generator using the same geometry as the live renderer. */
public final class Art implements SpiderArt.Ink {
    private final Graphics2D g;
    private final Font mono = new Font(Font.MONOSPACED, Font.BOLD, 20);

    private Art(BufferedImage image) {
        g = image.createGraphics();
        g.setColor(new Color(0x020205));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    public void glyph(double x, double y, double size, char ch, int rgb, double alpha) {
        g.setColor(new Color(rgb | ((int)(255 * alpha) << 24), true));
        g.setFont(mono.deriveFont((float)size));
        String text = Character.toString(ch);
        var bounds = g.getFont().createGlyphVector(g.getFontRenderContext(), text).getVisualBounds();
        g.drawString(text, (float)(x - bounds.getCenterX()), (float)(y - bounds.getCenterY()));
    }

    public void light(double x, double y, double w, double h, int rgb, double alpha) {
        var old = g.getTransform();
        g.translate(x, y);
        g.scale(w / 2, h / 2);
        g.setPaint(new RadialGradientPaint(0, 0, 1, new float[]{0,.46f,1},
                new Color[]{new Color(rgb | ((int)(alpha * 255) << 24), true),
                        new Color(rgb | ((int)(alpha * 133) << 24), true),
                        new Color(rgb, true)}));
        g.fillRect(-1, -1, 2, 2);
        g.setTransform(old);
    }

    public void black(double x, double y, double right, double bottom) {
        g.setColor(Color.BLACK);
        g.fillRect((int)x, (int)y, (int)(right-x), (int)(bottom-y));
    }

    public static void main(String[] args) throws Exception {
        int w = Integer.parseInt(args[1]), h = Integer.parseInt(args[2]);
        Frame f = new Frame();
        f.set(w, h, 0, 0, 0, 0, Integer.parseInt(args[3]), 48, false, false);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Art out = new Art(image);
        Scene scene = new Scene();
        scene.bounds(f);
        scene.mode(Integer.parseInt(args[4]));
        int ticks = Integer.parseInt(args[6]);
        for (int k = 0; k <= ticks; k++) scene.advance(k * 1_000_000_000L / 60);
        new SpiderArt().render(out, scene, f, Integer.parseInt(args[5]), true);
        out.g.dispose();
        ImageIO.write(image, "png", new File(args[0]));
    }
}
