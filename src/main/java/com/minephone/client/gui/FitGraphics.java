package com.minephone.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * GuiGraphics qui garde tout texte dans une zone (écran du téléphone, fenêtre du PC) : un texte trop long est
 * réduit (jusqu'à 60 %), puis coupé avec « … » ; un texte centré trop large est recentré dans la zone.
 */
public class FitGraphics extends GuiGraphics {
    private float left = Float.NaN, right;
    private boolean busy;

    public FitGraphics(Minecraft mc, GuiGraphics base) {
        super(mc, mc.renderBuffers().bufferSource());
        pose().last().pose().set(base.pose().last().pose());
    }

    public static FitGraphics of(GuiGraphics g) {
        return g instanceof FitGraphics f ? f : new FitGraphics(Minecraft.getInstance(), g);
    }

    /** Zone horizontale (coordonnées courantes) où le texte doit rester ; renvoie l'ancienne. */
    public float[] bounds(int x0, int x1) {
        float[] old = {left, right};
        Matrix4f m = pose().last().pose();
        left = m.transformPosition(new Vector3f(x0, 0, 0)).x;
        right = m.transformPosition(new Vector3f(x1, 0, 0)).x;
        return old;
    }

    public void restore(float[] old) {
        left = old[0];
        right = old[1];
    }

    private static final float MIN = 0.8f;

    @Override
    public int drawString(Font f, String s, int x, int y, int c, boolean shadow) {
        if (busy || s == null || Float.isNaN(left) || s.isEmpty()) return super.drawString(f, s, x, y, c, shadow);
        Matrix4f m = pose().last().pose();
        float sc = m.m00();
        if (sc <= 0) return super.drawString(f, s, x, y, c, shadow);
        float X = m.m00() * x + m.m30(), W = f.width(s) * sc, L = left + 1, R = right - 1;
        if (X >= L - 0.5f && X + W <= R + 0.5f) return super.drawString(f, s, x, y, c, shadow);
        // Centré (déborde des deux côtés) : on recentre dans la zone ; sinon on garde le début.
        boolean centered = X < L && X + W > R;
        float start = Math.max(X, L), avail = R - start;
        if (centered) {
            start = L;
            avail = R - L;
        }
        if (avail <= 4) return 0;
        float k = Math.max(MIN, Math.min(1, avail / W));
        String t = s;
        if (W * k > avail + 0.5f) {
            int max = (int) (avail / (sc * k));
            t = cut(f, s, max);
        }
        float tw = f.width(t) * sc * k;
        float dx = centered ? L + (avail - tw) / 2 : start;
        float lineH = 8 * sc;
        float yScreen = m.m11() * y + m.m31();
        busy = true;
        pose().pushPose();
        pose().last().pose().identity();
        pose().last().pose().m32(m.m32());
        pose().translate(dx, yScreen + lineH * (1 - k) / 2, 0);
        pose().scale(sc * k, sc * k, 1);
        int r = super.drawString(f, t, 0, 0, c, shadow);
        pose().popPose();
        busy = false;
        return r;
    }

    @Override
    public int drawString(Font f, FormattedCharSequence s, int x, int y, int c, boolean shadow) {
        if (busy || s == null || Float.isNaN(left)) return super.drawString(f, s, x, y, c, shadow);
        StringBuilder b = new StringBuilder();
        s.accept((i, st, cp) -> {
            b.appendCodePoint(cp);
            return true;
        });
        Matrix4f m = pose().last().pose();
        float X = m.m00() * x + m.m30(), W = f.width(s) * m.m00();
        if (X >= left && X + W <= right) return super.drawString(f, s, x, y, c, shadow);
        return drawString(f, b.toString(), x, y, c, shadow);
    }

    /** Trop long : le texte défile (au lieu d'être coupé avec « … »). */
    private static String cut(Font f, String s, int w) {
        if (s.endsWith("…")) s = s.substring(0, s.length() - 1);
        return Ui.clip(f, s, w);
    }
}
