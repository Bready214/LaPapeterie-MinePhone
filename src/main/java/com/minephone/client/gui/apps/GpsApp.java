package com.minephone.client.gui.apps;

import com.minephone.MinePhone;
import com.minephone.client.Gps;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** GPS : carte vue du dessus, destination par coordonnées, itinéraire, durée, distance, guidage vocal. */
public class GpsApp extends App {
    private static final int SIZE = 256;
    private static DynamicTexture tex;
    private static ResourceLocation texId;
    private static int centerX = Integer.MIN_VALUE, centerZ, row;
    private static String dim = "";

    private final TextField fx = new TextField("X"), fy = new TextField("Y"), fz = new TextField("Z"), fname = new TextField("Nom (facultatif)");
    private boolean search;
    private int zoom = 1;
    private String error = "";

    @Override
    public void open(String arg) {
        fx.maxLen = fz.maxLen = 9;
        fy.maxLen = 5;
        query.maxLen = 40;
        fname.maxLen = 30;
        fx.onEnter = v -> os.focused = fy;
        fy.onEnter = v -> os.focused = fz;
        fz.onEnter = v -> go();
        fname.onEnter = v -> go();
        search = !Gps.active;
    }

    @Override
    public boolean back() {
        if (search && Gps.active) {
            search = false;
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (search && !mode.equals("coords") && my > y + h - 200) {
            listScroll = Math.max(0, listScroll - (int) (d * 14));
            return true;
        }
        zoom = Math.max(1, Math.min(3, zoom + (d > 0 ? 1 : -1)));
        return true;
    }

    // ---------- carte ----------

    private static void ensureTex() {
        if (tex != null) return;
        tex = new DynamicTexture(SIZE, SIZE, true);
        texId = Minecraft.getInstance().getTextureManager().register(MinePhone.MODID + "_gps", tex);
    }

    /** Met à jour quelques lignes de la carte à chaque image (rafraîchissement complet ~ 1 s). */
    private static void updateMap() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureTex();
        int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
        String d = mc.level.dimension().location().toString();
        if (centerX == Integer.MIN_VALUE || Math.abs(px - centerX) > 48 || Math.abs(pz - centerZ) > 48 || !d.equals(dim)) {
            centerX = px;
            centerZ = pz;
            dim = d;
            row = 0;
            NativeImage img = tex.getPixels();
            if (img != null) img.fillRect(0, 0, SIZE, SIZE, 0xFF2A2420);
        }
        NativeImage img = tex.getPixels();
        if (img == null) return;
        var lv = mc.level;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int k = 0; k < 8; k++, row = (row + 1) % SIZE) {
            int z = centerZ - SIZE / 2 + row;
            int prevH = Integer.MIN_VALUE;
            for (int i = 0; i < SIZE; i++) {
                int x = centerX - SIZE / 2 + i;
                int argb;
                if (!lv.hasChunk(x >> 4, z >> 4)) argb = 0xFF2A2420;
                else {
                    int y = lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                    mp.set(x, y, z);
                    var st = lv.getBlockState(mp);
                    int col = st.getMapColor(lv, mp).col;
                    if (col == 0) col = 0x7F7F7F;
                    int hn = lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - 1);
                    float shade = y + 1 > hn ? 1.12f : y + 1 < hn ? 0.82f : 1f;
                    if (!st.getFluidState().isEmpty()) shade = 1f;
                    int r = Math.min(255, (int) (((col >> 16) & 255) * shade)), gg = Math.min(255, (int) (((col >> 8) & 255) * shade)),
                            b = Math.min(255, (int) ((col & 255) * shade));
                    argb = 0xFF000000 | r << 16 | gg << 8 | b;
                    prevH = y;
                }
                // NativeImage : ABGR
                int abgr = (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
                img.setPixelRGBA(i, row, abgr);
            }
            if (prevH == Integer.MIN_VALUE) continue;
        }
        tex.upload();
    }

    // ---------- rendu ----------

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        var mc = Minecraft.getInstance();
        g.fill(x, y, x + w, y + h, 0xFF1C1C1E);
        if (mc.player == null) return;
        updateMap();
        int top = y + TOP, mh = h - TOP;
        // Carte : nord en haut, centrée sur le joueur
        int ppb = zoom; // pixels écran par bloc
        double px = mc.player.getX(), pz = mc.player.getZ();
        os.pushClip(g, x, top, x + w, y + h);
        float u0 = (float) (px - centerX + SIZE / 2.0 - (w / 2.0) / ppb), v0 = (float) (pz - centerZ + SIZE / 2.0 - (mh / 2.0) / ppb);
        g.pose().pushPose();
        g.pose().translate(x, top, 0);
        g.pose().scale(ppb, ppb, 1);
        int vw = (int) Math.ceil(w / (double) ppb) + 1, vh = (int) Math.ceil(mh / (double) ppb) + 1;
        g.blit(texId, 0, 0, vw, vh, u0, v0, vw, vh, SIZE, SIZE);
        g.pose().popPose();
        // Rues tracées (outil Voirie) et leurs noms
        int cxs = x + w / 2, cys = top + mh / 2;
        drawRoads(g, x, top, w, mh, cxs, cys, px, pz, ppb);
        // Itinéraire
        if (Gps.active) {
            for (int i = Math.max(0, Gps.nearest); i < Gps.ROUTE.size(); i++) {
                int[] p = Gps.ROUTE.get(i);
                int sx = cxs + (int) ((p[0] + 0.5 - px) * ppb), sy = cys + (int) ((p[1] + 0.5 - pz) * ppb);
                if (sx < x - 4 || sx > x + w + 4 || sy < top - 4 || sy > y + h + 4) continue;
                int r = Math.max(2, ppb + 1);
                g.fill(sx - r, sy - r, sx + r, sy + r, 0xFF1A73E8);
            }
            int dx = cxs + (int) ((Gps.destX - px) * ppb), dz = cys + (int) ((Gps.destZ - pz) * ppb);
            dx = Math.max(x + 6, Math.min(x + w - 6, dx));
            dz = Math.max(top + 6, Math.min(y + h - 6, dz));
            Ui.circle(g, dx, dz - 4, 5, 0xFFEA4335);
            Ui.circle(g, dx, dz - 4, 2, 0xFFFFFFFF);
            g.fill(dx - 1, dz, dx + 1, dz + 4, 0xFFEA4335);
        }
        // Joueur : flèche orientée
        float yaw = mc.player.getYRot();
        g.pose().pushPose();
        g.pose().translate(cxs, cys, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(yaw + 180));
        Ui.circle(g, 0, 0, 6, 0xFFFFFFFF);
        Ui.circle(g, 0, 0, 5, 0xFF1A73E8);
        g.fill(-1, -9, 1, -5, 0xFF1A73E8);
        g.fill(-2, -7, 2, -5, 0xFF1A73E8);
        g.pose().popPose();
        os.popClip(g);
        // Boussole + zoom
        Ui.circle(g, x + w - 14, top + 14, 9, 0xE0FFFFFF);
        Ui.centered(g, "§lN", x + w - 14, top + 10, 0xFFEA4335);
        Ui.roundRect(g, x + w - 22, top + 28, 16, 30, 6, 0xE0FFFFFF);
        Ui.centered(g, "+", x + w - 14, top + 32, 0xFF333333);
        Ui.centered(g, "−", x + w - 14, top + 46, 0xFF333333);
        os.hit(x + w - 22, top + 28, 16, 15, () -> zoom = Math.min(3, zoom + 1));
        os.hit(x + w - 22, top + 43, 16, 15, () -> zoom = Math.max(1, zoom - 1));
        if (search || !Gps.active) renderSearch(g, top);
        else renderGuidance(g, top);
    }

    private String mode = "places"; // places, waypoints, coords
    private final TextField query = new TextField("Rechercher une adresse");
    private int listScroll;

    private void renderSearch(GuiGraphics g, int top) {
        var mc = Minecraft.getInstance();
        int cw = w - 16, cx = x + 8;
        int ch = Math.min(h - TOP - 50, 190);
        int cy = y + h - ch - 8;
        int card = Ui.dark() ? 0xF02C2C2E : 0xF8FFFFFF;
        Ui.roundRect(g, cx, cy, cw, ch, 12, card);
        int fg = Ui.dark() ? 0xFFFFFFFF : 0xFF111111, sub = 0xFF8E8E93, field = Ui.dark() ? 0xFF3A3A3C : 0xFFEFEFF4;
        Ui.text(g, "§lOù allez-vous ?", cx + 8, cy + 7, fg);
        if (Gps.active) {
            Ui.text(g, "✕", cx + cw - 14, cy + 6, sub);
            os.hit(cx + cw - 18, cy + 2, 16, 14, () -> search = false);
        }
        // Onglets
        String[][] tabs = {{"places", "Adresses"}, {"waypoints", "Balises"}, {"coords", "X Y Z"}};
        int tw = (cw - 16) / 3;
        Ui.roundRect(g, cx + 8, cy + 20, cw - 16, 14, 7, field);
        for (int i = 0; i < 3; i++) {
            boolean on = mode.equals(tabs[i][0]);
            if (on) Ui.roundRect(g, cx + 8 + i * tw, cy + 20, tw, 14, 7, 0xFF1A73E8);
            Ui.scaled(g, tabs[i][1], cx + 8 + i * tw + tw / 2f, cy + 24, 0.75f, on ? 0xFFFFFFFF : fg, true);
            String id = tabs[i][0];
            os.hit(cx + 8 + i * tw, cy + 20, tw, 14, () -> {
                mode = id;
                listScroll = 0;
                error = "";
                os.focused = id.equals("coords") ? fx : id.equals("places") ? query : null;
            });
        }
        int by = cy + ch - 40;
        // Mode et voix
        int px = cx + 8;
        px = pill(g, "Voiture", px, by, Gps.car, () -> Gps.car = true) + 4;
        px = pill(g, "À pied", px, by, !Gps.car, () -> Gps.car = false) + 4;
        String vl = Gps.voice ? "♪ Voix" : "✕ Muet";
        if (px + font.width(vl) + 10 <= cx + cw - 6) px = pill(g, vl, px, by, Gps.voice, () -> Gps.voice = !Gps.voice) + 4;
        String tl = "Sans péage";
        if (Gps.car && !com.minephone.client.Roads.WAYS.isEmpty()) {
            if (px + font.width(tl) + 10 > cx + cw - 6) px = pill(g, tl, cx + 8, by - 16, Gps.avoidTolls, () -> Gps.avoidTolls = !Gps.avoidTolls);
            else pill(g, tl, px, by, Gps.avoidTolls, () -> Gps.avoidTolls = !Gps.avoidTolls);
        }
        int ly = cy + 40, lh = by - 4 - ly;
        switch (mode) {
            case "coords" -> {
                int third = (cw - 24) / 3;
                fx.render(os, g, cx + 8, ly, third, 16, field);
                fy.render(os, g, cx + 12 + third, ly, third, 16, field);
                fz.render(os, g, cx + 16 + 2 * third, ly, third, 16, field);
                fname.render(os, g, cx + 8, ly + 20, cw - 16, 16, field);
                Ui.scaled(g, "Ma position : " + mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ(),
                        cx + 8, ly + 40, 0.65f, sub, false);
                if (!error.isEmpty()) Ui.scaled(g, error, cx + 8, ly + 49, 0.7f, Ui.RED, false);
                Ui.roundRect(g, cx + 8, cy + ch - 22, cw - 16, 16, 8, 0xFF1A73E8);
                Ui.centered(g, "§lItinéraire", cx + cw / 2, cy + ch - 18, 0xFFFFFFFF);
                os.hit(cx + 8, cy + ch - 22, cw - 16, 16, this::go);
            }
            case "waypoints" -> {
                var wps = com.minephone.client.XaeroBridge.waypoints();
                List<Object[]> items = new ArrayList<>(wps);
                renderList(g, cx, ly, cw, lh, items.size(), i -> {
                    Object[] o = items.get(i);
                    return new String[]{(String) o[0], o[1] + ", " + o[2] + ", " + o[3]};
                }, i -> {
                    Object[] o = items.get(i);
                    startTo((int) o[1], (int) o[2], (int) o[3], (String) o[0]);
                }, com.minephone.client.XaeroBridge.present() ? "Aucune balise dans Xaero's Minimap" : "Xaero's Minimap n'est pas installé");
            }
            default -> {
                query.render(os, g, cx + 8, ly, cw - 16, 16, field);
                String q = query.value.trim().toLowerCase();
                List<net.minecraft.nbt.CompoundTag> items = new ArrayList<>();
                String dim = mc.level == null ? "" : mc.level.dimension().location().toString();
                for (var pl : Gps.PLACES) {
                    if (!pl.getString("dim").isEmpty() && !pl.getString("dim").equals(dim)) continue;
                    if (q.isEmpty() || (pl.getString("name") + " " + pl.getString("cat")).toLowerCase().contains(q)) items.add(pl);
                }
                items.sort(java.util.Comparator.comparing(pl -> pl.getString("name").toLowerCase()));
                renderList(g, cx, ly + 20, cw, lh - 20, items.size(), i -> {
                    var pl = items.get(i);
                    int d = (int) Math.hypot(pl.getInt("x") - mc.player.getX(), pl.getInt("z") - mc.player.getZ());
                    return new String[]{pl.getString("name"), (pl.getString("cat").isEmpty() ? "" : pl.getString("cat") + " · ") + Gps.distanceText(d)};
                }, i -> {
                    var pl = items.get(i);
                    startTo(pl.getInt("x"), pl.getInt("y"), pl.getInt("z"), pl.getString("name"));
                }, Gps.PLACES.isEmpty() ? "Aucune adresse : configure-les sur l'ordinateur (Gestion GPS)" : "Aucun résultat");
            }
        }
    }

    /** Liste défilante de destinations (titre + sous-titre). */
    private void renderList(GuiGraphics g, int cx, int ly, int cw, int lh, int n, java.util.function.IntFunction<String[]> label,
                            java.util.function.IntConsumer pick, String empty) {
        int fg = Ui.dark() ? 0xFFFFFFFF : 0xFF111111;
        if (n == 0) {
            for (String l : Ui.wrap(font, empty, cw - 20)) {
                Ui.scaled(g, l, cx + 10, ly + 4, 0.7f, 0xFF8E8E93, false);
                ly += 8;
            }
            return;
        }
        os.pushClip(g, cx, ly, cx + cw, ly + lh);
        int ry = ly - listScroll;
        for (int i = 0; i < n; i++) {
            String[] l = label.apply(i);
            if (ry + 22 > ly && ry < ly + lh) {
                Ui.circle(g, cx + 16, ry + 10, 6, 0xFFE8F0FE);
                Ui.centered(g, "⚑", cx + 16, ry + 6, 0xFF1A73E8);
                g.drawString(font, Ui.clip(font, l[0], cw - 36), cx + 26, ry + 2, fg, false);
                Ui.scaled(g, Ui.clip(font, l[1], (int) ((cw - 36) / 0.65f)), cx + 26, ry + 12, 0.65f, 0xFF8E8E93, false);
                int k = i;
                os.hit(cx, Math.max(ry, ly), cw, Math.min(22, ly + lh - Math.max(ry, ly)), () -> pick.accept(k));
            }
            ry += 24;
        }
        os.popClip(g);
        listScroll = Math.max(0, Math.min(listScroll, n * 24 - lh));
    }

    private void startTo(int tx, int ty, int tz, String name) {
        error = "";
        Gps.start(tx, ty, tz, name);
        search = false;
        os.focused = null;
    }

    private int pill(GuiGraphics g, String label, int px, int py, boolean on, Runnable r) {
        int pw = font.width(label) + 10;
        Ui.roundRect(g, px, py, pw, 13, 6, on ? 0xFF1A73E8 : (Ui.dark() ? 0xFF3A3A3C : 0xFFE5E5EA));
        g.drawString(font, label, px + 5, py + 3, on ? 0xFFFFFFFF : (Ui.dark() ? 0xFFFFFFFF : 0xFF111111), false);
        os.hit(px, py, pw, 13, r);
        return px + pw;
    }

    /** Mini-carte du trajet en bas à gauche de l'écran de jeu (téléphone rangé). */
    /**
     * Dessine la carte du monde autour du joueur (nord en haut). Renvoie le facteur pixels/bloc utilisé ;
     * le centre de la zone correspond au point (cx, cz) du monde.
     */
    public static void drawMap(GuiGraphics g, int x, int y, int w, int h, int ppb, double cx, double cz) {
        updateMap();
        if (texId == null) return;
        float u0 = (float) (cx - centerX + SIZE / 2.0 - (w / 2.0) / ppb), v0 = (float) (cz - centerZ + SIZE / 2.0 - (h / 2.0) / ppb);
        g.fill(x, y, x + w, y + h, 0xFF2A2420);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ppb, ppb, 1);
        int vw = (int) Math.ceil(w / (double) ppb) + 1, vh = (int) Math.ceil(h / (double) ppb) + 1;
        g.blit(texId, 0, 0, vw, vh, u0, v0, vw, vh, SIZE, SIZE);
        g.pose().popPose();
    }

    public static void renderMini(GuiGraphics g, int x, int y, int s) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        updateMap();
        if (texId == null) return;
        Ui.roundRect(g, x - 3, y - 3, s + 6, s + 6, 8, 0xE0101012);
        g.enableScissor(x, y, x + s, y + s);
        double px = mc.player.getX(), pz = mc.player.getZ();
        float u0 = (float) (px - centerX + SIZE / 2.0 - s / 2.0), v0 = (float) (pz - centerZ + SIZE / 2.0 - s / 2.0);
        g.blit(texId, x, y, s, s, u0, v0, s, s, SIZE, SIZE);
        int cx = x + s / 2, cy = y + s / 2;
        for (int i = Math.max(0, Gps.nearest); i < Gps.ROUTE.size(); i++) {
            int[] p = Gps.ROUTE.get(i);
            int sx = cx + (int) (p[0] + 0.5 - px), sy = cy + (int) (p[1] + 0.5 - pz);
            if (sx < x - 2 || sx > x + s + 2 || sy < y - 2 || sy > y + s + 2) continue;
            g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFF1A73E8);
        }
        int dx = Math.max(x + 4, Math.min(x + s - 4, cx + (int) (Gps.destX - px))), dz = Math.max(y + 4, Math.min(y + s - 4, cy + (int) (Gps.destZ - pz)));
        Ui.circle(g, dx, dz, 3, 0xFFEA4335);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(mc.player.getYRot() + 180));
        Ui.circle(g, 0, 0, 4, 0xFFFFFFFF);
        Ui.circle(g, 0, 0, 3, 0xFF1A73E8);
        g.fill(-1, -7, 1, -3, 0xFF1A73E8);
        g.pose().popPose();
        g.disableScissor();
        g.drawString(mc.font, "N", x + s - 8, y + 2, 0xFFEA4335, true);
    }

    /** Voies du réseau dessinées sur la carte, avec le nom des rues (sans chevauchement). */
    private void drawRoads(GuiGraphics g, int x, int top, int w, int mh, int cxs, int cys, double px, double pz, int ppb) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || com.minephone.client.Roads.WAYS.isEmpty()) return;
        String dim = mc.level.dimension().location().toString();
        int r = ppb >= 2 ? 2 : 1;
        List<int[]> used = new ArrayList<>();
        List<Object[]> labels = new ArrayList<>();
        for (var wy : com.minephone.client.Roads.WAYS) {
            if (!wy.dim.equals(dim)) continue;
            int col = wy.kind.equals("tunnel") ? 0xC0B04DFF : (com.minephone.client.RoadOverlay.color(wy) & 0x00FFFFFF) | 0xE0000000;
            double bestLen = 0;
            int[] best = null;
            for (int i = 0; i + 1 < wy.n.length; i++) {
                int[] a = com.minephone.client.Roads.NODES.get(wy.n[i]), b = com.minephone.client.Roads.NODES.get(wy.n[i + 1]);
                if (a == null || b == null) continue;
                int ax = cxs + (int) ((a[0] + 0.5 - px) * ppb), ay = cys + (int) ((a[2] + 0.5 - pz) * ppb);
                int bx = cxs + (int) ((b[0] + 0.5 - px) * ppb), by = cys + (int) ((b[2] + 0.5 - pz) * ppb);
                if (Math.max(ax, bx) < x || Math.min(ax, bx) > x + w || Math.max(ay, by) < top || Math.min(ay, by) > top + mh) continue;
                double len = Math.hypot(bx - ax, by - ay);
                int steps = Math.max(1, (int) len);
                boolean dash = wy.kind.equals("tunnel");
                for (int s = 0; s <= steps; s++) {
                    if (dash && (s / 3) % 2 == 1) continue;
                    int sx = ax + (bx - ax) * s / steps, sy = ay + (by - ay) * s / steps;
                    g.fill(sx - r, sy - r, sx + r, sy + r, col);
                }
                int mxp = (ax + bx) / 2, myp = (ay + by) / 2;
                if (len > bestLen && mxp > x + 10 && mxp < x + w - 10 && myp > top + 6 && myp < top + mh - 6) {
                    bestLen = len;
                    best = new int[]{mxp, myp};
                }
            }
            if (best != null && !wy.name.isBlank() && bestLen > 20) labels.add(new Object[]{wy.name, best});
        }
        float sc = 0.55f;
        for (Object[] l : labels) {
            String name = (String) l[0];
            int[] p = (int[]) l[1];
            int tw = (int) (font.width(name) * sc), th = 6;
            int lx = p[0] - tw / 2, ly = p[1] - th / 2;
            boolean clash = false;
            for (int[] u : used) if (lx < u[2] && lx + tw > u[0] && ly < u[3] && ly + th > u[1]) clash = true;
            if (clash) continue;
            used.add(new int[]{lx - 2, ly - 1, lx + tw + 2, ly + th + 1});
            g.fill(lx - 2, ly - 1, lx + tw + 2, ly + th + 1, 0xB0000000);
            Ui.scaled(g, name, lx, ly, sc, 0xFFFFFFFF, false);
        }
    }

    private void go() {
        try {
            int tx = Integer.parseInt(fx.value.trim()), tz = Integer.parseInt(fz.value.trim());
            var pl = Minecraft.getInstance().player;
            int ty = fy.value.isBlank() ? (pl == null ? 64 : pl.getBlockY()) : Integer.parseInt(fy.value.trim());
            startTo(tx, ty, tz, fname.value.trim());
        } catch (NumberFormatException e) {
            error = "Saisis des coordonnées X, Y et Z valides";
        }
    }

    private void renderGuidance(GuiGraphics g, int top) {
        // Bandeau vert de la prochaine manœuvre
        int[] t = Gps.nextTurn();
        Ui.roundRect(g, x + 6, top + 4, w - 36, 40, 10, 0xFF0F7B4F);
        if (t != null) {
            int d = Gps.distTo(t[0]);
            String arrow = switch (t[1]) {
                case -1 -> "↰";
                case 1 -> "↱";
                case 2 -> "⚑";
                default -> "↑";
            };
            Ui.scaled(g, arrow, x + 22, top + 12, 2.2f, 0xFFFFFFFF, true);
            Ui.scaled(g, "§l" + Gps.distanceText(d), x + 38, top + 9, 1.2f, 0xFFFFFFFF, false);
            String tn = Gps.turnName(t), on = tn.isEmpty() ? "" : " · " + tn;
            String txt = switch (t[1]) {
                case -1 -> "Tournez à gauche" + on;
                case 1 -> "Tournez à droite" + on;
                case 2 -> Gps.destName;
                default -> tn.isEmpty() ? "Continuez" : "Continuez sur " + tn;
            };
            Ui.scaled(g, Ui.clip(font, txt, (int) ((w - 80) / 0.75f)), x + 38, top + 26, 0.75f, 0xFFD8F5E6, false);
        }
        // Carte du bas : durée, distance, arrivée
        int ch = 62, cy = y + h - ch - 16;
        Ui.roundRect(g, x + 6, cy, w - 12, ch, 12, Ui.dark() ? 0xF02C2C2E : 0xF8FFFFFF);
        int rem = Gps.remaining();
        int fg = Ui.dark() ? 0xFFFFFFFF : 0xFF111111;
        Ui.scaled(g, "§l" + Gps.durationText(rem), x + 14, cy + 7, 1.2f, 0xFF0F7B4F, false);
        Ui.scaled(g, Gps.distanceText(rem) + " · arrivée " + Gps.eta(), x + 14, cy + 22, 0.7f, fg, false);
        var cur = Gps.currentWay();
        String info = cur == null ? (Gps.car ? "Voiture" : "À pied") + (com.minephone.client.XaeroBridge.present() ? " · point ajouté sur Xaero" : "")
                : (cur.kind.equals("pont") ? "Pont · " : cur.kind.equals("tunnel") ? "Tunnel · " : "") + cur.label()
                + (Gps.car ? " · " + cur.speed + " km/h" : "");
        if (Gps.toll > 0 && Gps.car) info += " · péage " + Gps.toll + " €";
        Ui.scaled(g, Ui.clip(font, info, (int) ((w - 100) / 0.6f)), x + 14, cy + 32, 0.6f, 0xFF8E8E93, false);
        // Boutons : voix, modifier, arrêter
        int bx = x + w - 74, by = cy + 28;
        Ui.circle(g, bx - 14, by + 22, 9, Ui.dark() ? 0xFF3A3A3C : 0xFFE5E5EA);
        Ui.centered(g, "⇪", bx - 14, by + 18, fg);
        os.hit(bx - 23, by + 13, 18, 18, () -> share = true);
        Ui.circle(g, bx + 8, by + 22, 9, Ui.dark() ? 0xFF3A3A3C : 0xFFE5E5EA);
        Ui.centered(g, Gps.voice ? "♪" : "✕", bx + 8, by + 18, fg);
        os.hit(bx - 1, by + 13, 18, 18, () -> Gps.voice = !Gps.voice);
        Ui.circle(g, bx + 30, by + 22, 9, Ui.dark() ? 0xFF3A3A3C : 0xFFE5E5EA);
        Ui.centered(g, "⌕", bx + 30, by + 18, fg);
        os.hit(bx + 21, by + 13, 18, 18, () -> search = true);
        Ui.roundRect(g, bx + 42, by + 14, 26, 16, 8, 0xFFEA4335);
        Ui.centered(g, "Fin", bx + 55, by + 18, 0xFFFFFFFF);
        os.hit(bx + 42, by + 14, 26, 16, () -> {
            Gps.stop();
            search = true;
        });
        if (share) renderShare(g);
    }

    private boolean share;

    /** Feuille de partage : envoie la destination dans une messagerie (texte prérempli). */
    private void renderShare(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0x88000000);
        os.hit(x, y, w, h, () -> share = false);
        int sh = 104, sy = y + h - sh - 6;
        int fg = Ui.dark() ? 0xFFFFFFFF : 0xFF111111;
        Ui.roundRect(g, x + 6, sy, w - 12, sh, 12, Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF);
        Ui.text(g, "§lPartager la destination", x + 14, sy + 8, fg);
        Ui.scaled(g, Ui.clip(font, Gps.destName + " · " + Gps.destX + " " + Gps.destY + " " + Gps.destZ, (int) ((w - 30) / 0.7f)),
                x + 14, sy + 20, 0.7f, 0xFF8E8E93, false);
        String[][] apps = {{"messages", "Messages", "FF34C759"}, {"minechats", "MineChats", "FFFFC400"}, {"minegram", "MineGram", "FFE1306C"}};
        for (int i = 0; i < 3; i++) {
            int ry = sy + 32 + i * 22;
            Ui.roundRect(g, x + 12, ry, w - 24, 19, 8, Ui.dark() ? 0xFF3A3A3C : 0xFFF2F2F7);
            Ui.circle(g, x + 22, ry + 9, 5, (int) Long.parseLong(apps[i][2], 16));
            g.drawString(font, apps[i][1], x + 32, ry + 5, fg, false);
            String id = apps[i][0];
            os.hit(x + 12, ry, w - 24, 19, () -> {
                share = false;
                com.minephone.client.GpsShare.pending = com.minephone.client.GpsShare.text(Gps.destName, Gps.destX, Gps.destY, Gps.destZ);
                os.launch(id, "");
            });
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
