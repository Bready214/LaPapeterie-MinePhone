package com.minephone.server;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Commandes personnalisées de Lumi (appli « Lumi Studio » de l'ordinateur) : phrases, réponses et actions,
 * partagées avec tous les téléphones. Modification réservée aux administrateurs ; les commandes serveur
 * (action « cmd: ») sont relues ici, jamais envoyées par le client.
 */
public final class ServerLumi {
    private ServerLumi() {}

    static ListTag cmds(PhoneData d) {
        if (!d.eco.contains("lumiCmds")) d.eco.put("lumiCmds", new ListTag());
        return d.eco.getList("lumiCmds", Tag.TAG_COMPOUND);
    }

    public static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_cmds");
        t.put("l", cmds(PhoneData.get(p.server)).copy());
        t.putBoolean("admin", p.hasPermissions(2));
        t.put("v", d(p).getList("lumiVocab", Tag.TAG_COMPOUND).copy());
        t.putBoolean("vocabSet", d(p).getBoolean("lumiVocabSet"));
        Net.toPlayer(p, t);
    }

    private static CompoundTag d(ServerPlayer p) {
        return PhoneData.get(p.server).eco;
    }

    private static String cut(String s, int n) {
        s = s.trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        PhoneData d = PhoneData.get(p.server);
        ListTag l = cmds(d);
        if (a.equals("lumi_sync")) {
            send(p);
            return;
        }
        if (a.equals("lumi_run")) {
            // action « cmd: » d'une commande enregistrée : relue côté serveur
            long id = t.getLong("id");
            int idx = t.getInt("i");
            for (Tag x : l) {
                CompoundTag c = (CompoundTag) x;
                if (c.getLong("id") != id) continue;
                String[] acts = c.getString("actions").split(";");
                if (idx < 0 || idx >= acts.length) return;
                String act = acts[idx].trim();
                if (!act.toLowerCase().startsWith("cmd:")) return;
                String v = cut(t.getString("x"), 60).replaceAll("[^\\p{L}0-9 '_-]", "");
                String line = act.substring(4).trim().replace("{joueur}", p.getGameProfile().getName()).replace("{x}", v);
                if (line.startsWith("/")) line = line.substring(1);
                try {
                    var src = p.server.createCommandSourceStack().withEntity(p).withPosition(p.position())
                            .withRotation(p.getRotationVector()).withLevel(p.serverLevel()).withSuppressedOutput();
                    p.server.getCommands().performPrefixedCommand(src, line);
                } catch (Exception e) {
                    MinePhone.LOGGER.warn("Lumi : commande « {} » refusée ({})", line, e.toString());
                }
                return;
            }
            return;
        }
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.literal("§cLumi Studio est réservé aux administrateurs"), true);
            return;
        }
        switch (a) {
            case "lumi_save" -> {
                String ph = cut(t.getString("phrases"), 400);
                if (ph.isEmpty()) return;
                CompoundTag c = new CompoundTag();
                c.putLong("id", t.getLong("id") > 0 ? t.getLong("id") : d.id());
                c.putString("name", cut(t.getString("name"), 40));
                c.putString("phrases", ph);
                c.putString("replies", cut(t.getString("replies"), 400));
                c.putString("actions", cut(t.getString("actions"), 400));
                c.putBoolean("off", t.getBoolean("off"));
                long id = c.getLong("id");
                int at = -1;
                for (int i = 0; i < l.size(); i++) if (l.getCompound(i).getLong("id") == id) at = i;
                if (at >= 0) l.set(at, c);
                else l.add(c);
            }
            case "lumi_vocab" -> {
                // Vocabulaire de Lumi : partagé avec tous les téléphones
                ListTag v = new ListTag();
                for (Tag x : t.getList("v", Tag.TAG_COMPOUND)) {
                    CompoundTag e = (CompoundTag) x, o = new CompoundTag();
                    String w = cut(e.getString("w"), 48);
                    if (w.isEmpty() || v.size() >= 500) continue;
                    o.putString("w", w);
                    o.putString("s", cut(e.getString("s"), 80));
                    v.add(o);
                }
                d.eco.put("lumiVocab", v);
                d.eco.putBoolean("lumiVocabSet", true);
            }
            case "lumi_del" -> {
                long id = t.getLong("id");
                l.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
            }
            default -> {
                return;
            }
        }
        d.setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) send(o);
    }
}
