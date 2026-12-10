package com.minephone.client.gui.apps;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import fr.lapapeterie.temps.WorldCalendar;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Calendrier du monde : vue du mois, jour sélectionné et événements personnels (gardés sur ce PC). */
public class CalendarApp extends App {
    private static Map<String, List<String>> events;
    private static final Gson GSON = new Gson();

    private int year, month; // mois affiché
    private long selected = Long.MIN_VALUE; // index (avec décalage) du jour sélectionné
    private final TextField input = new TextField("Nouvel événement");
    private int scroll;

    @Override
    public void open(String arg) {
        var d = WorldCalendar.today(Minecraft.getInstance().level);
        year = d.year();
        month = d.month();
        selected = d.index();
        input.maxLen = 60;
        input.onEnter = v -> add();
    }

    // ------------------------------------------------------------ événements

    private static Path file() {
        var mc = Minecraft.getInstance();
        String world = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
                : mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : "monde";
        return FMLPaths.CONFIGDIR.get().resolve("minephone-agenda-" + world.replaceAll("[^A-Za-z0-9._-]", "_") + ".json");
    }

    private static Map<String, List<String>> events() {
        if (events == null) {
            events = new HashMap<>();
            try {
                Path f = file();
                if (Files.exists(f)) {
                    Map<String, List<String>> m = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8),
                            new TypeToken<Map<String, List<String>>>() {}.getType());
                    if (m != null) events.putAll(m);
                }
            } catch (Exception ignored) {}
        }
        return events;
    }

    private static void save() {
        try {
            Files.writeString(file(), GSON.toJson(events()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }

    private static List<String> on(long idx) {
        return events().getOrDefault(Long.toString(idx), List.of());
    }

    // ------------------------------------------------------------ rendu

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.bg());
        var today = WorldCalendar.today(Minecraft.getInstance().level);
        int dpm = Math.max(1, WorldCalendar.cfg.daysPerMonth), dpw = WorldCalendar.daysPerWeek(), mpy = Math.max(1, WorldCalendar.cfg.monthsPerYear);
        int ty = y + TOP + 4;
        // En-tête : mois année + flèches
        Ui.scaled(g, WorldCalendar.monthName(month), x + 10, ty, 1.5f, Ui.RED, false);
        Ui.scaled(g, String.valueOf(year), x + 10, ty + 14, 0.9f, Ui.sub(), false);
        Ui.text(g, "‹", x + w - 50, ty + 4, Ui.RED);
        os.hit(x + w - 56, ty, 18, 18, () -> {
            if (--month < 1) {
                month = mpy;
                year--;
            }
        });
        Ui.text(g, "›", x + w - 14, ty + 4, Ui.RED);
        os.hit(x + w - 20, ty, 18, 18, () -> {
            if (++month > mpy) {
                month = 1;
                year++;
            }
        });
        String auj = "Auj.";
        Ui.text(g, auj, x + w - 40 + 2, ty + 4, Ui.RED);
        os.hit(x + w - 38, ty, 18, 18, () -> open(""));
        ty += 28;
        // Jours de la semaine
        int cw = (w - 8) / dpw;
        String[] wd = WorldCalendar.cfg.weekdays;
        for (int i = 0; i < dpw; i++) {
            String n = wd[i].isEmpty() ? "" : wd[i].substring(0, 1);
            Ui.centered(g, n, x + 4 + i * cw + cw / 2, ty, Ui.sub());
        }
        ty += 11;
        g.fill(x + 4, ty, x + w - 4, ty + 1, Ui.sep());
        ty += 3;
        // Grille
        long first = WorldCalendar.dayIndexOf(1, month, year);
        var d1 = WorldCalendar.of(first - WorldCalendar.cfg.offsetDays);
        int col = d1.weekday();
        int rowH = 14, row = 0;
        for (int dd = 1; dd <= dpm; dd++) {
            long idx = first + dd - 1;
            int cx = x + 4 + col * cw + cw / 2, cy = ty + row * rowH;
            boolean isToday = idx == today.index(), isSel = idx == selected;
            if (isToday) Ui.circle(g, cx, cy + 4, 6, Ui.RED);
            else if (isSel) Ui.circle(g, cx, cy + 4, 6, Ui.dark() ? 0xFF48484A : 0xFFD1D1D6);
            Ui.centered(g, String.valueOf(dd), cx, cy, isToday ? 0xFFFFFFFF : Ui.fg());
            if (!on(idx).isEmpty()) g.fill(cx - 1, cy + 10, cx + 1, cy + 12, isToday ? 0xFFFFFFFF : Ui.sub());
            final long fi = idx;
            os.hit(cx - cw / 2, cy - 3, cw, rowH, () -> {
                selected = fi;
                scroll = 0;
            });
            if (++col >= dpw) {
                col = 0;
                row++;
            }
        }
        ty += (row + (col > 0 ? 1 : 0)) * rowH + 4;
        g.fill(x, ty, x + w, ty + 1, Ui.sep());
        ty += 5;
        // Jour sélectionné
        var sel = WorldCalendar.of(selected - WorldCalendar.cfg.offsetDays);
        Ui.text(g, Ui.clip(font, sel.full(), w - 16), x + 8, ty, Ui.fg());
        long diff = selected - today.index();
        String rel = diff == 0 ? "Aujourd'hui" : diff == 1 ? "Demain" : diff == -1 ? "Hier" : diff > 0 ? "Dans " + diff + " jours" : "Il y a " + (-diff) + " jours";
        Ui.scaled(g, rel, x + 8, ty + 10, 0.7f, Ui.sub(), false);
        ty += 22;
        int bot = y + h - 40;
        os.pushClip(g, x, ty, x + w, bot);
        int ey = ty - scroll;
        List<String> ev = new ArrayList<>(on(selected));
        if (ev.isEmpty()) Ui.scaled(g, "Aucun événement", x + 10, ey + 2, 0.8f, Ui.sub(), false);
        for (int i = 0; i < ev.size(); i++) {
            String e = ev.get(i);
            var lines = Ui.wrap(font, e, w - 40);
            int eh = 6 + lines.size() * 10;
            Ui.roundRect(g, x + 6, ey, w - 12, eh, 6, Ui.card());
            g.fill(x + 9, ey + 3, x + 11, ey + eh - 3, Ui.RED);
            for (int k = 0; k < lines.size(); k++) g.drawString(font, lines.get(k), x + 15, ey + 4 + k * 10, Ui.fg(), false);
            Ui.text(g, "✕", x + w - 16, ey + 4, Ui.sub());
            final int fi = i;
            os.hit(x + w - 20, ey, 14, 14, () -> {
                List<String> l = new ArrayList<>(on(selected));
                if (fi < l.size()) l.remove(fi);
                if (l.isEmpty()) events().remove(Long.toString(selected));
                else events().put(Long.toString(selected), l);
                save();
            });
            ey += eh + 4;
        }
        os.popClip(g);
        // Ajout
        input.render(os, g, x + 8, y + h - 36, w - 40, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEFEFF4);
        Ui.circle(g, x + w - 17, y + h - 28, 8, Ui.RED);
        Ui.centered(g, "+", x + w - 17, y + h - 32, 0xFFFFFFFF);
        os.hit(x + w - 26, y + h - 37, 18, 18, this::add);
    }

    private void add() {
        String v = input.value.trim();
        if (v.isEmpty()) return;
        List<String> l = new ArrayList<>(on(selected));
        l.add(v);
        events().put(Long.toString(selected), l);
        save();
        input.value = "";
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 12));
        return true;
    }
}
