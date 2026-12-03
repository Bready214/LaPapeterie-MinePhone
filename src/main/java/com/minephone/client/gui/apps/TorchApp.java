package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

/** Lampe torche intégrée : un gros interrupteur. */
public class TorchApp extends App {
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean on = ClientPhone.torch;
        g.fill(x, y, x + w, y + h, on ? 0xFF1C1C10 : 0xFF000000);
        Ui.centered(g, on ? "Lampe allumée" : "Lampe éteinte", x + w / 2, y + TOP + 14, 0xFFFFFFFF);
        int bw = Math.min(46, w / 3), bh = bw * 2, bx = x + (w - bw) / 2, by = y + (h - bh) / 2;
        Ui.roundRect(g, bx, by, bw, bh, bw / 2, on ? 0xFFF2F2F7 : 0xFF3A3A3C);
        int kr = bw / 2 - 4;
        Ui.circle(g, bx + bw / 2, on ? by + bh - bw / 2 : by + bw / 2, kr, on ? 0xFFFFD60A : 0xFF8E8E93);
        os.hit(bx, by, bw, bh, () -> ClientPhone.send("torch"));
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
