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
        var wi = com.minephone.client.ClientWeather.current();
        boolean snow = wi.snow();
        int temp = wi.temp();
        String cond = storm ? "Orages" : snow ? "Neige" : rain ? "Pluie" : night ? "Dégagé" : "Ensoleillé";
        Ui.centered(g, wi.zone() ? "➤ Ma position" : "Ma position", x + w / 2, y + TOP + 6, 0xC0FFFFFF);
        Ui.scaled(g, Ui.clip(font, wi.place(), (int) ((w - 16) / 1.4f)), x + w / 2f, y + TOP + 16, 1.4f, 0xFFFFFFFF, true);
        Ui.centered(g, wi.country(), x + w / 2, y + TOP + 30, 0xFFE0E8F0);
        Ui.scaled(g, temp + "°", x + w / 2f + 4, y + TOP + 42, 3.6f, 0xFFFFFFFF, true);
        Ui.centered(g, cond, x + w / 2, y + TOP + 78, 0xFFFFFFFF);
        var zt = wi.zone() ? com.minephone.client.ClientWeather.zoneAt(level.dimension().location().toString(),
                mc.player.getBlockX(), mc.player.getBlockZ()) : null;
        int base = zt != null ? zt.getInt("base") : temp;
        Ui.centered(g, "H:" + (base + 5 - (rain ? 3 : 0)) + "°  B:" + (base - 5 - (rain ? 3 : 0)) + "°", x + w / 2, y + TOP + 90, 0xFFE0E8F0);
        // Prévisions heure par heure (heures du jeu)
        int cy = y + TOP + 104;
        Ui.roundRect(g, x + 8, cy, w - 16, 62, 10, 0x40FFFFFF);
        Ui.fit(g, forecastLine(level.getDayTime()), x + 14, cy + 5, w - 30, 1f, 0xC0FFFFFF, false);
        int col = (w - 16) / 5 - 2;
        long dt = fr.lapapeterie.temps.Horloge.hour(level.getDayTime()) * 1000L;
        for (int i = 0; i < 5; i++) {
            int hour = (int) ((dt / 1000 + i) % 24);
            int cx = x + 8 + (w - 16) * (2 * i + 1) / 10;
            Ui.fit(g, i == 0 ? "Maint." : hour + "h", cx, cy + 18, col, 1f, 0xFFFFFFFF, true);
            long at = (long) fr.lapapeterie.temps.Horloge.dayTimeOf(fr.lapapeterie.temps.Horloge.clockOf(level.getDayTime()) + i * 1000);
            // Maintenant : la météo réelle ; ensuite : la météo prévue par La Papeterie - Temps
            var ty = i == 0 ? null : fr.lapapeterie.temps.Meteo.typeA(at);
            boolean rh = ty == null ? rain : ty != fr.lapapeterie.temps.Prevision.Type.CLAIR;
            boolean sh = ty == null ? storm : ty == fr.lapapeterie.temps.Prevision.Type.ORAGE;
            boolean n = hour < 6 || hour >= 19;
            String icon = rh ? (sh ? "⚡" : snow ? "❄" : "☂") : n ? "☾" : "☀";
            Ui.fit(g, icon, cx, cy + 30, col, 1.3f, rh ? 0xFFFFFFFF : n ? 0xFFE0E0FF : 0xFFFFD60A, true);
            int ht = com.minephone.client.ClientWeather.tempAt(base, at, rh);
            if (!wi.zone()) ht = temp + (ht - com.minephone.client.ClientWeather.tempAt(base, level.getDayTime(), rain));
            Ui.fit(g, ht + "°", cx, cy + 46, col, 1f, 0xFFFFFFFF, true);
        }
        cy += 70;
        Ui.roundRect(g, x + 8, cy, (w - 24) / 2, 44, 10, 0x40FFFFFF);
        Ui.roundRect(g, x + 16 + (w - 24) / 2, cy, (w - 24) / 2, 44, 10, 0x40FFFFFF);
        g.drawString(font, "JOUR", x + 14, cy + 5, 0xC0FFFFFF, false);
        Ui.scaled(g, String.valueOf(fr.lapapeterie.temps.WorldCalendar.dayOf(level.getDayTime()) + 1), x + 14, cy + 18, 2f, 0xFFFFFFFF, false);
        g.drawString(font, "LUNE", x + 22 + (w - 24) / 2, cy + 5, 0xC0FFFFFF, false);
        String[] phases = {"Pleine", "Gibbeuse", "Dernier qu.", "Croissant", "Nouvelle", "Croissant", "Premier qu.", "Gibbeuse"};
        g.drawString(font, Ui.clip(font, phases[level.getMoonPhase()], (w - 24) / 2 - 10), x + 22 + (w - 24) / 2, cy + 22, 0xFFFFFFFF, false);
        // Lever et coucher du soleil du jour, selon la saison (La Papeterie - Temps) 
        cy += 52;
        Ui.roundRect(g, x + 8, cy, (w - 24) / 2, 34, 10, 0x40FFFFFF);
        Ui.roundRect(g, x + 16 + (w - 24) / 2, cy, (w - 24) / 2, 34, 10, 0x40FFFFFF);
        g.drawString(font, "LEVER", x + 14, cy + 5, 0xC0FFFFFF, false);
        g.drawString(font, "☀ " + fr.lapapeterie.temps.Horloge.sunriseText(level.getDayTime()), x + 14, cy + 19, 0xFFFFD60A, false);
        g.drawString(font, "COUCHER", x + 22 + (w - 24) / 2, cy + 5, 0xC0FFFFFF, false);
        g.drawString(font, "☾ " + fr.lapapeterie.temps.Horloge.sunsetText(level.getDayTime()), x + 22 + (w - 24) / 2, cy + 19, 0xFFE0E0FF, false);
    }

    /** « Pluie vers 14:00 », « Orage demain vers 9:30 », « Fin de la pluie vers 18:30 »… (prévisions de Temps). */
    private static String forecastLine(long now) {
        var cur = fr.lapapeterie.temps.Meteo.actuelle(now);
        if (cur != null && cur.type() != fr.lapapeterie.temps.Prevision.Type.CLAIR)
            return "Fin " + (cur.type() == fr.lapapeterie.temps.Prevision.Type.ORAGE ? "de l'orage" : "de la pluie") + " " + when(now, cur.fin());
        var p = fr.lapapeterie.temps.Meteo.prochainePluie(now);
        if (p == null) return "Pas de pluie prévue";
        return p.type().nom + " " + when(now, p.debut());
    }

    private static String when(long now, long t) {
        long d = fr.lapapeterie.temps.WorldCalendar.dayOf(t) - fr.lapapeterie.temps.WorldCalendar.dayOf(now);
        String day = d == 0 ? "" : d == 1 ? "demain " : fr.lapapeterie.temps.WorldCalendar.ofTime(t).shortText() + " ";
        return day + "vers " + fr.lapapeterie.temps.Horloge.text(t);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
