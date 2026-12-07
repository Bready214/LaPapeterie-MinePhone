package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

/** Notes et avis du Store, communs à tout le serveur (une note par joueur et par appli). */
public final class ServerStore {
    private ServerStore() {}

    private static CompoundTag all(PhoneData d) {
        if (!d.gram.contains("storeRatings")) d.gram.put("storeRatings", new CompoundTag());
        return d.gram.getCompound("storeRatings");
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        String app = t.getString("app");
        if (app.isEmpty() || app.length() > 40) return;
        if (t.getString("a").equals("store_rate")) {
            int s = Math.max(1, Math.min(5, t.getInt("s")));
            String tx = t.getString("t").trim();
            if (tx.length() > 200) tx = tx.substring(0, 200);
            CompoundTag r = all(d).getCompound(app);
            CompoundTag e = new CompoundTag();
            e.putInt("s", s);
            e.putString("t", tx);
            e.putString("n", com.minephone.compat.Names.of(p));
            e.putLong("ts", System.currentTimeMillis());
            r.put(p.getUUID().toString(), e);
            all(d).put(app, r);
            d.setDirty();
            ServerPhone.toast(p, "Merci pour ton avis !");
        }
        send(p, d, app);
    }

    private static void send(ServerPlayer p, PhoneData d, String app) {
        CompoundTag r = all(d).getCompound(app);
        ListTag l = new ListTag();
        int sum = 0;
        for (String k : r.getAllKeys()) {
            CompoundTag e = r.getCompound(k).copy();
            e.putBoolean("me", k.equals(p.getUUID().toString()));
            sum += e.getInt("s");
            l.add(e);
        }
        l.sort((a, b) -> Long.compare(((CompoundTag) b).getLong("ts"), ((CompoundTag) a).getLong("ts")));
        CompoundTag out = new CompoundTag();
        out.putString("app", app);
        out.put("l", l);
        out.putInt("n", l.size());
        out.putFloat("avg", l.isEmpty() ? 0 : sum / (float) l.size());
        // Moyennes de toutes les applis (pour les listes)
        CompoundTag avgs = new CompoundTag();
        for (String a : all(d).getAllKeys()) {
            CompoundTag ra = all(d).getCompound(a);
            int s = 0;
            for (String k : ra.getAllKeys()) s += ra.getCompound(k).getInt("s");
            if (!ra.isEmpty()) avgs.putFloat(a, s / (float) ra.size());
            if (!ra.isEmpty()) avgs.putInt(a + "#n", ra.size());
        }
        out.put("avgs", avgs);
        ServerPhone.send(p, "store_reviews", out);
    }
}
