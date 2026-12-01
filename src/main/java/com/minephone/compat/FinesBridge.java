package com.minephone.compat;

import com.minephone.MinePhone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.UUID;

/**
 * Pont serveur (par réflexion) vers les avis de contravention de « La Papeterie - Véhicules » :
 * liste pour l'espace agent de l'ANTS, annulation, délai, et droits « police » des agents.
 */
public final class FinesBridge {
    private static Boolean present;

    private FinesBridge() {}

    public static boolean present() {
        if (present == null) present = ModList.get() != null && ModList.get().isLoaded("lapapeterie_vehicules");
        return present;
    }

    private static Object data(MinecraftServer s) throws Exception {
        Class<?> c = Class.forName("fr.lapapeterie.vehicules.fines.FineData");
        return c.getMethod("get", MinecraftServer.class).invoke(null, s);
    }

    private static Object f(Object o, String name) throws Exception {
        Field fl = o.getClass().getField(name);
        return fl.get(o);
    }

    /** Avis en NBT ; {@code holder} non nul = seulement ceux adressés à ce joueur. */
    public static ListTag list(MinecraftServer s, UUID holder) {
        ListTag out = new ListTag();
        if (!present()) return out;
        try {
            Object d = data(s);
            Collection<?> all = (Collection<?>) d.getClass().getMethod("all").invoke(d);
            for (Object fine : all) {
                Object h = f(fine, "holder");
                if (holder != null && !holder.equals(h)) continue;
                Object status = f(fine, "status");
                CompoundTag t = new CompoundTag();
                t.putLong("id", (long) f(fine, "id"));
                t.putLong("ts", (long) f(fine, "time"));
                t.putString("plate", (String) f(fine, "plate"));
                t.putString("model", (String) f(fine, "model"));
                t.putInt("speed", (int) f(fine, "retained"));
                t.putInt("limit", (int) f(fine, "limit"));
                t.putLong("amt", (long) f(fine, "amount"));
                String hn = (String) f(fine, "holderName"), dn = (String) f(fine, "driverName");
                Object drv = f(fine, "driver");
                if (h instanceof UUID hu && hn != null && !hn.isEmpty()) hn = Names.of(s, hu, hn);
                if (drv instanceof UUID du0 && dn != null && !dn.isEmpty()) dn = Names.of(s, du0, dn);
                t.putString("holder", hn == null ? "" : hn);
                t.putString("driver", dn == null ? "" : dn);
                if (drv instanceof UUID du) t.putUUID("driverId", du);
                t.putString("status", ((Enum<?>) status).name());
                t.putString("label", (String) status.getClass().getField("label").get(status));
                t.putBoolean("open", (boolean) status.getClass().getMethod("isOpen").invoke(status));
                t.putLong("due", (long) f(fine, "dueAt"));
                out.add(t);
            }
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Lecture des amendes Véhicules impossible : {}", e.toString());
        }
        return out;
    }

    private static Object find(MinecraftServer s, long id) throws Exception {
        Object d = data(s);
        return d.getClass().getMethod("get", long.class).invoke(d, id);
    }

    public static boolean cancel(MinecraftServer s, long id) {
        try {
            Object fine = find(s, id);
            if (fine == null) return false;
            Class<?> svc = Class.forName("fr.lapapeterie.vehicules.fines.FineService");
            return (boolean) svc.getMethod("cancel", MinecraftServer.class, fine.getClass()).invoke(null, s, fine);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Annulation d'amende impossible : {}", e.toString());
            return false;
        }
    }

    public static boolean extend(MinecraftServer s, long id, int hours) {
        try {
            Object fine = find(s, id);
            if (fine == null) return false;
            Class<?> svc = Class.forName("fr.lapapeterie.vehicules.fines.FineService");
            return (boolean) svc.getMethod("extend", MinecraftServer.class, fine.getClass(), int.class).invoke(null, s, fine, hours);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Délai d'amende impossible : {}", e.toString());
            return false;
        }
    }

    /** Joueurs actuellement au volant d'un véhicule Immersive Vehicles dans ce monde. */
    public static java.util.List<UUID> drivers(net.minecraft.server.level.ServerLevel level) {
        java.util.List<UUID> out = new java.util.ArrayList<>();
        if (!present()) return out;
        try {
            Class<?> mts = Class.forName("fr.lapapeterie.vehicules.mts.MtsBridge");
            java.lang.reflect.Method vehicles = mts.getMethod("vehicles", net.minecraft.server.level.ServerLevel.class);
            java.lang.reflect.Method driver = null;
            for (java.lang.reflect.Method m : mts.getMethods()) if (m.getName().equals("driver")) driver = m;
            if (driver == null) return out;
            for (Object v : (java.util.List<?>) vehicles.invoke(null, level)) {
                Object u = driver.invoke(null, v);
                if (u instanceof UUID id) out.add(id);
            }
        } catch (Throwable e) {
            // MTS absent ou API changée : on ne bloque rien
        }
        return out;
    }

    /** Donne (ou retire) les droits police du mod Véhicules à un agent. */
    public static void setPolice(MinecraftServer s, UUID player, boolean value) {
        if (!present()) return;
        try {
            Object d = data(s);
            d.getClass().getMethod("setPolice", UUID.class, boolean.class).invoke(d, player, value);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Droits police impossibles : {}", e.toString());
        }
    }
}
