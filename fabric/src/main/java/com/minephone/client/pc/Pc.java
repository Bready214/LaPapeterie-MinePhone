package com.minephone.client.pc;

import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Petits outils de dessin de l'ordinateur. */
public final class Pc {
    static int accent = 0xFF0067C0;

    private Pc() {}

    public static int accent() {
        return accent;
    }

    /** Réglages › Écran › Police : police Minecraft d'origine (par défaut) ou police lisse. */
    public static boolean smooth;

    public static Font font() {
        return smooth ? com.minephone.client.Hd.smooth() : net.minecraft.client.Minecraft.getInstance().font;
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        Ui.roundRect(g, x, y, w, h, r, c);
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
        g.fill(x, y + 2, x + 1, y + h - 2, c);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
    }

    public static String clip(String s, int w) {
        return Ui.clip(font(), s, w);
    }

    public static List<String> wrap(String s, int w) {
        return Ui.wrap(font(), s, w);
    }

    public static void text(GuiGraphics g, String s, int x, int y, int c) {
        g.drawString(font(), s, x, y, c, false);
    }

    public static void scaled(GuiGraphics g, String s, float x, float y, float sc, int c) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(font(), s, 0, 0, c, false);
        g.pose().popPose();
    }

    public static void centered(GuiGraphics g, String s, int cx, int y, int c) {
        g.drawString(font(), s, cx - font().width(s) / 2, y, c, false);
    }

    /** Logo « fenêtre » à 4 carreaux. */
    public static void winLogo(GuiGraphics g, int x, int y, int s, int c) {
        int h = s / 2 - 1;
        g.fill(x, y, x + h, y + h, c);
        g.fill(x + h + 2, y, x + s, y + h, c);
        g.fill(x, y + h + 2, x + h, y + s, c);
        g.fill(x + h + 2, y + h + 2, x + s, y + s, c);
    }

    /** Icône d'application de l'ordinateur. */
    public static void icon(GuiGraphics g, String id, int x, int y, int s) {
        float k = s / 16f;
        switch (id) {
            case "browser" -> {
                Ui.circle(g, x + s / 2, y + s / 2, s / 2, 0xFF1A8FE3);
                Ui.circle(g, x + s / 2, y + s / 2, (int) (s / 2 - 3 * k), 0xFF3FC4A4);
                g.fill(x + (int) (5 * k), y + (int) (7 * k), x + (int) (12 * k), y + (int) (10 * k), 0xFFFFFFFF);
            }
            case "chrome" -> {
                Ui.circle(g, x + s / 2, y + s / 2, s / 2, 0xFFDB4437);
                g.fill(x + s / 2, y + s / 2, x + s, y + s, 0xFF0F9D58);
                g.fill(x, y + s / 2, x + s / 2, y + s, 0xFFF4B400);
                Ui.circle(g, x + s / 2, y + s / 2, (int) (4 * k), 0xFFFFFFFF);
                Ui.circle(g, x + s / 2, y + s / 2, (int) (3 * k), 0xFF4285F4);
            }
            case "settings" -> {
                Ui.circle(g, x + s / 2, y + s / 2, s / 2, 0xFF6B6B6B);
                Ui.circle(g, x + s / 2, y + s / 2, (int) (3 * k), 0xFFE0E0E0);
            }
            case "notepad" -> {
                g.fill(x + (int) (2 * k), y, x + s - (int) (2 * k), y + s, 0xFFF4F4F4);
                g.fill(x + (int) (2 * k), y, x + s - (int) (2 * k), y + (int) (3 * k), 0xFF3A8EE6);
                for (int i = 0; i < 3; i++)
                    g.fill(x + (int) (4 * k), y + (int) ((6 + i * 3) * k), x + s - (int) (4 * k), y + (int) ((6 + i * 3) * k) + 1, 0xFF9A9A9A);
            }
            case "explorer" -> {
                g.fill(x, y + (int) (3 * k), x + s, y + s - (int) (1 * k), 0xFFF2C14E);
                g.fill(x, y + (int) (2 * k), x + (int) (7 * k), y + (int) (4 * k), 0xFFE0A82E);
            }
            case "bank" -> com.minephone.client.gui.Logos.creditCraftIcon(g, x, y, s);
            case "gps" -> com.minephone.client.gui.Apps.drawIcon(g, "gps", x, y, s);
            case "lumi" -> com.minephone.client.gui.Apps.drawIcon(g, "lumi", x, y, s);
            case "gov" -> {
                g.fill(x, y, x + s / 3, y + s, 0xFF000091);
                g.fill(x + s / 3, y, x + s * 2 / 3, y + s, 0xFFFFFFFF);
                g.fill(x + s * 2 / 3, y, x + s, y + s, 0xFFE1000F);
            }
            case "photos" -> {
                Ui.roundRect(g, x, y + (int) (2 * k), s, s - (int) (4 * k), (int) (2 * k), 0xFF2D7DD2);
                Ui.circle(g, x + (int) (5 * k), y + (int) (6 * k), Math.max(1, (int) (2 * k)), 0xFFFFE08A);
                g.fill(x + (int) (2 * k), y + (int) (10 * k), x + s - (int) (2 * k), y + s - (int) (3 * k), 0xFF5BC27A);
            }
            case "mail" -> {
                Ui.roundRect(g, x, y + (int) (3 * k), s, s - (int) (6 * k), (int) (2 * k), 0xFF0F6CBD);
                for (int i = 0; i < s / 2; i++) {
                    g.fill(x + i, y + (int) (3 * k) + i / 2, x + i + 1, y + (int) (3 * k) + i / 2 + 1, 0xFFFFFFFF);
                    g.fill(x + s - 1 - i, y + (int) (3 * k) + i / 2, x + s - i, y + (int) (3 * k) + i / 2 + 1, 0xFFFFFFFF);
                }
            }
            case "trash" -> {
                g.fill(x + (int) (3 * k), y + (int) (4 * k), x + s - (int) (3 * k), y + s, 0xFFB8C4D0);
                g.fill(x + (int) (2 * k), y + (int) (2 * k), x + s - (int) (2 * k), y + (int) (4 * k), 0xFF8C98A4);
            }
            default -> Ui.roundRect(g, x, y, s, s, 3, 0xFF888888);
        }
    }
}
