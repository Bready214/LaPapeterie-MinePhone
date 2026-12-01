package com.minephone.client.pc;

import net.minecraft.client.gui.GuiGraphics;

/** Une fenêtre de l'ordinateur (barre de titre gérée par l'écran). */
public abstract class Win {
    public static final int BAR = 16;
    public String title;
    public final String icon;
    public int x, y, w, h;
    public boolean maximized, minimized;
    protected ComputerScreen os;

    protected Win(String title, String icon, int w, int h) {
        this.title = title;
        this.icon = icon;
        this.w = w;
        this.h = h;
    }

    /** Contenu, dans la zone (cx, cy, cw, ch) sous la barre de titre. */
    public abstract void render(GuiGraphics g, int cx, int cy, int cw, int ch, int mx, int my);

    public boolean key(int key) {
        return false;
    }

    public boolean chr(char c) {
        return false;
    }

    public void scroll(double d) {}

    public void tick() {}

    public void closed() {}
}
