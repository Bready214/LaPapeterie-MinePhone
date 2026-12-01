package com.minephone.client;

import com.minephone.MinePhone;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.function.BiConsumer;

/**
 * Pont client (par réflexion) vers « La Papeterie - Véhicules » : paiement des avis par carte + code,
 * désignation du conducteur, attribution (police), et notifications de nouveaux avis dans le téléphone.
 */
public final class VehClient {
    private static Boolean present;
    private static Class<?> api;

    private VehClient() {}

    public static boolean present() {
        if (present == null) {
            present = false;
            if (ModList.get().isLoaded("lapapeterie_vehicules")) {
                try {
                    api = Class.forName("fr.lapapeterie.vehicules.api.AmendesClientApi");
                    present = true;
                } catch (ClassNotFoundException e) {
                    MinePhone.LOGGER.warn("API Amendes introuvable");
                }
            }
        }
        return present;
    }

    private static void call(String name, Class<?>[] types, Object... args) {
        if (!present()) return;
        try {
            Method m = api.getMethod(name, types);
            m.invoke(null, args);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Appel Amendes {} impossible : {}", name, e.toString());
        }
    }

    public static void pay(long id, String pin) {
        call("pay", new Class[]{long.class, String.class}, id, pin);
        refreshLater();
    }

    public static void designate(long id, String player) {
        call("designate", new Class[]{long.class, String.class}, id, player);
        refreshLater();
    }

    public static void assign(long id, String player) {
        call("assign", new Class[]{long.class, String.class}, id, player);
        refreshLater();
    }

    /** Dernier message du mod (paiement accepté, code faux…). */
    public static String lastMessage() {
        if (!present()) return "";
        try {
            Object r = api.getMethod("lastMessage").invoke(null);
            return r == null ? "" : r.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static void refreshLater() {
        Scheduler.later(20, ClientEco::request);
    }

    /** Branche les notifications de nouveaux avis sur les bannières du téléphone. */
    public static void install() {
        BiConsumer<String, String> n = (title, body) -> {
            Banners.push("ants", title, body);
            ClientEco.request();
        };
        call("setNotifier", new Class[]{BiConsumer.class}, n);
    }
}
