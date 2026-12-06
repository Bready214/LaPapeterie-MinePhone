package com.minephone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Calendrier du monde, le même pour tous les joueurs : un jour Minecraft = un jour du calendrier.
 * Réglable dans config/minephone-calendrier.json (longueur des mois, de l'année, noms, année de départ…).
 * Le serveur fait foi et envoie ses réglages aux clients à la connexion.
 */
public final class WorldCalendar {
    /** Réglages (sérialisés en JSON). */
    public static final class Config {
        public int startYear = 2010;
        public int monthsPerYear = 12;
        public int daysPerMonth = 30;
        /** Jour de la semaine du tout premier jour du monde (0 = premier nom de la liste). */
        public int firstWeekday = 0;
        /** Décalage en jours (réglé par /minephone date) : permet de choisir la date du jour. */
        public long offsetDays = 0;
        /** Annoncer la nouvelle date dans le chat à chaque nouveau jour. */
        public boolean announce = true;
        public String[] months = {"Janvier", "Février", "Mars", "Avril", "Mai", "Juin", "Juillet", "Août",
                "Septembre", "Octobre", "Novembre", "Décembre"};
        public String[] weekdays = {"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};
    }

    public record Date(int year, int month, int day, int weekday, long index) {
        /** Mois de 1 à monthsPerYear, jour de 1 à daysPerMonth. */
        public String monthName() {
            return WorldCalendar.monthName(month);
        }

        public String weekdayName() {
            String[] w = cfg.weekdays;
            return w.length == 0 ? "" : w[Math.floorMod(weekday, w.length)];
        }

        /** « Mardi 22 Mars 2010 ». */
        public String full() {
            return weekdayName() + " " + day + " " + monthName() + " " + year;
        }

        /** « Mar. 22 Mars ». */
        public String shortText() {
            String w = weekdayName();
            return (w.length() > 3 ? w.substring(0, 3) + "." : w) + " " + day + " " + monthName();
        }

        /** « 22/03/2010 ». */
        public String numeric() {
            return String.format("%02d/%02d/%d", day, month, year);
        }
    }

    public static Config cfg = new Config();

    /**
     * Chronologie heure réelle → instant du monde, relevée par le serveur : un point d'ancrage à chaque changement
     * de vitesse du temps (mod qui allonge les journées, /time set, serveur éteint…). Sert à dater un horodatage
     * réel sans supposer 20 ticks par seconde, pour qu'une date enregistrée ne bouge plus.
     */
    public static volatile long[][] timeline = {new long[0], new long[0]};

    /** Instant du monde (getDayTime) à l'heure réelle {@code ts}, l'instant actuel étant {@code nowGt}. */
    public static long gameTimeAt(long ts, long nowGt) {
        long now = System.currentTimeMillis();
        long[][] tl = timeline;
        long[] t = tl[0], g = tl[1];
        int n = Math.min(t.length, g.length);
        if (n == 0) return Math.max(0, nowGt - Math.max(0, now - ts) / 50);
        if (ts >= t[n - 1]) { // après le dernier relevé : entre lui et maintenant
            if (now <= t[n - 1] || ts >= now) return Math.max(0, nowGt - Math.max(0, now - ts) / 50);
            return Math.max(0, g[n - 1] + Math.round((double) (ts - t[n - 1]) * (nowGt - g[n - 1]) / (now - t[n - 1])));
        }
        if (ts <= t[0]) return Math.max(0, g[0] - (t[0] - ts) / 50); // avant le premier relevé : 20 ticks/s
        int i = java.util.Arrays.binarySearch(t, 0, n, ts);
        if (i >= 0) return g[i];
        i = -i - 2; // t[i] < ts < t[i + 1]
        return g[i] + Math.round((double) (ts - t[i]) * (g[i + 1] - g[i]) / Math.max(1, t[i + 1] - t[i]));
    }
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private WorldCalendar() {}

    public static int daysPerWeek() {
        return Math.max(1, cfg.weekdays.length);
    }

    public static int daysPerYear() {
        return Math.max(1, cfg.monthsPerYear) * Math.max(1, cfg.daysPerMonth);
    }

    public static String monthName(int month) {
        return month >= 1 && month <= cfg.months.length ? cfg.months[month - 1] : "Mois " + month;
    }

    /** Date d'un numéro de jour du monde (0 = premier jour). */
    public static Date of(long worldDay) {
        long idx = worldDay + cfg.offsetDays;
        int dpm = Math.max(1, cfg.daysPerMonth), dpy = daysPerYear();
        long y = Math.floorDiv(idx, dpy);
        int inYear = (int) Math.floorMod(idx, dpy);
        return new Date((int) (cfg.startYear + y), inYear / dpm + 1, inYear % dpm + 1,
                (int) Math.floorMod(idx + cfg.firstWeekday, daysPerWeek()), idx);
    }

    /** Le jour change à minuit (18000 ticks) et non au lever du soleil (0). */
    public static final long DAY_SHIFT = 6000;

    /** Numéro du jour d'un instant du monde (getDayTime) : un nouveau jour commence à 18000 ticks. */
    public static long dayOf(long dayTime) {
        return Math.floorDiv(dayTime + DAY_SHIFT, 24000);
    }

    /** Date d'un instant du monde (getDayTime). */
    public static Date ofTime(long dayTime) {
        return of(dayOf(dayTime));
    }

    public static Date today(Level l) {
        return l == null ? of(0) : ofTime(l.getDayTime());
    }

    /** Numéro de jour du monde (sans décalage) correspondant à une date. */
    public static long dayIndexOf(int day, int month, int year) {
        return (long) (year - cfg.startYear) * daysPerYear() + (long) (month - 1) * Math.max(1, cfg.daysPerMonth) + (day - 1);
    }

    // ------------------------------------------------------------ fichier & réseau

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("minephone-calendrier.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Config.class);
                if (c != null) cfg = sane(c);
            }
            save();
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Calendrier : fichier illisible, valeurs par défaut", e);
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(cfg), StandardCharsets.UTF_8);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Calendrier : écriture impossible", e);
        }
    }

    private static Config sane(Config c) {
        c.monthsPerYear = Math.max(1, Math.min(1000, c.monthsPerYear));
        c.daysPerMonth = Math.max(1, Math.min(10000, c.daysPerMonth));
        if (c.months == null) c.months = new String[0];
        if (c.weekdays == null || c.weekdays.length == 0) c.weekdays = new Config().weekdays;
        return c;
    }

    public static CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("y", cfg.startYear);
        t.putInt("mpy", cfg.monthsPerYear);
        t.putInt("dpm", cfg.daysPerMonth);
        t.putInt("fw", cfg.firstWeekday);
        t.putLong("off", cfg.offsetDays);
        ListTag m = new ListTag(), w = new ListTag();
        for (String s : cfg.months) m.add(StringTag.valueOf(s));
        for (String s : cfg.weekdays) w.add(StringTag.valueOf(s));
        t.put("m", m);
        t.put("w", w);
        long[][] tl = timeline;
        t.putLongArray("tlt", tl[0]);
        t.putLongArray("tlg", tl[1]);
        return t;
    }

    /** Côté client : réglages reçus du serveur. */
    public static void fromTag(CompoundTag t) {
        Config c = new Config();
        c.startYear = t.getInt("y");
        c.monthsPerYear = t.getInt("mpy");
        c.daysPerMonth = t.getInt("dpm");
        c.firstWeekday = t.getInt("fw");
        c.offsetDays = t.getLong("off");
        ListTag m = t.getList("m", Tag.TAG_STRING), w = t.getList("w", Tag.TAG_STRING);
        c.months = new String[m.size()];
        for (int i = 0; i < m.size(); i++) c.months[i] = m.getString(i);
        c.weekdays = new String[w.size()];
        for (int i = 0; i < w.size(); i++) c.weekdays[i] = w.getString(i);
        cfg = sane(c);
        if (t.contains("tlt")) timeline = new long[][]{t.getLongArray("tlt"), t.getLongArray("tlg")};
    }
}
