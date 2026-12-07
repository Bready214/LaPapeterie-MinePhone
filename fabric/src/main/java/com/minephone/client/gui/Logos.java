package com.minephone.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Logos dessinés des marques internes (sans texture). */
public final class Logos {
    public static final int CC_NAVY = 0xFF0B2E4F, CC_TEAL = 0xFF00A884, CC_MINT = 0xFF5CE0B8;

    private Logos() {}

    /** Monogramme CréditCraft : deux « C » imbriqués (bleu nuit + vert menthe) sur fond {@code bg}. */
    public static void creditCraftMark(GuiGraphics g, int x, int y, int s, int bg) {
        int cx = x + s / 2, cy = y + s / 2;
        int r1 = s / 2, r2 = Math.max(1, s * 30 / 100), r3 = Math.max(1, s * 20 / 100);
        Ui.circle(g, cx, cy, r1, CC_TEAL);
        Ui.circle(g, cx, cy, Math.max(1, r1 - Math.max(2, s / 7)), bg);
        Ui.circle(g, cx + s / 10, cy, r2, CC_MINT);
        Ui.circle(g, cx + s / 10, cy, Math.max(1, r2 - Math.max(1, s / 9)), bg);
        Ui.circle(g, cx + s / 10, cy, Math.max(1, r3 / 2), CC_MINT);
        // Ouverture des « C » à droite
        g.fill(cx + s / 8, cy - Math.max(1, s / 9), x + s + 1, cy + Math.max(1, s / 9) + 1, bg);
    }

    /** Icône d'appli CréditCraft (carré arrondi bleu nuit + monogramme). */
    public static void creditCraftIcon(GuiGraphics g, int x, int y, int s) {
        int r = Math.max(3, s * 22 / 100);
        Ui.roundRectV(g, x, y, s, s, r, 0xFF123E66, CC_NAVY);
        int m = s * 18 / 100;
        creditCraftMark(g, x + m, y + m, s - 2 * m, 0xFF0F3558);
    }

    /** Logo complet : monogramme + « CréditCraft ». */
    public static void creditCraftWordmark(GuiGraphics g, int x, int y, int h, int textColor, int bg) {
        creditCraftMark(g, x, y, h, bg);
        float sc = h / 10f;
        Ui.scaled(g, "§lCrédit§r", x + h + 4, y + (int) (h / 2f - 4 * sc), sc, textColor, false);
        int cw = (int) (Ui.font().width("§lCrédit") * sc);
        Ui.scaled(g, "Craft", x + h + 4 + cw, y + (int) (h / 2f - 4 * sc), sc, CC_TEAL, false);
    }
}
