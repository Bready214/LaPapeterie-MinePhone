package com.minephone.client;

/** Stockage réel du téléphone : applis installées + photos et vidéos de la galerie (tailles des fichiers du serveur). */
public final class ClientStorage {
    public static final long CAPACITY = 32L * 1024 * 1024 * 1024;
    /** Octets des photos et vidéos de la galerie (envoyé par le serveur). */
    public static long media, photos, videos;

    private ClientStorage() {}

    public static long appsBytes() {
        long b = 0;
        for (String a : ClientPhone.apps()) {
            var i = com.minephone.client.gui.Apps.ALL.get(a);
            if (i != null) b += (long) (i.sizeMo() * 1024 * 1024);
        }
        return b;
    }

    public static long used() {
        return appsBytes() + media;
    }

    public static long free() {
        return Math.max(0, CAPACITY - used());
    }

    public static boolean full() {
        return used() >= CAPACITY;
    }

    public static String format(long b) {
        if (b >= 1024L * 1024 * 1024) return String.format("%.1f Go", b / (1024.0 * 1024 * 1024));
        if (b >= 1024L * 1024) return String.format("%.1f Mo", b / (1024.0 * 1024));
        if (b >= 1024) return String.format("%d Ko", b / 1024);
        return b + " o";
    }
}
