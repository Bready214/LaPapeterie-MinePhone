package com.minephone.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/**
 * Réseau de rues côté client (reçu du serveur) et calcul d'itinéraire dessus : plus court en temps,
 * sens uniques respectés en voiture, voies piétonnes interdites aux voitures, péages évitables.
 */
public final class Roads {
    private Roads() {}

    public static final String[] TYPES = {"rue", "avenue", "boulevard", "allée", "impasse", "chemin", "route", "voie rapide", "autoroute", "parking", "piéton", "rond-point"};
    public static final String[] KINDS = {"", "pont", "tunnel"};

    public static final class Way {
        public long id;
        public String name, type, kind, dim, city = "", cp = "", country = "";
        public int dir, speed, toll;
        /** Largeur de la chaussée en blocs (une voie par sens sur une route à double sens). */
        public int width;
        public boolean noCar;
        public long[] n;

        public boolean carsAllowed() {
            return !noCar && !type.equals("piéton");
        }

        public boolean roundabout() {
            return type.equals("rond-point");
        }

        public String label() {
            if (!name.isBlank()) return name;
            if (roundabout()) return "Rond-point";
            return Character.toUpperCase(type.charAt(0)) + type.substring(1) + " sans nom";
        }
    }

    public static final Map<Long, int[]> NODES = new HashMap<>();
    public static final List<Way> WAYS = new ArrayList<>();

    public static int defSpeed(String type) {
        return switch (type) {
            case "boulevard" -> 70;
            case "allée", "impasse", "chemin" -> 30;
            case "route" -> 80;
            case "voie rapide" -> 110;
            case "autoroute" -> 130;
            case "parking" -> 20;
            case "rond-point" -> 30;
            case "piéton" -> 5;
            default -> 50;
        };
    }

    public static void load(CompoundTag t) {
        NODES.clear();
        WAYS.clear();
        for (Tag x : t.getList("nodes", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) x;
            NODES.put(n.getLong("id"), new int[]{n.getInt("x"), n.getInt("y"), n.getInt("z")});
        }
        for (Tag x : t.getList("ways", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Way w = new Way();
            w.id = c.getLong("id");
            w.name = c.getString("name");
            w.type = c.getString("type").isEmpty() ? "rue" : c.getString("type");
            w.kind = c.getString("kind");
            w.dim = c.getString("dim");
            w.dir = c.getInt("dir");
            w.speed = c.getInt("speed") > 0 ? c.getInt("speed") : defSpeed(w.type);
            w.toll = c.getInt("toll");
            w.noCar = c.getBoolean("nocar");
            w.width = c.getInt("width") > 0 ? c.getInt("width") : w.dir == 0 ? 6 : 3;
            w.n = c.getLongArray("n");
            w.city = c.getString("city");
            w.cp = c.getString("cp");
            w.country = c.getString("country");
            WAYS.add(w);
        }
    }

    public static CompoundTag toTag(Way w) {
        CompoundTag t = new CompoundTag();
        t.putLong("id", w.id);
        t.putString("name", w.name);
        t.putString("type", w.type);
        t.putString("kind", w.kind);
        t.putInt("dir", w.dir);
        t.putInt("speed", w.speed);
        t.putInt("toll", w.toll);
        t.putBoolean("nocar", w.noCar);
        t.putInt("width", w.width);
        t.putString("city", w.city);
        t.putString("cp", w.cp);
        t.putString("country", w.country);
        return t;
    }

    /** « 75001 Paris, France » (vide si rien n'est renseigné). */
    public static String place(Way w) {
        String c = (w.cp + " " + w.city).trim();
        if (!w.country.isBlank()) c = c.isEmpty() ? w.country : c + ", " + w.country;
        return c;
    }

    /** Même rue : même nom exact (et même ville), même si elle est tracée en plusieurs voies. */
    public static boolean same(Way a, Way b) {
        if (a == null || b == null) return false;
        return a == b || (!a.name.isBlank() && a.name.equals(b.name) && place(a).equals(place(b)));
    }

    public static Way byId(long id) {
        for (Way w : WAYS) if (w.id == id) return w;
        return null;
    }

    /** Point au milieu de la voie (x, y, z), pour y aller. */
    public static int[] middle(Way w) {
        if (w.n.length == 0) return null;
        return NODES.get(w.n[w.n.length / 2]);
    }

    /** Voies à moins de {@code max} blocs, de la plus proche à la plus lointaine. */
    public static List<Way> near(String dim, double x, double y, double z, double max) {
        List<Object[]> l = new ArrayList<>();
        for (Way w : WAYS) {
            if (!w.dim.equals(dim)) continue;
            double best = Double.MAX_VALUE;
            for (int i = 0; i + 1 < w.n.length; i++) {
                double[] pr = proj(w, i, x, z);
                if (pr != null) best = Math.min(best, Math.hypot(pr[0] - x, pr[1] - z) + Math.abs(pr[2] - y));
            }
            if (best <= max) l.add(new Object[]{best, w});
        }
        l.sort(Comparator.comparingDouble(o -> (double) o[0]));
        List<Way> out = new ArrayList<>();
        for (Object[] o : l) out.add((Way) o[1]);
        return out;
    }

    /** Projection de (x, z) sur le tronçon i : {px, pz, py, k}. */
    private static double[] proj(Way w, int i, double x, double z) {
        int[] a = NODES.get(w.n[i]), b = NODES.get(w.n[i + 1]);
        if (a == null || b == null) return null;
        double vx = b[0] - a[0], vz = b[2] - a[2], len2 = vx * vx + vz * vz;
        double k = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * vx + (z - a[2]) * vz) / len2));
        return new double[]{a[0] + vx * k, a[2] + vz * k, a[1] + (b[1] - a[1]) * k, k};
    }

    /** Côté de la voie (dans le sens du tracé) : 1 à droite, -1 à gauche. */
    public static int side(Way w, double x, double z) {
        double bd = Double.MAX_VALUE;
        int side = 1;
        for (int i = 0; i + 1 < w.n.length; i++) {
            double[] pr = proj(w, i, x, z);
            if (pr == null) continue;
            double d = Math.hypot(pr[0] - x, pr[1] - z);
            if (d < bd) {
                bd = d;
                int[] a = NODES.get(w.n[i]), b = NODES.get(w.n[i + 1]);
                double cross = (b[0] - a[0]) * (z - a[2]) - (b[2] - a[2]) * (x - a[0]);
                side = cross >= 0 ? 1 : -1;
            }
        }
        return side;
    }

    /** Titre d'une adresse : « 12 bis Rue de la Paix » (ou son nom si ce n'est pas un numéro). */
    public static String address(CompoundTag pl) {
        if (!pl.contains("way")) return pl.getString("name");
        Way w = byId(pl.getLong("way"));
        String street = w == null ? "" : w.label();
        String num = pl.getInt("num") > 0 ? pl.getInt("num") + (pl.getString("bis").isEmpty() ? "" : " " + pl.getString("bis")) + " " : "";
        return (num + street).trim();
    }

    /** Ville de l'adresse (celle de sa rue). */
    public static String addressPlace(CompoundTag pl) {
        Way w = pl.contains("way") ? byId(pl.getLong("way")) : null;
        return w == null ? "" : place(w);
    }

    public static double length(Way w) {
        double s = 0;
        for (int i = 0; i + 1 < w.n.length; i++) {
            int[] a = NODES.get(w.n[i]), b = NODES.get(w.n[i + 1]);
            if (a != null && b != null) s += Math.hypot(b[0] - a[0], b[2] - a[2]);
        }
        return s;
    }

    /** Voie la plus proche d'un point (horizontalement, à {@code max} blocs), pour afficher « rue de … ». */
    public static Way nearest(String dim, double x, double y, double z, double max) {
        Seg s = nearestSeg(dim, x, y, z, max, null);
        return s == null ? null : s.w;
    }

    // ------------------------------------------------------------ itinéraire

    private record Seg(Way w, int i, double k, double px, double py, double pz, double d) {}

    private static Seg nearestSeg(String dim, double x, double y, double z, double max, java.util.function.Predicate<Way> ok) {
        Seg best = null;
        for (Way w : WAYS) {
            if (!w.dim.equals(dim) || (ok != null && !ok.test(w))) continue;
            for (int i = 0; i + 1 < w.n.length; i++) {
                int[] a = NODES.get(w.n[i]), b = NODES.get(w.n[i + 1]);
                if (a == null || b == null) continue;
                double vx = b[0] - a[0], vz = b[2] - a[2], len2 = vx * vx + vz * vz;
                double k = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * vx + (z - a[2]) * vz) / len2));
                double px = a[0] + vx * k, pz = a[2] + vz * k, py = a[1] + (b[1] - a[1]) * k;
                double h = Math.hypot(px - x, pz - z);
                if (h > max) continue;
                // La hauteur compte double : sous un pont, on préfère la rue du dessous.
                double d = h + Math.abs(py - y) * 2;
                if (best == null || d < best.d) best = new Seg(w, i, k, px, py, pz, d);
            }
        }
        return best;
    }

    private record Edge(long to, double cost, Way w) {}

    /** Résultat (du point d'entrée sur le réseau au point de sortie) : points (x, z) tous les 2 blocs, voie de chaque point (null hors réseau), virages et péage. */
    public record Result(List<int[]> pts, List<Way> ways, List<int[]> turns, int toll) {}

    private static final long S = -1, G = -2;

    /**
     * Itinéraire sur le réseau, ou null si le départ ou l'arrivée est trop loin d'une voie ({@code reach} blocs)
     * ou qu'aucun chemin n'existe (sens uniques…).
     */
    public static Result route(String dim, double sx, double sy, double sz, double tx, double ty, double tz,
                               boolean car, boolean avoidTolls, double reach) {
        java.util.function.Predicate<Way> ok = w -> !car || w.carsAllowed();
        Seg a = nearestSeg(dim, sx, sy, sz, reach, ok), b = nearestSeg(dim, tx, ty, tz, reach, ok);
        if (a == null || b == null) return null;
        Map<Long, List<Edge>> adj = new HashMap<>();
        for (Way w : WAYS) {
            if (!w.dim.equals(dim) || !ok.test(w)) continue;
            for (int i = 0; i + 1 < w.n.length; i++) {
                int[] p = NODES.get(w.n[i]), q = NODES.get(w.n[i + 1]);
                if (p == null || q == null) continue;
                double c = cost(w, Math.hypot(q[0] - p[0], q[2] - p[2]), car, avoidTolls);
                if (fwd(w, car)) adj.computeIfAbsent(w.n[i], k -> new ArrayList<>()).add(new Edge(w.n[i + 1], c, w));
                if (bwd(w, car)) adj.computeIfAbsent(w.n[i + 1], k -> new ArrayList<>()).add(new Edge(w.n[i], c, w));
            }
        }
        // Départ et arrivée projetés sur leur tronçon : nœuds virtuels S et G.
        long a0 = a.w.n[a.i], a1 = a.w.n[a.i + 1], b0 = b.w.n[b.i], b1 = b.w.n[b.i + 1];
        double la = seglen(a.w, a.i), lb = seglen(b.w, b.i);
        List<Edge> se = new ArrayList<>();
        if (fwd(a.w, car)) se.add(new Edge(a1, cost(a.w, la * (1 - a.k), car, avoidTolls), a.w));
        if (bwd(a.w, car)) se.add(new Edge(a0, cost(a.w, la * a.k, car, avoidTolls), a.w));
        if (a.w == b.w && a.i == b.i && ((b.k >= a.k && fwd(a.w, car)) || (b.k <= a.k && bwd(a.w, car))))
            se.add(new Edge(G, cost(a.w, la * Math.abs(b.k - a.k), car, avoidTolls), a.w));
        adj.put(S, se);
        if (fwd(b.w, car)) adj.computeIfAbsent(b0, k -> new ArrayList<>()).add(new Edge(G, cost(b.w, lb * b.k, car, avoidTolls), b.w));
        if (bwd(b.w, car)) adj.computeIfAbsent(b1, k -> new ArrayList<>()).add(new Edge(G, cost(b.w, lb * (1 - b.k), car, avoidTolls), b.w));
        // Dijkstra
        Map<Long, Double> dist = new HashMap<>();
        Map<Long, Long> prev = new HashMap<>();
        Map<Long, Way> via = new HashMap<>();
        PriorityQueue<Object[]> pq = new PriorityQueue<>(Comparator.comparingDouble(o -> (double) o[0]));
        dist.put(S, 0.0);
        pq.add(new Object[]{0.0, S});
        while (!pq.isEmpty()) {
            Object[] o = pq.poll();
            long u = (long) o[1];
            double du = (double) o[0];
            if (du > dist.getOrDefault(u, Double.MAX_VALUE)) continue;
            if (u == G) break;
            for (Edge e : adj.getOrDefault(u, List.of())) {
                double nd = du + e.cost;
                if (nd < dist.getOrDefault(e.to, Double.MAX_VALUE)) {
                    dist.put(e.to, nd);
                    prev.put(e.to, u);
                    via.put(e.to, e.w);
                    pq.add(new Object[]{nd, e.to});
                }
            }
        }
        if (!dist.containsKey(G)) return null;
        // Sommets du trajet
        LinkedList<Long> ids = new LinkedList<>();
        for (Long c = G; c != null; c = prev.get(c)) ids.addFirst(c);
        List<double[]> verts = new ArrayList<>();
        List<Way> vway = new ArrayList<>(); // voie empruntée pour arriver à ce sommet
        List<Long> vid = new ArrayList<>();
        for (long id : ids) {
            double[] p;
            if (id == S) p = new double[]{a.px, a.pz};
            else if (id == G) p = new double[]{b.px, b.pz};
            else {
                int[] n = NODES.get(id);
                p = new double[]{n[0] + 0.5, n[2] + 0.5};
            }
            verts.add(p);
            vway.add(id == S ? null : via.get(id));
            vid.add(id);
        }
        // Points tous les 2 blocs + virages
        List<int[]> pts = new ArrayList<>();
        List<Way> pw = new ArrayList<>();
        List<int[]> turns = new ArrayList<>();
        Map<Long, Integer> degree = new HashMap<>();
        for (Way w : WAYS) {
            if (!w.dim.equals(dim)) continue;
            for (int i = 0; i < w.n.length; i++) degree.merge(w.n[i], (i == 0 || i == w.n.length - 1) ? 1 : 2, Integer::sum);
        }
        for (int v = 0; v + 1 < verts.size(); v++) {
            double[] p = verts.get(v), q = verts.get(v + 1);
            Way w = vway.get(v + 1);
            if (v > 0 && vid.get(v) > 0) {
                Way in = vway.get(v);
                double d = Math.toDegrees(norm(Math.atan2(q[1] - p[1], q[0] - p[0]) - Math.atan2(p[1] - verts.get(v - 1)[1], p[0] - verts.get(v - 1)[0])));
                int wi = w == null ? -1 : WAYS.indexOf(w);
                if (w != null && w.roundabout() && (in == null || !in.roundabout())) {
                    // Entrée dans un rond-point : on annonce la sortie (carrefours comptés jusqu'à la sortie)
                    int n = 1, k = v + 1;
                    while (k + 1 < verts.size() && vway.get(k + 1) != null && vway.get(k + 1).roundabout()) {
                        if (vid.get(k) > 0 && degree.getOrDefault(vid.get(k), 0) > 2) n++;
                        k++;
                    }
                    Way ex = k + 1 < vway.size() ? vway.get(k + 1) : null;
                    turns.add(new int[]{pts.size(), 3, ex == null ? -1 : WAYS.indexOf(ex), n});
                } else if ((in != null && in.roundabout()) || (w != null && w.roundabout())) {
                    // dans le rond-point ou en sortie : déjà annoncé à l'entrée
                } else if (Math.abs(d) > 35) turns.add(new int[]{pts.size(), d > 0 ? 1 : -1, wi});
                else if (in != null && w != null && !same(in, w) && !in.label().equals(w.label()) && degree.getOrDefault(vid.get(v), 0) > 2)
                    turns.add(new int[]{pts.size(), 0, wi});
            }
            double len = Math.hypot(q[0] - p[0], q[1] - p[1]);
            int steps = Math.max(1, (int) (len / 2));
            // Double sens en voiture : le tracé est au milieu, on guide sur la voie de droite.
            double off = car && w != null && w.dir == 0 && !w.roundabout() && len > 0 ? w.width / 4.0 / len : 0;
            double ox = -(q[1] - p[1]) * off, oz = (q[0] - p[0]) * off;
            for (int s = 0; s < steps; s++) {
                double k = s / (double) steps;
                pts.add(new int[]{(int) Math.floor(p[0] + (q[0] - p[0]) * k + ox), (int) Math.floor(p[1] + (q[1] - p[1]) * k + oz)});
                pw.add(w);
            }
        }
        pts.add(new int[]{(int) Math.floor(b.px), (int) Math.floor(b.pz)});
        pw.add(b.w);
        turns.add(new int[]{pts.size() - 1, 2, -1});
        int toll = 0;
        if (car) {
            Set<Way> seen = new HashSet<>();
            for (Way w : pw) if (w != null && w.toll > 0 && seen.add(w)) toll += w.toll;
        }
        return new Result(pts, pw, turns, toll);
    }

    private static boolean fwd(Way w, boolean car) {
        return !car || w.dir >= 0;
    }

    private static boolean bwd(Way w, boolean car) {
        return !car || w.dir <= 0;
    }

    private static double seglen(Way w, int i) {
        int[] p = NODES.get(w.n[i]), q = NODES.get(w.n[i + 1]);
        return Math.hypot(q[0] - p[0], q[2] - p[2]);
    }

    /** Coût d'un tronçon : temps en voiture (selon la vitesse de la voie), distance à pied. */
    private static double cost(Way w, double len, boolean car, boolean avoidTolls) {
        if (!car) return len;
        double c = len / Math.max(5, w.speed);
        if (w.toll > 0) c += avoidTolls ? 1000 : 0.05;
        return c;
    }

    private static double norm(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }
}
