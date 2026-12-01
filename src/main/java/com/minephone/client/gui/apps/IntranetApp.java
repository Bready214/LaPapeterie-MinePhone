package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Internet du téléphone : le même navigateur et les mêmes sites que l'ordinateur (intranet du mod,
 * sans Google ni Chromium), affichés à l'échelle de l'écran.
 */
public class IntranetApp extends App {
    private static final int VIRTUAL_W = 230;
    private BrowserWin win;
    private ComputerScreen host;
    private String start = "";

    @Override
    public void open(String arg) {
        start = arg;
    }

    private void ensure() {
        if (host != null) return;
        win = new BrowserWin(start);
        host = ComputerScreen.embedded(win);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        ensure();
        host.online = ClientPhone.internet();
        host.ssid = ClientPhone.settings().getString("wifiSsid");
        g.fill(x, y, x + w, y + h, 0xFFFFFFFF);
        host.renderEmbedded(g, x, y + TOP, w, h - TOP - 10, VIRTUAL_W, mx, my);
        g.fill(x, y + h - 10, x + w, y + h, Ui.bg());
    }

    /** Appelé par l'écran du téléphone avant ses propres zones cliquables. */
    public boolean click(double mx, double my) {
        if (host == null || my < y + TOP || my > y + h - 10) return false;
        return host.clickEmbedded(mx, my);
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        return host != null && host.keyEmbedded(key);
    }

    @Override
    public boolean chr(char c) {
        return host != null && host.charEmbedded(c);
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (win != null) win.scroll(d);
        return true;
    }

    @Override
    public boolean lightStatus() {
        return Ui.dark();
    }
}
