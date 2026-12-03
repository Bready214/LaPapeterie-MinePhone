package com.minephone.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Une application du téléphone. Elle dessine dans la zone de l'écran (x, y, w, h) ; la barre d'état
 * occupe les {@link #TOP} premiers pixels. Les zones cliquables se déclarent pendant le rendu avec
 * {@link PhoneScreen#hit}.
 */
public abstract class App {
    public static final int TOP = 16;
    protected PhoneScreen os;
    protected Font font;
    protected int x, y, w, h;

    public void attach(PhoneScreen os, int x, int y, int w, int h) {
        this.os = os;
        this.font = Ui.font();
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    /** Ouverture (arg : page à afficher, ex. "conv:0612345678"). */
    public void open(String arg) {}

    public void tick() {}

    public abstract void render(GuiGraphics g, int mx, int my, float pt);

    public boolean scroll(double mx, double my, double d) {
        return false;
    }

    public boolean drag(double mx, double my, double dx, double dy) {
        return false;
    }

    public void release(double mx, double my) {}

    public boolean key(int key, int scan, int mods) {
        return false;
    }

    public boolean chr(char c) {
        return false;
    }

    /** Retour (Échap / geste) : true si l'app a géré (page précédente), sinon retour à l'accueil. */
    public boolean back() {
        return false;
    }

    /** Barre d'état claire (texte blanc) ? */
    public boolean lightStatus() {
        return Ui.dark();
    }

    public void close() {}

    /** L'écran peut passer en paysage (vidéos, photos) ? */
    public boolean landscapeOk() {
        return false;
    }

    // ---------- Composants communs ----------

    /** Barre de navigation : retour à gauche, titre centré, action à droite. */
    protected void navBar(GuiGraphics g, String title, String backLabel, Runnable onBack, String action, Runnable onAction) {
        int ny = y + TOP;
        g.fill(x, ny, x + w, ny + 18, Ui.dark() ? 0xF0121212 : 0xF0F7F7F9);
        g.fill(x, ny + 18, x + w, ny + 19, Ui.sep());
        int side = 0;
        String back = null;
        if (backLabel != null) {
            back = "‹ " + Ui.clip(font, backLabel, Math.max(10, w / 3 - 12));
            side = font.width(back) + 8;
        }
        String act = action == null ? null : Ui.clip(font, action, Math.max(10, w / 3 - 8));
        if (act != null) side = Math.max(side, font.width(act) + 10);
        int tw = w - 2 * side - 4;
        if (tw >= 20 && title != null && !title.isEmpty()) Ui.fit(g, title, x + w / 2f, ny + 5, tw, 1f, Ui.fg(), true);
        if (back != null) {
            Ui.text(g, back, x + 4, ny + 5, Ui.BLUE);
            os.hit(x, ny, font.width(back) + 8, 18, onBack);
        }
        if (act != null) {
            action = act;
            int aw = font.width(action);
            Ui.text(g, action, x + w - aw - 5, ny + 5, Ui.BLUE);
            os.hit(x + w - aw - 9, ny, aw + 9, 18, onAction);
        }
    }

    /** Grand titre iOS. */
    protected void largeTitle(GuiGraphics g, String title, int ty) {
        Ui.scaled(g, title, x + 8, ty, 1.6f, Ui.fg(), false);
    }

    protected void toggle(GuiGraphics g, int tx, int ty, boolean on, Runnable click) {
        Ui.roundRect(g, tx, ty, 22, 12, 6, on ? Ui.GREEN : (Ui.dark() ? 0xFF39393D : 0xFFE5E5EA));
        Ui.circle(g, on ? tx + 16 : tx + 6, ty + 6, 5, 0xFFFFFFFF);
        os.hit(tx - 2, ty - 2, 26, 16, click);
    }

    protected void button(GuiGraphics g, String label, int bx, int by, int bw, int bh, int color, Runnable click) {
        Ui.roundRect(g, bx, by, bw, bh, Math.min(8, bh / 2), color);
        Ui.fit(g, label, bx + bw / 2, by + (bh - 8) / 2, bw - 6, 1f, 0xFFFFFFFF, true);
        os.hit(bx, by, bw, bh, click);
    }

    /** Curseur horizontal 0..100. */
    protected int slider(GuiGraphics g, int sx, int sy, int sw, int value, java.util.function.IntConsumer set) {
        g.fill(sx, sy + 3, sx + sw, sy + 5, Ui.sep());
        int k = sx + sw * value / 100;
        g.fill(sx, sy + 3, k, sy + 5, Ui.BLUE);
        Ui.circle(g, k, sy + 4, 5, 0xFFFFFFFF);
        os.dragHit(sx - 4, sy - 4, sw + 8, 16, (mx, my) -> set.accept((int) Math.max(0, Math.min(100, (mx - sx) * 100 / sw))));
        return value;
    }
}
