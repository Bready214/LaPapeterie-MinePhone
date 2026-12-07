package com.minephone.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Partage de destinations GPS dans les messageries (iMessage, MineChats, MineGram). */
public final class GpsShare {
    private static final Pattern P = Pattern.compile("⚑ (.*) — (-?\\d+) (-?\\d+) (-?\\d+)");
    /** Texte à préremplir dans la prochaine conversation ouverte. */
    public static String pending = "";

    private GpsShare() {}

    public static String text(String name, int x, int y, int z) {
        return "⚑ " + name + " — " + x + " " + y + " " + z;
    }

    /** {x, y, z} si le message est une destination partagée, sinon null. */
    public static int[] parse(String s) {
        Matcher m = P.matcher(s.trim());
        if (!m.matches()) return null;
        try {
            return new int[]{Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String name(String s) {
        Matcher m = P.matcher(s.trim());
        return m.matches() ? m.group(1) : "";
    }

    /** Lance le GPS vers la destination contenue dans le message. */
    public static boolean go(com.minephone.client.gui.PhoneScreen os, String s) {
        int[] c = parse(s);
        if (c == null) return false;
        Gps.start(c[0], c[1], c[2], name(s));
        os.launch("gps", "");
        return true;
    }

    /** Prend le texte en attente (et le vide). */
    public static String take() {
        String p = pending;
        pending = "";
        return p;
    }
}
