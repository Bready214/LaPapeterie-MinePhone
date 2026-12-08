package com.minephone.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.*;

/**
 * GPS : calcule un itinéraire (A* sur la surface, routes privilégiées en voiture), suit le joueur,
 * annonce les manœuvres (voix de synthèse du système, désactivable) et continue téléphone rangé.
 */
public final class Gps {
    public static boolean active, voice = true, car = true, avoidTolls;
    /** Voie de chaque point de ROUTE (null hors réseau de rues). */
    public static final List<Roads.Way> ROUTE_WAYS = new ArrayList<>();
    /** Total des péages du trajet (voiture). */
    public static int toll;
    public static int destX, destY = 64, destZ;
    public static String destName = "";
    /** Points de l'itinéraire (x, z), du départ vers la destination. */
    public static final List<int[]> ROUTE = new ArrayList<>();
    /** Manœuvres : index dans ROUTE, type (-1 gauche, 1 droite, 0 tout droit, 2 arrivée). */
    public static final List<int[]> TURNS = new ArrayList<>();
    public static int nearest;
    /** Adresses partagées (configurées sur l'ordinateur, appli Gestion GPS). */
    public static final List<net.minecraft.nbt.CompoundTag> PLACES = new ArrayList<>();
    public static boolean admin;
    private static long lastPlan, lastSpoken;
    private static String spokenKey = "";
    private static int straightRest; // distance à vol d'oiseau au-delà de la zone calculée

    private static int STEP = 2;
    private static Roads.Way lastWay;
    private static final int MAX_SPAN = 600, MAX_NODES = 250000;

    private Gps() {}

    public static void start(int x, int z, String name) {
        var p = Minecraft.getInstance().player;
        start(x, p == null ? 64 : p.getBlockY(), z, name);
    }

    public static void start(int x, int y, int z, String name) {
        destY = y;
        destX = x;
        destZ = z;
        destName = name == null || name.isBlank() ? x + ", " + z : name;
        active = true;
        spokenKey = "";
        plan();
        XaeroBridge.setDestination(destX, destY, destZ, destName);
        say("Itinéraire calculé. " + distanceText(remaining()) + ", environ " + durationText(remaining()) + ".");
    }

    public static void stop() {
        active = false;
        ROUTE.clear();
        ROUTE_WAYS.clear();
        toll = 0;
        TURNS.clear();
        XaeroBridge.clear();
    }

    // ------------------------------------------------------------ calcul

    /** Route pour les voitures : la chaussée FlenixRoads. */
    private static final String CAR_ROAD = "flenixroads:road_block_fine";
    /** Vrai si au moins une route existe dans la zone du calcul (sinon on se rabat sur l'herbe et la terre). */
    private static boolean roadsHere;
    private static final String PATH = "minecraft:dirt_path";

    /**
     * Hauteur du sol : la carte WORLD_SURFACE (la seule tenue à jour côté client), puis on descend sous
     * les herbes, fleurs, torches… qui n'arrêtent pas une voiture.
     */
    private static int ground(Level lv, int x, int z) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos(x, lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        for (int i = 0; i < 4 && mp.getY() > lv.getMinBuildHeight(); i++) {
            BlockState st = lv.getBlockState(mp);
            if (!st.getCollisionShape(lv, mp).isEmpty() || !st.getFluidState().isEmpty()) break;
            mp.move(0, -1, 0);
        }
        return mp.getY();
    }

    private static String id(BlockState s) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    private static boolean grassOrDirt(String id) {
        return id.equals("minecraft:grass_block") || id.equals("minecraft:dirt") || id.equals("minecraft:coarse_dirt")
                || id.equals("minecraft:rooted_dirt") || id.equals("minecraft:dirt_path") || id.equals("minecraft:podzol");
    }

    /** Case non carrossable (voiture) : interdite, sauf tout près du départ ou de l'arrivée. */
    private static final int OFF = -1;
    /** Distance (en cases) autour du départ et de l'arrivée où la voiture peut quitter la route. */
    private static final int REACH = 16;

    /** Blocs FlenixRoads de chaussée (route, marquages, rues) — pas les trottoirs. */
    private static boolean carRoad(String id) {
        if (!id.startsWith("flenixroads:")) return false;
        String n = id.substring(12);
        return n.startsWith("road_block") || n.startsWith("street_block") || n.startsWith("line_block")
                || n.startsWith("double_line_block") || n.startsWith("icon_");
    }

    private static boolean drivable(Level lv, int x, int z) {
        if (!lv.hasChunk(x >> 4, z >> 4)) return false;
        String id = id(lv.getBlockState(new BlockPos(x, ground(lv, x, z), z)));
        return carRoad(id) || id.equals(PATH);
    }

    /** Petite coupure dans un chemin (fleur, lanterne, bloc manquant) : une route ou un chemin à 2 blocs. */
    private static boolean gap(Level lv, int x, int z) {
        int n = 0;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if ((dx != 0 || dz != 0) && drivable(lv, x + dx, z + dz) && ++n >= 2) return true;
        return false;
    }

    /** Coût d'une case (x, z) et sa hauteur. */
    private static int[] cell(Level lv, int x, int z) {
        if (!lv.hasChunk(x >> 4, z >> 4)) return new int[]{car ? OFF : 6, Integer.MIN_VALUE};
        int y = ground(lv, x, z);
        BlockState s = lv.getBlockState(new BlockPos(x, y, z));
        if (!car) {
            // À pied : le plus court, quel que soit le bloc (l'eau ralentit).
            return new int[]{s.getFluidState().isEmpty() ? 1 : 4, y};
        }
        // Voiture : uniquement la route FlenixRoads et les chemins de terre. La case couvre 2×2 blocs,
        // pour ne pas rater un chemin d'un seul bloc de large.
        int best = OFF;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < STEP; dx++)
            for (int dz = 0; dz < STEP; dz++) {
                int bx = x + dx, bz = z + dz;
                mp.set(bx, ground(lv, bx, bz), bz);
                String id = id(lv.getBlockState(mp));
                if (carRoad(id)) return new int[]{1, mp.getY()};
                if (id.equals(PATH)) best = 2;
            }
        return new int[]{best, y};
    }

    /** Cherche s'il y a au moins un bloc de route dans le rectangle (échantillonné tous les 3 blocs). */
    private static boolean anyRoad(Level lv, int x0, int z0, int x1, int z1) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x += 3)
            for (int z = z0; z <= z1; z += 3) {
                if (!lv.hasChunk(x >> 4, z >> 4)) continue;
                mp.set(x, ground(lv, x, z), z);
                if (id(lv.getBlockState(mp)).equals(CAR_ROAD)) return true;
            }
        return false;
    }

    public static void plan() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        lastPlan = System.currentTimeMillis();
        if (planRoads()) return;
        ROUTE_WAYS.clear();
        toll = 0;
        // Voiture : grille au bloc près, pour suivre les chemins d'un seul bloc de large.
        STEP = car ? 1 : 2;
        Level lv = mc.level;
        int sx = mc.player.getBlockX(), sz = mc.player.getBlockZ();
        // Cible intermédiaire si la destination est très loin : on calcule jusqu'au bord de la fenêtre.
        double dist = Math.hypot(destX - sx, destZ - sz);
        int tx = destX, tz = destZ;
        straightRest = 0;
        if (dist > MAX_SPAN) {
            tx = sx + (int) ((destX - sx) * MAX_SPAN / dist);
            tz = sz + (int) ((destZ - sz) * MAX_SPAN / dist);
            straightRest = (int) (dist - MAX_SPAN);
        }
        boolean[] ok = new boolean[1];
        List<int[]> pts = astar(lv, sx, sz, tx, tz, ok);
        if (!ok[0]) straightRest += (int) Math.hypot(tx - pts.get(pts.size() - 1)[0], tz - pts.get(pts.size() - 1)[1]);
        ROUTE.clear();
        ROUTE.addAll(pts);
        if (straightRest > 0) ROUTE.add(new int[]{destX, destZ});
        nearest = 0;
        buildTurns();
    }

    /** Itinéraire sur le réseau de rues tracé à l'outil Voirie, s'il couvre le départ et l'arrivée. */
    private static boolean planRoads() {
        var mc = Minecraft.getInstance();
        if (Roads.WAYS.isEmpty()) return false;
        String dim = mc.level.dimension().location().toString();
        var r = Roads.route(dim, mc.player.getX(), mc.player.getY(), mc.player.getZ(), destX + 0.5, destY, destZ + 0.5,
                car, avoidTolls, 96);
        if (r == null) return false;
        // Accès au réseau et fin du trajet : A* sur les blocs (à pied, pour couper par un terrain ou un parking).
        boolean wasCar = car;
        car = false;
        STEP = 2;
        boolean[] ok = new boolean[1];
        int[] in = r.pts().get(0), out = r.pts().get(r.pts().size() - 1);
        List<int[]> head = Math.hypot(in[0] - mc.player.getX(), in[1] - mc.player.getZ()) > 4
                ? astar(mc.level, mc.player.getBlockX(), mc.player.getBlockZ(), in[0], in[1], ok) : new ArrayList<>();
        List<int[]> tail = Math.hypot(out[0] - destX, out[1] - destZ) > 4
                ? astar(mc.level, out[0], out[1], destX, destZ, ok) : new ArrayList<>();
        car = wasCar;
        STEP = 2;
        straightRest = 0;
        ROUTE.clear();
        ROUTE_WAYS.clear();
        ROUTE.addAll(head);
        for (int i = 0; i < head.size(); i++) ROUTE_WAYS.add(null);
        ROUTE.addAll(r.pts());
        ROUTE_WAYS.addAll(r.ways());
        int base = head.size();
        if (!tail.isEmpty()) tail.remove(0);
        ROUTE.addAll(tail);
        for (int i = 0; i < tail.size(); i++) ROUTE_WAYS.add(null);
        if (ROUTE.isEmpty() || ROUTE.get(ROUTE.size() - 1)[0] != destX || ROUTE.get(ROUTE.size() - 1)[1] != destZ) {
            ROUTE.add(new int[]{destX, destZ});
            ROUTE_WAYS.add(null);
        }
        TURNS.clear();
        for (int[] t : r.turns()) {
            if (t[1] == 2) continue;
            int[] c = t.clone();
            c[0] += base;
            TURNS.add(c);
        }
        TURNS.add(new int[]{ROUTE.size() - 1, 2, -1});
        toll = r.toll();
        nearest = 0;
        return true;
    }

    /** Voie sur laquelle on roule en ce moment (null hors réseau). */
    public static Roads.Way currentWay() {
        if (ROUTE_WAYS.isEmpty()) return null;
        int i = Math.min(nearest, ROUTE_WAYS.size() - 1);
        return ROUTE_WAYS.get(i);
    }

    /** Nom de la voie après un virage (vide si inconnu). */
    /** « première », « 2e »… pour la sortie d'un rond-point. */
    public static String exit(int[] t) {
        int n = t.length > 3 ? t[3] : 1;
        return n == 1 ? "première" : n + "e";
    }

    public static String turnName(int[] t) {
        if (t.length < 3 || t[2] < 0 || t[2] >= Roads.WAYS.size()) return "";
        return Roads.WAYS.get(t[2]).label();
    }

    /** A* sur les blocs de (sx, sz) vers (tx, tz) ; ok[0] = arrivée atteinte (sinon on s'arrête au plus près). */
    private static List<int[]> astar(Level lv, int sx, int sz, int tx, int tz, boolean[] ok) {
        int minX = Math.min(sx, tx) - 64, minZ = Math.min(sz, tz) - 64;
        int gw = (Math.abs(tx - sx) + 128) / STEP + 1, gh = (Math.abs(tz - sz) + 128) / STEP + 1;
        roadsHere = false;
        int start = idx((sx - minX) / STEP, (sz - minZ) / STEP, gw), goal = idx((tx - minX) / STEP, (tz - minZ) / STEP, gw);
        int n = gw * gh;
        float[] g = new float[n];
        Arrays.fill(g, Float.MAX_VALUE);
        int[] from = new int[n];
        int[] cost = new int[n], hgt = new int[n];
        boolean[] known = new boolean[n], closed = new boolean[n];
        PriorityQueue<float[]> open = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        g[start] = 0;
        from[start] = -1;
        int gx = (tx - minX) / STEP, gz = (tz - minZ) / STEP;
        open.add(new float[]{0, start});
        int expanded = 0, found = -1, best = start;
        float bestH = Float.MAX_VALUE;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        while (!open.isEmpty() && expanded < MAX_NODES) {
            int cur = (int) open.poll()[1];
            if (closed[cur]) continue;
            closed[cur] = true;
            expanded++;
            if (cur == goal) {
                found = cur;
                break;
            }
            int cx = cur % gw, cz = cur / gw;
            float h0 = (float) Math.hypot(gx - cx, gz - cz);
            if (h0 < bestH) {
                bestH = h0;
                best = cur;
            }
            int curH = height(lv, cur, gw, minX, minZ, known, cost, hgt);
            for (int[] d : dirs) {
                int nx = cx + d[0], nz = cz + d[1];
                if (nx < 0 || nz < 0 || nx >= gw || nz >= gh) continue;
                int ni = idx(nx, nz, gw);
                if (closed[ni]) continue;
                int nh = height(lv, ni, gw, minX, minZ, known, cost, hgt);
                int c = cost[ni];
                if (c == OFF) {
                    // Hors route : seulement pour rejoindre la route depuis le départ ou atteindre l'arrivée.
                    int sxc = start % gw, szc = start / gw;
                    boolean near = Math.max(Math.abs(nx - sxc), Math.abs(nz - szc)) <= REACH
                            || Math.max(Math.abs(nx - gx), Math.abs(nz - gz)) <= REACH;
                    if (near) c = 40;
                    else if (gap(lv, minX + nx * STEP, minZ + nz * STEP)) c = 25;
                    else continue;
                }
                float step = (d[0] != 0 && d[1] != 0 ? 1.414f : 1f) * c;
                if (curH != Integer.MIN_VALUE && nh != Integer.MIN_VALUE) {
                    int dy = Math.abs(nh - curH);
                    if (dy > STEP + 1) step += car ? 60 : 15 * dy; // falaise / mur
                    else if (dy > 1) step += car ? 6 : 2;
                }
                float ng = g[cur] + step;
                if (ng < g[ni]) {
                    g[ni] = ng;
                    from[ni] = cur;
                    open.add(new float[]{ng + (float) Math.hypot(gx - nx, gz - nz) * 1.05f, ni});
                }
            }
        }
        int end = found >= 0 ? found : best;
        com.minephone.MinePhone.LOGGER.info("GPS {} : {} cases explorées, arrivée {}", car ? "voiture" : "à pied", expanded,
                found >= 0 ? "trouvée" : "NON trouvée (repli au plus près)");
        LinkedList<int[]> pts = new LinkedList<>();
        for (int c = end; c != -1; c = from[c]) pts.addFirst(new int[]{minX + (c % gw) * STEP, minZ + (c / gw) * STEP});
        ok[0] = found >= 0;
        return pts;
    }

    private static int idx(int x, int z, int w) {
        return z * w + x;
    }

    private static int height(Level lv, int i, int gw, int minX, int minZ, boolean[] known, int[] cost, int[] hgt) {
        if (!known[i]) {
            int[] c = cell(lv, minX + (i % gw) * STEP, minZ + (i / gw) * STEP);
            cost[i] = c[0];
            hgt[i] = c[1];
            known[i] = true;
        }
        return hgt[i];
    }

    /** Repère les virages : changement de cap de plus de 35° mesuré sur ~10 blocs. */
    private static void buildTurns() {
        TURNS.clear();
        int look = 10 / STEP;
        int lastTurn = -100;
        for (int i = look; i < ROUTE.size() - look; i++) {
            double a1 = heading(ROUTE.get(i - look), ROUTE.get(i)), a2 = heading(ROUTE.get(i), ROUTE.get(i + look));
            double d = Math.toDegrees(norm(a2 - a1));
            if (Math.abs(d) > 35 && i - lastTurn > look * 2) {
                TURNS.add(new int[]{i, d > 0 ? 1 : -1});
                lastTurn = i;
            }
        }
        TURNS.add(new int[]{ROUTE.size() - 1, 2});
    }

    private static double heading(int[] a, int[] b) {
        return Math.atan2(b[1] - a[1], b[0] - a[0]);
    }

    private static double norm(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    // ------------------------------------------------------------ suivi

    public static void tick() {
        if (!active) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || ROUTE.isEmpty()) return;
        double px = mc.player.getX(), pz = mc.player.getZ();
        if (Math.hypot(destX - px, destZ - pz) < 8) {
            say("Vous êtes arrivé à destination.");
            ClientPhone.notify("gps", "GPS", "Vous êtes arrivé : " + destName);
            stop();
            return;
        }
        // Point le plus proche, en avançant
        int best = nearest;
        double bd = Double.MAX_VALUE;
        for (int i = Math.max(0, nearest - 10); i < Math.min(ROUTE.size(), nearest + 80); i++) {
            int[] p = ROUTE.get(i);
            double d = Math.hypot(p[0] - px, p[1] - pz);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        nearest = best;
        long now = System.currentTimeMillis();
        // Hors itinéraire : nouveau calcul
        Roads.Way onWay = currentWay();
        if (bd > 14 + (onWay == null ? 0 : onWay.width / 2.0) && now - lastPlan > 3000) {
            plan();
            say("Recalcul de l'itinéraire.");
            return;
        }
        // Zone calculée bientôt épuisée (destination lointaine) : on prolonge.
        if (straightRest > 0 && ROUTE.size() - nearest < 60 && now - lastPlan > 5000) plan();
        Roads.Way cw = currentWay();
        if (cw != lastWay) {
            if (cw != null && lastWay != null && now - lastSpoken > 1500) {
                if (cw.toll > 0 && car) say("Péage : " + cw.toll + " euros.");
                else if (cw.kind.equals("tunnel")) say("Entrée dans le tunnel" + (cw.name.isBlank() ? "." : " " + cw.name + "."));
                else if (cw.kind.equals("pont")) say("Vous passez sur " + (cw.name.isBlank() ? "le pont." : cw.name + "."));
            }
            lastWay = cw;
        }
        int[] t = nextTurn();
        if (t == null) return;
        int d = distTo(t[0]);
        String key = t[0] + ":" + (d < 40 ? "near" : d < 130 ? "mid" : "far");
        if (!key.equals(spokenKey) && (d < 40 || d < 130)) {
            spokenKey = key;
            if (now - lastSpoken > 1500) say(instruction(t, d));
        }
    }

    public static int[] nextTurn() {
        for (int[] t : TURNS) if (t[0] > nearest) return t;
        return null;
    }

    public static int distTo(int idx) {
        double s = 0;
        var mc = Minecraft.getInstance();
        if (mc.player != null && nearest < ROUTE.size())
            s += Math.hypot(ROUTE.get(nearest)[0] - mc.player.getX(), ROUTE.get(nearest)[1] - mc.player.getZ());
        for (int i = nearest; i < Math.min(idx, ROUTE.size() - 1); i++)
            s += Math.hypot(ROUTE.get(i + 1)[0] - ROUTE.get(i)[0], ROUTE.get(i + 1)[1] - ROUTE.get(i)[1]);
        return (int) s;
    }

    public static int remaining() {
        return ROUTE.isEmpty() ? 0 : distTo(ROUTE.size() - 1);
    }

    /** Vitesse moyenne : voiture 50 km/h, à pied 4,3 m/s (marche Minecraft). */
    public static double speed() {
        return car ? 13.9 : 4.3;
    }

    public static String instruction(int[] t, int d) {
        String dist = d < 15 ? "Maintenant, " : "Dans " + roundDist(d) + ", ";
        String name = turnName(t), on = name.isEmpty() ? "" : " sur " + name;
        return switch (t[1]) {
            case 2 -> d < 15 ? "Vous êtes arrivé" : dist + "vous arriverez à destination";
            case -1 -> dist + "tournez à gauche" + on;
            case 1 -> dist + "tournez à droite" + on;
            case 3 -> dist + "au rond-point, prenez la " + exit(t) + " sortie" + on;
            default -> dist + (name.isEmpty() ? "continuez tout droit" : "continuez sur " + name);
        };
    }

    private static String roundDist(int d) {
        if (d >= 1000) return String.format(Locale.FRANCE, "%.1f kilomètres", d / 1000.0);
        return (d >= 100 ? d / 50 * 50 : d / 10 * 10) + " mètres";
    }

    public static String distanceText(int d) {
        return d >= 1000 ? String.format(Locale.FRANCE, "%.1f km", d / 1000.0) : d + " m";
    }

    public static String durationText(int d) {
        int s = (int) (d / speed());
        if (s < 60) return "moins d'une minute";
        int m = (s + 30) / 60;
        return m < 60 ? m + " min" : m / 60 + " h " + String.format("%02d", m % 60);
    }

    /** Heure d'arrivée (heure réelle). */
    public static String eta() {
        var l = net.minecraft.client.Minecraft.getInstance().level;
        long now = l == null ? 0 : l.getDayTime();
        return com.minephone.client.gui.Ui.hm(now + (long) (remaining() / speed() * 20));
    }

    public static void say(String text) {
        if (!voice) return;
        lastSpoken = System.currentTimeMillis();
        // voix de Lumi (Piper), au volume « Médias » du téléphone ; la musique baisse pendant l'annonce
        Lumi.say(spoken(text), null);
    }

    /** « 330 m » → « 330 mètres », « 1,2 km » → « 1,2 kilomètres » : la voix lit les unités en entier. */
    static String spoken(String t) {
        t = t.replaceAll("([0-9]+(?:[.,][0-9]+)?) ?km/h", "$1 kilomètres heure");
        t = t.replaceAll("(^|[^0-9,.])1 ?km(?![a-z])", "$11 kilomètre").replaceAll("([0-9]+(?:[.,][0-9]+)?) ?km(?![a-z])", "$1 kilomètres");
        t = t.replaceAll("(^|[^0-9,.])1 ?m(?![a-zè])", "$11 mètre").replaceAll("([0-9]+) ?m(?![a-zè])", "$1 mètres");
        return t.replaceAll("([0-9])[.]([0-9])", "$1,$2");
    }
}
