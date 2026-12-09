package com.minephone.server;

import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Réseau de rues du GPS, tracé à l'outil « Voirie » : des points (nœuds) reliés par des voies (rue, avenue,
 * autoroute…) avec un sens de circulation, une vitesse, un péage éventuel et un ouvrage (pont, tunnel).
 * <p>
 * Les nœuds sont en 3D : un pont qui passe au-dessus d'une rue ne crée pas de carrefour, seuls les points
 * cliqués au même endroit (à 2 blocs près en hauteur) sont reliés. Rangé dans PhoneData.eco["gpsRoads"].
 */
public final class ServerRoads {
    private ServerRoads() {}

    /** Distance d'accroche à un point existant (horizontale) et écart de hauteur toléré. */
    private static final double SNAP = 2.5, SNAP_Y = 2.5;

    static CompoundTag root(PhoneData d) {
        if (!d.eco.contains("gpsRoads")) d.eco.put("gpsRoads", new CompoundTag());
        CompoundTag r = d.eco.getCompound("gpsRoads");
        if (!r.contains("nodes")) r.put("nodes", new ListTag());
        if (!r.contains("ways")) r.put("ways", new ListTag());
        return r;
    }

    static ListTag nodes(PhoneData d) {
        return root(d).getList("nodes", Tag.TAG_COMPOUND);
    }

    static ListTag ways(PhoneData d) {
        return root(d).getList("ways", Tag.TAG_COMPOUND);
    }

    public static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_roads");
        CompoundTag r = root(PhoneData.get(p.server));
        t.put("nodes", r.getList("nodes", Tag.TAG_COMPOUND).copy());
        t.put("ways", r.getList("ways", Tag.TAG_COMPOUND).copy());
        Net.toPlayer(p, t);
    }

    static void broadcast(MinecraftServer s) {
        for (ServerPlayer o : s.getPlayerList().getPlayers()) send(o);
    }

    private static CompoundTag node(PhoneData d, long id) {
        for (Tag x : nodes(d)) if (((CompoundTag) x).getLong("id") == id) return (CompoundTag) x;
        return null;
    }

    /** Point existant à moins de {@link #SNAP} blocs (même dimension), sinon null. */
    public static CompoundTag near(PhoneData d, String dim, double x, double y, double z) {
        CompoundTag best = null;
        double bd = SNAP * SNAP;
        for (Tag t : nodes(d)) {
            CompoundTag n = (CompoundTag) t;
            if (!n.getString("dim").equals(dim) || Math.abs(n.getInt("y") - y) > SNAP_Y) continue;
            double dd = sq(n.getInt("x") - x) + sq(n.getInt("z") - z);
            if (dd <= bd) {
                bd = dd;
                best = n;
            }
        }
        return best;
    }

    private static double sq(double v) {
        return v * v;
    }

    private static long addNode(PhoneData d, String dim, int x, int y, int z) {
        CompoundTag n = new CompoundTag();
        long id = d.id();
        n.putLong("id", id);
        n.putString("dim", dim);
        n.putInt("x", x);
        n.putInt("y", y);
        n.putInt("z", z);
        nodes(d).add(n);
        return id;
    }

    /**
     * Point posé au milieu d'un tronçon existant (pas sur un de ses points) : on coupe ce tronçon pour y
     * créer un carrefour. Renvoie l'id du nouveau nœud, ou 0.
     */
    private static long splitOn(PhoneData d, String dim, int x, int y, int z, long skipWay) {
        for (Tag t : ways(d)) {
            CompoundTag w = (CompoundTag) t;
            if (w.getLong("id") == skipWay || !w.getString("dim").equals(dim)) continue;
            long[] n = w.getLongArray("n");
            for (int i = 0; i + 1 < n.length; i++) {
                CompoundTag a = node(d, n[i]), b = node(d, n[i + 1]);
                if (a == null || b == null) continue;
                double ax = a.getInt("x"), az = a.getInt("z"), bx = b.getInt("x"), bz = b.getInt("z");
                double vx = bx - ax, vz = bz - az, len2 = vx * vx + vz * vz;
                if (len2 < 1) continue;
                double k = ((x - ax) * vx + (z - az) * vz) / len2;
                if (k <= 0.05 || k >= 0.95) continue;
                double px = ax + vx * k, pz = az + vz * k;
                double py = a.getInt("y") + (b.getInt("y") - a.getInt("y")) * k;
                if (sq(px - x) + sq(pz - z) > 2.25 || Math.abs(py - y) > SNAP_Y) continue;
                long id = addNode(d, dim, x, y, z);
                long[] m = new long[n.length + 1];
                System.arraycopy(n, 0, m, 0, i + 1);
                m[i + 1] = id;
                System.arraycopy(n, i + 1, m, i + 2, n.length - i - 1);
                w.putLongArray("n", m);
                return id;
            }
        }
        return 0;
    }

    /** Point de l'outil : accroché à un carrefour existant si on clique dessus (renvoie la position accrochée). */
    public static BlockPos snap(MinecraftServer s, String dim, BlockPos pos) {
        CompoundTag n = near(PhoneData.get(s), dim, pos.getX(), pos.getY(), pos.getZ());
        return n == null ? null : new BlockPos(n.getInt("x"), n.getInt("y"), n.getInt("z"));
    }

    private static void props(CompoundTag w, CompoundTag t) {
        String name = t.getString("name").trim();
        w.putString("name", name.length() > 48 ? name.substring(0, 48) : name);
        w.putString("type", t.getString("type").isEmpty() ? "rue" : t.getString("type"));
        w.putInt("dir", Math.max(-1, Math.min(1, t.getInt("dir"))));
        w.putInt("speed", Math.max(5, Math.min(200, t.getInt("speed"))));
        w.putInt("toll", Math.max(0, Math.min(100000, t.getInt("toll"))));
        w.putInt("width", Math.max(0, Math.min(32, t.getInt("width"))));
        String kind = t.getString("kind");
        w.putString("kind", kind.equals("pont") || kind.equals("tunnel") ? kind : "");
        w.putBoolean("nocar", t.getBoolean("nocar"));
        for (String k : new String[]{"city", "cp", "country"}) {
            String v = t.getString(k).trim();
            w.putString(k, v.length() > 32 ? v.substring(0, 32) : v);
        }
    }

    /** Nœuds plus utilisés par aucune voie. */
    private static void prune(PhoneData d) {
        java.util.Set<Long> used = new java.util.HashSet<>();
        for (Tag t : ways(d)) for (long id : ((CompoundTag) t).getLongArray("n")) used.add(id);
        nodes(d).removeIf(x -> !used.contains(((CompoundTag) x).getLong("id")));
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        String dim = p.level().dimension().location().toString();
        ListTag ways = ways(d);
        switch (t.getString("a")) {
            case "gps_road_save" -> {
                long id = t.getLong("id");
                CompoundTag w = null;
                for (Tag x : ways) if (id > 0 && ((CompoundTag) x).getLong("id") == id) w = (CompoundTag) x;
                ListTag pts = t.getList("pts", Tag.TAG_COMPOUND);
                if (w == null) {
                    if (pts.size() < 2) {
                        p.displayClientMessage(Component.literal("§cPose au moins 2 points avec l'outil Voirie"), true);
                        return;
                    }
                    w = new CompoundTag();
                    w.putLong("id", d.id());
                    w.putString("dim", dim);
                    ways.add(w);
                }
                props(w, t);
                if (pts.size() >= 2) {
                    w.putString("dim", dim);
                    List<Long> ids = new ArrayList<>();
                    for (Tag x : pts) {
                        CompoundTag pt = (CompoundTag) x;
                        int px = pt.getInt("x"), pz = pt.getInt("z");
                        // Point tracé sur la carte de l'ordinateur : pas de hauteur, on prend la surface du sol
                        int py = pt.contains("y") ? pt.getInt("y")
                                : p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1;
                        CompoundTag n = near(d, dim, px, py, pz);
                        long nid = n != null ? n.getLong("id") : splitOn(d, dim, px, py, pz, w.getLong("id"));
                        if (nid == 0) nid = addNode(d, dim, px, py, pz);
                        if (ids.isEmpty() || ids.get(ids.size() - 1) != nid) ids.add(nid);
                    }
                    w.putLongArray("n", ids.stream().mapToLong(Long::longValue).toArray());
                    prune(d);
                    if (t.getBoolean("tool")) clearTool(p);
                }
                p.displayClientMessage(Component.literal("§a✔ " + label(w) + " enregistrée"), true);
            }
            case "gps_road_del" -> {
                long id = t.getLong("id");
                ways.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                prune(d);
            }
            case "gps_road_delnode" -> {
                CompoundTag n = near(d, dim, t.getInt("x"), t.getInt("y"), t.getInt("z"));
                if (n == null) return;
                long nid = n.getLong("id");
                for (Tag x : ways) {
                    CompoundTag w = (CompoundTag) x;
                    w.putLongArray("n", Arrays.stream(w.getLongArray("n")).filter(v -> v != nid).toArray());
                }
                ways.removeIf(x -> ((CompoundTag) x).getLongArray("n").length < 2);
                prune(d);
                p.displayClientMessage(Component.literal("§ePoint supprimé"), true);
            }
            case "gps_road_tp" -> {
                for (Tag x : ways) {
                    CompoundTag w = (CompoundTag) x;
                    if (w.getLong("id") != t.getLong("id")) continue;
                    long[] n = w.getLongArray("n");
                    CompoundTag a = n.length == 0 ? null : node(d, n[n.length / 2]);
                    if (a == null || !w.getString("dim").equals(dim)) {
                        p.displayClientMessage(Component.literal("§cCette voie est dans une autre dimension"), true);
                        return;
                    }
                    p.teleportTo(a.getInt("x") + 0.5, a.getInt("y") + 1, a.getInt("z") + 0.5);
                }
                return;
            }
            default -> {
                return;
            }
        }
        d.setDirty();
        broadcast(p.server);
    }

    // ------------------------------------------------------------ péages

    /** Dernier passage vu (joueur|voie → tick) : un péage est payé à chaque nouveau passage (absent depuis 60 s). */
    private static final java.util.Map<String, Integer> SEEN = new java.util.HashMap<>();

    /** Joueurs en véhicule sur une voie à péage : débit sur leur compte bancaire. */
    public static void tick(MinecraftServer s) {
        int now = s.getTickCount();
        if (now % 10 != 0) return;
        PhoneData d = PhoneData.get(s);
        if (ways(d).isEmpty()) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.getVehicle() == null) continue;
            CompoundTag w = tollWay(d, p.level().dimension().location().toString(), p.getX(), p.getY(), p.getZ());
            if (w == null) continue;
            String key = p.getUUID() + "|" + w.getLong("id");
            Integer last = SEEN.put(key, now);
            if (last != null && now - last < 1200) continue;
            long cents = w.getInt("toll") * 100L;
            ServerEco.credit(d, ServerEco.bankUser(p), -cents, "Péage " + label(w));
            d.setDirty();
            p.displayClientMessage(Component.literal("§ePéage " + label(w) + " : " + w.getInt("toll") + " € débités"), true);
            p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
        }
        if (now % 6000 == 0) SEEN.values().removeIf(t -> now - t > 1200);
    }

    private static CompoundTag tollWay(PhoneData d, String dim, double x, double y, double z) {
        for (Tag t : ways(d)) {
            CompoundTag w = (CompoundTag) t;
            if (w.getInt("toll") <= 0 || !w.getString("dim").equals(dim)) continue;
            long[] n = w.getLongArray("n");
            for (int i = 0; i + 1 < n.length; i++) {
                CompoundTag a = node(d, n[i]), b = node(d, n[i + 1]);
                if (a == null || b == null) continue;
                double ax = a.getInt("x") + 0.5, az = a.getInt("z") + 0.5, vx = b.getInt("x") - a.getInt("x"), vz = b.getInt("z") - a.getInt("z");
                double len2 = vx * vx + vz * vz;
                double k = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - ax) * vx + (z - az) * vz) / len2));
                double py = a.getInt("y") + (b.getInt("y") - a.getInt("y")) * k + 1;
                if (sq(ax + vx * k - x) + sq(az + vz * k - z) <= 16 && Math.abs(py - y) < 3) return w;
            }
        }
        return null;
    }

    static String label(CompoundTag w) {
        String n = w.getString("name");
        return n.isBlank() ? "La voie" : n;
    }

    private static void clearTool(ServerPlayer p) {
        for (ItemStack st : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()})
            if (st.getItem() instanceof com.minephone.item.RoadToolItem && st.getTag() != null) st.getTag().remove("pts");
    }
}
