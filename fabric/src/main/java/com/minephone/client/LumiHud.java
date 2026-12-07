package com.minephone.client;

import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Bulle de Lumi en haut de l'écran (quand le téléphone n'est pas ouvert). */
public final class LumiHud {
    private LumiHud() {}

    public static void render(GuiGraphics g, int sw, int sh) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof com.minephone.client.gui.PhoneScreen || mc.options.hideGui) return;
        String st = Lumi.state;
        boolean active = st.equals("listening") || st.equals("thinking") || st.equals("speaking");
        if (!active && System.currentTimeMillis() - Lumi.shownAt > 4000) return;
        if (st.equals("off") || (st.equals("idle") && Lumi.answer.isEmpty())) return;
        if (st.equals("loading")) return;
        var font = mc.font;
        String a = Lumi.answer, h = Lumi.heard;
        int w = Math.min(260, sw - 20);
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (!h.isEmpty()) lines.addAll(Ui.wrap(font, "§7« " + h + " »", w - 40));
        if (!a.isEmpty()) lines.addAll(Ui.wrap(font, a, w - 40));
        int bh = Math.max(26, 8 + lines.size() * 10), x = (sw - w) / 2, y = 6;
        Ui.roundRect(g, x, y, w, bh, 12, 0xE0101018);
        long t = System.currentTimeMillis();
        float pulse = st.equals("listening") ? 0.6f + Lumi.level * 2 + (float) Math.sin(t / 150.0) * 0.1f : 0.8f;
        int r = (int) (7 + 3 * Math.min(1.2f, pulse)), cx = x + 16, cy = y + bh / 2;
        Ui.circle(g, cx, cy, r, 0xFF7A5CFF);
        Ui.circle(g, cx - 1, cy - 1, Math.max(2, r - 3), 0xFF34C8FF);
        Ui.circle(g, cx + 1, cy + 1, Math.max(1, r - 6), 0xFFFF5CC8);
        int ly = y + (bh - lines.size() * 10) / 2 + 1;
        for (String l : lines) {
            g.drawString(font, l, x + 32, ly, 0xFFFFFFFF, false);
            ly += 10;
        }
    }
}
