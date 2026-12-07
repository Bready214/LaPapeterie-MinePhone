package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

/**
 * Flammes MineChats et Souvenirs. Les jours sont ceux du calendrier du monde (un jour Minecraft).
 * <ul>
 *   <li>Un jour « compte » quand les deux amis se sont envoyé chacun au moins un snap photo ou vidéo.</li>
 *   <li>Après 3 jours d'affilée : 3 flammes, puis +1 par jour validé. Un jour manqué remet la série à zéro.</li>
 * </ul>
 * Rangé dans PhoneData.gram["streaks"] (clé « a|b ») et PhoneData.gram["snapMem"] (clé du compte).
 */
public final class SnapStreaks {
    /** Un snap devient un souvenir au bout de ce nombre de jours. */
    public static final int MEM_DAYS = 3;
    private static final int MEM_MAX = 400;

    private SnapStreaks() {}

    private static String pair(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    private static CompoundTag all(PhoneData d) {
        if (!d.gram.contains("streaks")) d.gram.put("streaks", new CompoundTag());
        return d.gram.getCompound("streaks");
    }

    public static long today(MinecraftServer s) {
        return fr.lapapeterie.temps.WorldCalendar.dayOf(s.overworld().getDayTime());
    }

    /** Snap photo ou vidéo envoyé de {@code me} à {@code to}. Renvoie true si la série a changé. */
    public static boolean sent(MinecraftServer s, PhoneData d, String me, String to) {
        long day = today(s);
        CompoundTag st = all(d).getCompound(pair(me, to));
        st.putLong("s:" + me, day);
        boolean changed = false;
        if (st.contains("s:" + to) && st.getLong("s:" + to) == day && st.getLong("last") != day + 1) {
            // "last" est stocké +1 pour distinguer « jamais » (0) du jour 0
            long last = st.getLong("last") - 1;
            int run = st.contains("last") && last == day - 1 ? st.getInt("run") + 1 : 1;
            st.putInt("run", run);
            st.putLong("last", day + 1);
            changed = true;
        }
        all(d).put(pair(me, to), st);
        d.setDirty();
        return changed;
    }

    /** Nombre de flammes affiché entre a et b (0 si la série est cassée ou trop courte). */
    public static int flames(MinecraftServer s, PhoneData d, String a, String b) {
        CompoundTag st = all(d).getCompound(pair(a, b));
        if (!st.contains("last")) return 0;
        long last = st.getLong("last") - 1, day = today(s);
        if (day - last > 1) return 0;
        int run = st.getInt("run");
        return run >= 3 ? run : 0;
    }

    /** La série est en danger : validée hier mais pas encore aujourd'hui. */
    public static boolean ending(MinecraftServer s, PhoneData d, String a, String b) {
        CompoundTag st = all(d).getCompound(pair(a, b));
        return st.contains("last") && st.getLong("last") - 1 == today(s) - 1 && st.getInt("run") >= 3;
    }

    /** Flammes et sabliers de {@code key} pour chacun de ses amis. */
    public static void fill(MinecraftServer s, PhoneData d, String key, CompoundTag out) {
        CompoundTag scores = new CompoundTag(), warn = new CompoundTag();
        for (String k : all(d).getAllKeys()) {
            String[] ab = k.split("\\|");
            if (ab.length != 2 || !(ab[0].equals(key) || ab[1].equals(key))) continue;
            String other = ab[0].equals(key) ? ab[1] : ab[0];
            int f = flames(s, d, key, other);
            if (f > 0) scores.putInt(other, f);
            if (ending(s, d, key, other)) warn.putBoolean(other, true);
        }
        out.put("scores", scores);
        out.put("warn", warn);
    }

    // ------------------------------------------------------------ souvenirs

    public static void remember(MinecraftServer s, PhoneData d, String key, long pid, String cap) {
        if (!d.gram.contains("snapMem")) d.gram.put("snapMem", new CompoundTag());
        CompoundTag mem = d.gram.getCompound("snapMem");
        ListTag l = mem.getList(key, Tag.TAG_COMPOUND);
        for (Tag x : l) if (((CompoundTag) x).getLong("p") == pid) return;
        CompoundTag e = new CompoundTag();
        e.putLong("p", pid);
        e.putString("cap", cap);
        e.putLong("ts", System.currentTimeMillis());
        e.putLong("gt", s.overworld().getDayTime());
        l.add(e);
        while (l.size() > MEM_MAX) l.remove(0);
        mem.put(key, l);
        d.setDirty();
    }

    /** Souvenirs déjà « mûrs » (au moins {@link #MEM_DAYS} jours). */
    public static ListTag memories(MinecraftServer s, PhoneData d, String key) {
        ListTag out = new ListTag();
        long day = today(s);
        for (Tag x : d.gram.getCompound("snapMem").getList(key, Tag.TAG_COMPOUND))
            if (day - fr.lapapeterie.temps.WorldCalendar.dayOf(((CompoundTag) x).getLong("gt")) >= MEM_DAYS) out.add(x.copy());
        return out;
    }
}
