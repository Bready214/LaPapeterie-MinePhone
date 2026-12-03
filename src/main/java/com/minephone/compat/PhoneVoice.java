package com.minephone.compat;

import com.minephone.MinePhone;
import net.minecraftforge.fml.ModList;

import java.util.*;

/**
 * Voix des appels via Simple Voice Chat : chaque appel (à deux ou en groupe) est un groupe Voice Chat caché,
 * protégé par un mot de passe aléatoire. Sans Voice Chat, MinePhone garde son propre relais audio.
 */
public final class PhoneVoice {
    private static final Map<String, UUID> GROUPS = new HashMap<>();
    private static final Map<UUID, String> IN = new HashMap<>();

    private PhoneVoice() {}

    public static boolean available() {
        try {
            return ModList.get().isLoaded("voicechat") && Impl.ready();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Ajoute le joueur au groupe vocal de l'appel {@code call} (créé au besoin). */
    public static void join(String call, String name, UUID player) {
        if (!available()) return;
        try {
            UUID gid = GROUPS.get(call);
            gid = Impl.join(gid, name, player);
            if (gid != null) {
                GROUPS.put(call, gid);
                IN.put(player, call);
            }
        } catch (Throwable t) {
            MinePhone.LOGGER.warn("Voice Chat : impossible de rejoindre l'appel", t);
        }
    }

    /** Retire le joueur de son groupe d'appel. */
    public static void leave(UUID player) {
        String call = IN.remove(player);
        if (call == null || !available()) return;
        try {
            Impl.leave(player);
            if (!IN.containsValue(call)) {
                UUID gid = GROUPS.remove(call);
                if (gid != null) Impl.remove(gid);
            }
        } catch (Throwable t) {
            MinePhone.LOGGER.warn("Voice Chat : impossible de quitter l'appel", t);
        }
    }

    /** Fin d'appel : tout le monde sort. */
    public static void end(String call) {
        for (UUID u : new ArrayList<>(IN.keySet())) if (call.equals(IN.get(u))) leave(u);
    }

    /** Code qui touche l'API de Voice Chat : chargé seulement si le mod est présent. */
    private static final class Impl {
        static boolean ready() {
            return VoicePlugin.api != null;
        }

        static UUID join(UUID gid, String name, UUID player) {
            var api = VoicePlugin.api;
            de.maxhenkel.voicechat.api.Group g = gid == null ? null : api.getGroup(gid);
            if (g == null) {
                g = api.groupBuilder().setName(name.length() > 16 ? name.substring(0, 16) : name)
                        .setPassword(UUID.randomUUID().toString()).setPersistent(false).setHidden(true)
                        .setType(de.maxhenkel.voicechat.api.Group.Type.NORMAL).build();
            }
            var c = api.getConnectionOf(player);
            if (c == null) return g.getId();
            c.setGroup(g);
            return g.getId();
        }

        static void leave(UUID player) {
            var c = VoicePlugin.api.getConnectionOf(player);
            if (c != null) c.setGroup(null);
        }

        static void remove(UUID gid) {
            VoicePlugin.api.removeGroup(gid);
        }
    }
}
