package com.minephone.compat;

import com.minephone.server.PhoneData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Nom à afficher pour une personne : « Prénom Nom » du personnage PersoManager (par réflexion, dépendance
 * optionnelle), sinon le pseudo. Le dernier nom RP connu est mémorisé (PhoneData.eco.rpnames) pour les
 * joueurs hors ligne.
 */
public final class Names {
    private static Boolean present;
    private static Method get, rpName;

    private Names() {}

    private static boolean present() {
        if (present == null) {
            present = false;
            if (ModList.get() != null && ModList.get().isLoaded("persomanager")) {
                try {
                    get = Class.forName("com.persomanager.CharacterStore").getMethod("get", Player.class);
                    rpName = Class.forName("com.persomanager.CharacterData").getMethod("rpName");
                    present = true;
                } catch (Exception e) {
                    com.minephone.MinePhone.LOGGER.warn("PersoManager détecté mais API introuvable : {}", e.toString());
                }
            }
        }
        return present;
    }

    /** Prénom + nom RP du joueur, ou chaîne vide si pas de personnage. */
    public static String rpOnly(Player p) {
        if (!present()) return "";
        try {
            Object d = get.invoke(null, p);
            if (d == null) return "";
            if (!d.getClass().getField("created").getBoolean(d)) return "";
            Object n = rpName.invoke(d);
            return n == null ? "" : n.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static CompoundTag cache(MinecraftServer s) {
        PhoneData d = PhoneData.get(s);
        if (!d.eco.contains("rpnames")) d.eco.put("rpnames", new CompoundTag());
        return d.eco.getCompound("rpnames");
    }

    /** Nom affiché d'un joueur en ligne (et mise à jour du cache). */
    public static String of(ServerPlayer p) {
        String n = rpOnly(p);
        if (!n.isEmpty()) {
            CompoundTag c = cache(p.server);
            if (!n.equals(c.getString(p.getUUID().toString()))) {
                c.putString(p.getUUID().toString(), n);
                PhoneData.get(p.server).setDirty();
            }
            return n;
        }
        return p.getGameProfile().getName();
    }

    /** Nom affiché d'un joueur (en ligne ou non) ; {@code fallback} si inconnu. */
    public static String of(MinecraftServer s, UUID id, String fallback) {
        ServerPlayer o = s.getPlayerList().getPlayer(id);
        if (o != null) return of(o);
        String c = cache(s).getString(id.toString());
        if (!c.isEmpty()) return c;
        var prof = s.getProfileCache() == null ? null : s.getProfileCache().get(id).orElse(null);
        return prof == null ? fallback : prof.getName();
    }
}
