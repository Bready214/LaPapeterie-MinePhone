package com.minephone.compat;

import com.minephone.MinePhone;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pont (par réflexion, sans dépendance obligatoire) vers « La Papeterie - Économie ».
 * Quand ce mod est présent, le solde, l'historique et les virements de CréditCraft sont ceux de sa banque.
 */
public final class EcoBridge {
    public record Tx(long time, long delta, String label) {}

    public record Acc(UUID id, String name, long balance) {}

    private static Boolean present;
    private static Class<?> api;

    private EcoBridge() {}

    public static boolean present() {
        if (present == null) {
            present = false;
            if (ModList.get() != null && ModList.get().isLoaded("lapapeterie_economie")) {
                try {
                    api = Class.forName("fr.lapapeterie.economie.bank.EconomyAPI");
                    present = true;
                    MinePhone.LOGGER.info("CréditCraft relié à La Papeterie - Économie");
                } catch (ClassNotFoundException e) {
                    MinePhone.LOGGER.warn("La Papeterie - Économie détecté mais API introuvable");
                }
            }
        }
        return present;
    }

    private static Object call(String name, Class<?>[] types, Object... args) {
        try {
            Method m = api.getMethod(name, types);
            return m.invoke(null, args);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Appel Économie {} impossible : {}", name, e.toString());
            return null;
        }
    }

    public static void ensure(UUID player, String name) {
        call("ensureAccount", new Class[]{UUID.class, String.class}, player, name);
    }

    /** Compte d'entreprise : ouvert à 0 € (pas le solde de départ des joueurs). */
    public static void ensureBusiness(UUID account, String name) {
        call("openAccount", new Class[]{UUID.class, String.class, long.class}, account, name, 0L);
    }

    /** Changement de nom (PersoManager) : l'intitulé du compte suit. Sans effet avec une ancienne Économie. */
    public static void rename(UUID player, String name) {
        if (hasMethod("renameAccount")) call("renameAccount", new Class[]{UUID.class, String.class}, player, name);
    }

    /** Identité révoquée : le compte est fermé (solde perdu). Sans effet avec une ancienne Économie. */
    public static void close(UUID account) {
        if (hasMethod("closeAccount")) call("closeAccount", new Class[]{UUID.class}, account);
    }

    private static boolean hasMethod(String name) {
        for (Method m : api.getMethods()) if (m.getName().equals(name)) return true;
        MinePhone.LOGGER.warn("La Papeterie - Économie trop ancienne : {} indisponible", name);
        return false;
    }

    public static long balance(UUID player) {
        Object r = call("getBalance", new Class[]{UUID.class}, player);
        return r instanceof Long l ? l : 0;
    }

    public static String name(UUID player) {
        Object r = call("getName", new Class[]{UUID.class}, player);
        return r == null ? "" : r.toString();
    }

    public static void deposit(UUID player, long cents, String label) {
        call("deposit", new Class[]{UUID.class, long.class, String.class}, player, cents, label);
    }

    public static boolean withdraw(UUID player, long cents, String label) {
        Object r = call("withdraw", new Class[]{UUID.class, long.class, String.class}, player, cents, label);
        return r instanceof Boolean b && b;
    }

    public static void forceWithdraw(UUID player, long cents, String label) {
        call("forceWithdraw", new Class[]{UUID.class, long.class, String.class}, player, cents, label);
    }

    public static void setBalance(UUID player, long cents, String label) {
        call("setBalance", new Class[]{UUID.class, long.class, String.class}, player, cents, label);
    }

    public static boolean transfer(UUID from, UUID to, long cents, String label) {
        Object r = call("transfer", new Class[]{UUID.class, UUID.class, long.class, String.class}, from, to, cents, label);
        return r instanceof Boolean b && b;
    }

    /** Historique (le plus récent en premier). */
    public static List<Tx> history(UUID player) {
        List<Tx> out = new ArrayList<>();
        Object r = call("getHistory", new Class[]{UUID.class}, player);
        if (r instanceof List<?> l) {
            for (Object o : l) {
                try {
                    out.add(new Tx((long) rec(o, "time"), (long) rec(o, "delta"), (String) rec(o, "label")));
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    /** Tous les comptes (pour l'espace banquier). */
    public static List<Acc> accounts() {
        List<Acc> out = new ArrayList<>();
        Object r = call("getRichest", new Class[]{int.class}, 10000);
        if (r instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Map.Entry<?, ?> e && e.getKey() instanceof UUID id) {
                    try {
                        Object acc = e.getValue();
                        String n = (String) acc.getClass().getMethod("getName").invoke(acc);
                        long b = (long) acc.getClass().getMethod("getBalance").invoke(acc);
                        out.add(new Acc(id, n, b));
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return out;
    }

    static Object rec(Object record, String component) throws Exception {
        for (RecordComponent rc : record.getClass().getRecordComponents())
            if (rc.getName().equals(component)) return rc.getAccessor().invoke(record);
        throw new NoSuchFieldException(component);
    }
}
