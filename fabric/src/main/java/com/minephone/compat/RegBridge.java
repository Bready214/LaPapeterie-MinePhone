package com.minephone.compat;

import com.minephone.MinePhone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;

import java.util.Collection;
import java.util.UUID;

/**
 * Pont (par réflexion) vers les cartes grises de « La Papeterie - Véhicules »
 * ({@code fr.lapapeterie.vehicules.registration.RegistrationData}) : liste et suppression, pour les admins sur l'ANTS.
 */
public final class RegBridge {
    private RegBridge() {}

    private static Object data(MinecraftServer s) throws Exception {
        Class<?> c = Class.forName("fr.lapapeterie.vehicules.registration.RegistrationData");
        return c.getMethod("get", MinecraftServer.class).invoke(null, s);
    }

    private static Object f(Object o, String name) throws Exception {
        return o.getClass().getField(name).get(o);
    }

    public static ListTag list(MinecraftServer s) {
        ListTag out = new ListTag();
        if (!FinesBridge.present()) return out;
        try {
            Object d = data(s);
            for (Object r : (Collection<?>) d.getClass().getMethod("all").invoke(d)) {
                CompoundTag t = new CompoundTag();
                t.putString("plate", (String) f(r, "plate"));
                t.putString("model", String.valueOf(f(r, "model")));
                String on = (String) f(r, "ownerName");
                if (f(r, "owner") instanceof UUID o) on = Names.of(s, o, on == null ? "?" : on);
                t.putString("owner", on == null ? "?" : on);
                t.putLong("date", (long) f(r, "date"));
                out.add(t);
            }
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Lecture des cartes grises impossible : {}", e.toString());
        }
        return out;
    }

    public static boolean remove(MinecraftServer s, String plate) {
        if (!FinesBridge.present()) return false;
        try {
            Object d = data(s);
            return (boolean) d.getClass().getMethod("remove", String.class).invoke(d, plate);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Suppression de la carte grise {} impossible : {}", plate, e.toString());
            return false;
        }
    }
}
