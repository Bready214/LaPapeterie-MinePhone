package com.minephone.client.gui.apps;

import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Météo du monde : biome, température, pluie/orage, heure du jeu et prévisions de la journée. */
public class WeatherApp extends App {
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        boolean rain = level != null && level.isRaining(), storm = level != null && level.isThundering();
        boolean night = level != null && level.isNight();
        int top = storm ? 0xFF2C3440 : rain ? 0xFF4A5A6E : night ? 0xFF0B1A3A : 0xFF3D8FE0;
        int bot = storm ? 0xFF12161C : rain ? 0xFF283240 : night ? 0xFF02060F : 0xFF8CC8F5;
        g.fillGradient(x, y, x + w, y + h, top, bot);
        if (level == null || mc.player == null) return;
        var pos = mc.player.blockPosition();
        var biome = level.getBiome(pos);
        String name = biome.unwrapKey().map(k -> k.location().getPath().replace('_', ' ')).orElse("?");
        name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        float t = biome.value().getBaseTemperature();
        int temp = Math.round(t * 20 - 2 - (night ? 5 : 0) - (rain ? 3 : 0) - Math.max(0, pos.getY() - 90) / 10f);
        boolean snow = rain && biome.value().coldEnoughToSnow(pos);
        String cond = storm ? "Orages" : snow ? "Neige" : rain ? "Pluie" : night ? "Dégagé" : "Ensoleillé";
        Ui.centered(g, "Ma position", x + w / 2, y + TOP + 10, 0xFFFFFFFF);
        Ui.centered(g, name, x + w / 2, y + TOP + 22, 0xFFE0E8F0);
        Ui.scaled(g, temp + "°", x + w / 2f + 4, y + TOP + 36, 4f, 0xFFFFFFFF, true);
        Ui.centered(g, cond, x + w / 2, y + TOP + 76, 0xFFFFFFFF);
        Ui.centered(g, "H:" + (temp + 4) + "°  B:" + (temp - 6) + "°", x + w / 2, y + TOP + 88, 0xFFE0E8F0);
        // Prévisions heure par heure (heures du jeu)
        int cy = y + TOP + 106;
        Ui.roundRect(g, x + 8, cy, w - 16, 62, 10, 0x40FFFFFF);
        g.drawString(font, "PRÉVISIONS (HEURE DU JEU)", x + 14, cy + 5, 0xC0FFFFFF, false);
        long dt = (level.getDayTime() + 6000) % 24000;
        for (int i = 0; i < 5; i++) {
            int hour = (int) ((dt / 1000 + i) % 24);
            int cx = x + 8 + (w - 16) * (2 * i + 1) / 10;
            Ui.centered(g, i == 0 ? "Maint." : hour + "h", cx, cy + 18, 0xFFFFFFFF);
            boolean n = hour < 6 || hour >= 19;
            String icon = rain ? (storm ? "⚡" : snow ? "❄" : "☂") : n ? "☾" : "☀";
            Ui.scaled(g, icon, cx, cy + 30, 1.3f, rain ? 0xFFFFFFFF : n ? 0xFFE0E0FF : 0xFFFFD60A, true);
            Ui.centered(g, (temp - (n ? 4 : 0) + (i % 2)) + "°", cx, cy + 46, 0xFFFFFFFF);
        }
        cy += 70;
        Ui.roundRect(g, x + 8, cy, (w - 24) / 2, 44, 10, 0x40FFFFFF);
        Ui.roundRect(g, x + 16 + (w - 24) / 2, cy, (w - 24) / 2, 44, 10, 0x40FFFFFF);
        g.drawString(font, "JOUR", x + 14, cy + 5, 0xC0FFFFFF, false);
        Ui.scaled(g, String.valueOf(level.getDayTime() / 24000 + 1), x + 14, cy + 18, 2f, 0xFFFFFFFF, false);
        g.drawString(font, "LUNE", x + 22 + (w - 24) / 2, cy + 5, 0xC0FFFFFF, false);
        String[] phases = {"Pleine", "Gibbeuse", "Dernier qu.", "Croissant", "Nouvelle", "Croissant", "Premier qu.", "Gibbeuse"};
        g.drawString(font, Ui.clip(font, phases[level.getMoonPhase()], (w - 24) / 2 - 10), x + 22 + (w - 24) / 2, cy + 22, 0xFFFFFFFF, false);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
