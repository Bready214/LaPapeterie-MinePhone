package com.minephone.server;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Zones météo : rectangles (coins A et B, posés avec l'outil « Zone météo ») nommés « Ville, Pays »
 * avec une température de base. L'appli Météo affiche la ville où se trouve le joueur.
 * Rangées dans PhoneData.eco (clé wxZones), envoyées à tous les joueurs.
 */
public final class ServerWeather {
    private ServerWeather() {}

    static ListTag zones(PhoneData d) {
        if (!d.eco.contains("wxZones")) d.eco.put("wxZones", new ListTag());
        return d.eco.getList("wxZones", Tag.TAG_COMPOUND);
    }

    public static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "wx_zones");
        t.put("zones", zones(PhoneData.get(p.server)).copy());
        Net.toPlayer(p, t);
    }

    static void broadcast(MinecraftServer s) {
        for (ServerPlayer o : s.getPlayerList().getPlayers()) send(o);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.literal("§cRéservé aux administrateurs"), true);
            return;
        }
        PhoneData d = PhoneData.get(p.server);
        ListTag z = zones(d);
        switch (a) {
            case "wx_save" -> {
                String name = t.getString("name").trim(), country = t.getString("country").trim();
                if (name.isEmpty()) {
                    p.displayClientMessage(Component.literal("§cDonne un nom à la ville"), true);
                    return;
                }
                CompoundTag zone = new CompoundTag();
                zone.putLong("id", t.getLong("id") > 0 ? t.getLong("id") : d.id());
                zone.putString("name", name.length() > 40 ? name.substring(0, 40) : name);
                zone.putString("country", country.length() > 40 ? country.substring(0, 40) : country);
                zone.putInt("base", Math.max(-40, Math.min(50, t.getInt("base"))));
                zone.putString("dim", p.level().dimension().location().toString());
                zone.putInt("x1", Math.min(t.getInt("x1"), t.getInt("x2")));
                zone.putInt("z1", Math.min(t.getInt("z1"), t.getInt("z2")));
                zone.putInt("x2", Math.max(t.getInt("x1"), t.getInt("x2")));
                zone.putInt("z2", Math.max(t.getInt("z1"), t.getInt("z2")));
                long id = zone.getLong("id");
                z.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                z.add(zone);
                p.displayClientMessage(Component.literal("§aZone météo « " + name + (country.isEmpty() ? "" : ", " + country) + " » enregistrée"), true);
            }
            case "wx_del" -> {
                long id = t.getLong("id");
                z.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                p.displayClientMessage(Component.literal("Zone météo supprimée"), true);
            }
            default -> {
                return;
            }
        }
        d.setDirty();
        broadcast(p.server);
    }
}
