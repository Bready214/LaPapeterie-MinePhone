package com.minephone.client.gui.apps;

import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Boussole : cap du joueur, cadran qui tourne et coordonnées. */
public class CompassApp extends App {
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        float yaw = (p.getViewYRot(pt) % 360 + 360 + 180) % 360; // 0 = nord
        int heading = Math.round(yaw) % 360;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};
        String dir = dirs[Math.round(heading / 45f) % 8];
        int cx = x + w / 2, cy = y + TOP + 14 + (w / 2 - 14), r = w / 2 - 14;
        for (int a = 0; a < 360; a += 5) {
            double ang = Math.toRadians(a - yaw - 90);
            int len = a % 30 == 0 ? 8 : 4;
            for (int k = 0; k < len; k++) {
                int px = cx + (int) Math.round(Math.cos(ang) * (r - k)), py = cy + (int) Math.round(Math.sin(ang) * (r - k));
                g.fill(px, py, px + 1, py + 1, a == 0 ? Ui.RED : 0xFFFFFFFF);
            }
            if (a % 90 == 0) {
                String l = a == 0 ? "N" : a == 90 ? "E" : a == 180 ? "S" : "O";
                Ui.centered(g, l, cx + (int) (Math.cos(ang) * (r - 18)), cy + (int) (Math.sin(ang) * (r - 18)) - 4, a == 0 ? Ui.RED : 0xFFFFFFFF);
            }
        }
        g.fill(cx - 1, cy - r - 6, cx + 1, cy - r + 10, 0xFFFFFFFF);
        g.fill(cx - 8, cy, cx + 9, cy + 1, 0x80FFFFFF);
        g.fill(cx, cy - 8, cx + 1, cy + 9, 0x80FFFFFF);
        var pos = p.blockPosition();
        // Comme sur iPhone : grand cap et direction sous le cadran, puis position et altitude
        int ty = cy + r + 14;
        Ui.scaled(g, heading + "° " + dir, x + w / 2f, ty, 2.6f, 0xFFFFFFFF, true);
        Ui.centered(g, "X " + pos.getX() + "   Z " + pos.getZ(), x + w / 2, ty + 30, 0xFFC8C8CC);
        Ui.centered(g, "Altitude " + pos.getY() + " m", x + w / 2, ty + 42, 0xFF8E8E93);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
