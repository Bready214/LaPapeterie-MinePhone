package com.minephone.client.gui.apps;

import com.minephone.client.ClientWeather;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import fr.lapapeterie.temps.Horloge;
import fr.lapapeterie.temps.Meteo;
import fr.lapapeterie.temps.Prevision;
import fr.lapapeterie.temps.WorldCalendar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Météo façon iPhone : en-tête, prévisions heure par heure (24 h, glissables) et sur 14 jours, soleil et lune. */
public class WeatherApp extends App {
    private static final int DAYS = 14, HOURS = 24, HW = 30;
    private double scrollY, scrollX;
    private int contentH, hourY;

    @Override
    public void open(String arg) {
        scrollY = scrollX = 0;
    }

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
        var wi = ClientWeather.current();
        boolean cold = level.getBiome(mc.player.blockPosition()).value().coldEnoughToSnow(mc.player.blockPosition());
        int temp = wi.temp();
        long now = level.getDayTime();
        var zt = wi.zone() ? ClientWeather.zoneAt(level.dimension().location().toString(), mc.player.getBlockX(), mc.player.getBlockZ()) : null;
        int base = zt != null ? zt.getInt("base") : temp;
        int off = wi.zone() ? 0 : temp - ClientWeather.tempAt(base, now, rain); // hors ville : on suit la température du biome

        double clock = Horloge.clockOf(now), dayStart = clock - Horloge.minuteOfDay(now) * 1000.0 / 60;
        int[] lo = new int[DAYS], hi = new int[DAYS];
        Prevision.Type[] dayType = new Prevision.Type[DAYS];
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int d = 0; d < DAYS; d++) {
            lo[d] = Integer.MAX_VALUE;
            hi[d] = Integer.MIN_VALUE;
            int wet = 0;
            dayType[d] = Prevision.Type.CLAIR;
            for (int hr = 0; hr < 24; hr++) {
                long at = (long) Horloge.dayTimeOf(dayStart + d * 24000.0 + hr * 1000);
                Prevision.Type ty = Meteo.typeA(at);
                boolean r = ty != null && ty != Prevision.Type.CLAIR;
                int t = ClientWeather.tempAt(base, at, r) + off;
                lo[d] = Math.min(lo[d], t);
                hi[d] = Math.max(hi[d], t);
                if (ty == Prevision.Type.ORAGE) dayType[d] = Prevision.Type.ORAGE;
                if (r) wet++;
            }
            if (dayType[d] != Prevision.Type.ORAGE && wet >= 4) dayType[d] = Prevision.Type.PLUIE;
            min = Math.min(min, lo[d]);
            max = Math.max(max, hi[d]);
        }

        int y0 = y + TOP;
        os.pushClip(g, x, y0, x + w, y + h);
        int cy = y0 + 8 - (int) scrollY;
        String cond = storm ? "Orages" : wi.snow() ? "Neige" : rain ? "Pluie" : night ? "Dégagé" : "Ensoleillé";
        Ui.centered(g, wi.zone() ? "➤ Ma position" : "Ma position", x + w / 2, cy, 0xC0FFFFFF);
        for (String l : Ui.wrap(font, wi.place(), (int) ((w - 16) / 1.4f))) {
            Ui.scaled(g, l, x + w / 2f, cy + 11, 1.4f, 0xFFFFFFFF, true);
            cy += 13;
        }
        Ui.centered(g, wi.country(), x + w / 2, cy + 12, 0xFFE0E8F0);
        Ui.scaled(g, temp + "°", x + w / 2f + 4, cy + 24, 3.6f, 0xFFFFFFFF, true);
        Ui.centered(g, cond, x + w / 2, cy + 60, 0xFFFFFFFF);
        Ui.centered(g, "H:" + hi[0] + "°  B:" + lo[0] + "°", x + w / 2, cy + 72, 0xFFE0E8F0);
        cy += 90;

        // Heure par heure, sur 24 h, glissable à l'horizontale
        int cw = w - 16;
        var fl = Ui.wrap(font, forecastLine(now), cw - 12);
        Ui.roundRect(g, x + 8, cy, cw, 60 + fl.size() * 10, 10, 0x33000000);
        for (String l : fl) {
            g.drawString(font, l, x + 14, cy + 6, 0xD0FFFFFF, false);
            cy += 10;
        }
        g.fill(x + 14, cy + 1, x + 8 + cw - 6, cy + 2, 0x30FFFFFF);
        hourY = cy;
        scrollX = Math.max(0, Math.min(scrollX, HOURS * HW - (cw - 8)));
        os.pushClip(g, x + 12, cy, x + 4 + cw, cy + 60);
        long hNow = Horloge.hour(now);
        for (int i = 0; i < HOURS; i++) {
            int hour = (int) ((hNow + i) % 24);
            int cx = x + 12 + HW / 2 + i * HW - (int) scrollX;
            long at = (long) Horloge.dayTimeOf(clock + i * 1000);
            Prevision.Type ty = i == 0 ? null : Meteo.typeA(at);
            boolean rh = ty == null ? rain : ty != Prevision.Type.CLAIR, sh = ty == null ? storm : ty == Prevision.Type.ORAGE;
            boolean n = hour < 6 || hour >= 19;
            Ui.centered(g, i == 0 ? "Maint." : hour + "h", cx, cy + 6, 0xFFFFFFFF);
            icon(g, rh, sh, cold && rh, n, cx, cy + 20);
            Ui.centered(g, (ClientWeather.tempAt(base, at, rh) + off) + "°", cx, cy + 38, 0xFFFFFFFF);
        }
        os.popClip(g);
        cy += 58;

        // 14 jours : jour, icône, mini, barre, maxi
        int rowH = 18;
        Ui.roundRect(g, x + 8, cy, cw, 20 + DAYS * rowH, 10, 0x33000000);
        g.drawString(font, "📅 PRÉVISIONS SUR 14 JOURS", x + 14, cy + 6, 0xB0FFFFFF, false);
        cy += 18;
        int barX = x + 8 + cw * 48 / 100, barW = cw * 30 / 100;
        for (int d = 0; d < DAYS; d++) {
            g.fill(x + 14, cy, x + 2 + cw, cy + 1, 0x25FFFFFF);
            long at = (long) Horloge.dayTimeOf(dayStart + d * 24000.0 + 12000);
            String name = d == 0 ? "Auj." : Ui.clip(font, WorldCalendar.ofTime(at).weekdayName(), 26);
            int ry = cy + 5;
            g.drawString(font, name, x + 14, ry, 0xFFFFFFFF, false);
            boolean r = dayType[d] != Prevision.Type.CLAIR;
            icon(g, r, dayType[d] == Prevision.Type.ORAGE, cold && r, false, x + 8 + cw * 30 / 100, ry - 1);
            String l = lo[d] + "°";
            g.drawString(font, l, barX - 4 - font.width(l), ry, 0xA0FFFFFF, false);
            g.drawString(font, hi[d] + "°", barX + barW + 4, ry, 0xFFFFFFFF, false);
            Ui.roundRect(g, barX, ry + 3, barW, 3, 1, 0x40000000);
            float span = Math.max(1, max - min);
            int a = barX + Math.round((lo[d] - min) / span * barW), b = barX + Math.round((hi[d] - min) / span * barW);
            int col = Ui.mix(0xFF5AC8FA, 0xFFFF9500, ((lo[d] + hi[d]) / 2f - min) / span);
            Ui.roundRect(g, a, ry + 3, Math.max(3, b - a), 3, 1, col);
            if (d == 0) Ui.circle(g, barX + Math.round((temp - min) / span * barW), ry + 4, 2, 0xFFFFFFFF);
            cy += rowH;
        }
        cy += 10;

        // Soleil et lune
        int half = (cw - 8) / 2;
        tile(g, x + 8, cy, half, "☀ LEVER", Horloge.sunriseText(now), "Coucher : " + Horloge.sunsetText(now));
        String[] phases = {"Pleine lune", "Gibbeuse", "Dernier quartier", "Croissant", "Nouvelle lune", "Croissant", "Premier quartier", "Gibbeuse"};
        tile(g, x + 16 + half, cy, half, "☾ LUNE", "", phases[level.getMoonPhase()]);
        cy += 58;
        os.popClip(g);
        contentH = cy + (int) scrollY - y0;
    }

    private void tile(GuiGraphics g, int tx, int ty, int tw, String title, String big, String small) {
        Ui.roundRect(g, tx, ty, tw, 50, 10, 0x33000000);
        g.drawString(font, title, tx + 6, ty + 6, 0xB0FFFFFF, false);
        if (!big.isEmpty()) Ui.scaled(g, big, tx + 6, ty + 18, 1.5f, 0xFFFFFFFF, false);
        int ly = big.isEmpty() ? ty + 20 : ty + 34;
        for (String l : Ui.wrap(font, small, tw - 12)) {
            g.drawString(font, l, tx + 6, ly, 0xE0FFFFFF, false);
            ly += 10;
        }
    }

    private void icon(GuiGraphics g, boolean rain, boolean storm, boolean snow, boolean night, int cx, int cy) {
        String i = rain ? (storm ? "⚡" : snow ? "❄" : "☂") : night ? "☾" : "☀";
        Ui.scaled(g, i, cx, cy, 1.3f, rain ? 0xFFFFFFFF : night ? 0xFFE0E0FF : 0xFFFFD60A, true);
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (my >= hourY && my < hourY + 60) scrollX = Math.max(0, scrollX - d * 30);
        else scrollY = Math.max(0, Math.min(scrollY - d * 20, Math.max(0, contentH - (h - TOP))));
        return true;
    }

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        if (my >= hourY && my < hourY + 60 && Math.abs(dx) > Math.abs(dy)) scrollX = Math.max(0, scrollX - dx);
        else scrollY = Math.max(0, Math.min(scrollY - dy, Math.max(0, contentH - (h - TOP))));
        return true;
    }

    /** « Pluie vers 14:00 », « Orage demain vers 9:30 », « Fin de la pluie vers 18:30 »… (prévisions de Temps). */
    private static String forecastLine(long now) {
        var cur = Meteo.actuelle(now);
        if (cur != null && cur.type() != Prevision.Type.CLAIR)
            return "Fin " + (cur.type() == Prevision.Type.ORAGE ? "de l'orage" : "de la pluie") + " " + when(now, cur.fin());
        var p = Meteo.prochainePluie(now);
        if (p == null) return "Pas de pluie prévue";
        return p.type().nom + " " + when(now, p.debut());
    }

    private static String when(long now, long t) {
        long d = WorldCalendar.dayOf(t) - WorldCalendar.dayOf(now);
        String day = d == 0 ? "" : d == 1 ? "demain " : WorldCalendar.ofTime(t).shortText() + " ";
        return day + "vers " + Horloge.text(t);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
