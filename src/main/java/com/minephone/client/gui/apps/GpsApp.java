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
    /** Carte de l'appli et mini-carte de guidage, alimentées par Xaero's World Map si présent (scan local en secours). */
    private static final MapTex APP = new MapTex(1024, true, "_gps_app"), MINI = new MapTex(256, true, "_gps");
    private static final float[] ZOOMS = {0.125f, 0.25f, 0.375f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f, 4f};

    private final TextField fx = new TextField("X"), fy = new TextField("Y"), fz = new TextField("Z"), fname = new TextField("Nom (facultatif)");
    private boolean search;
    private int zi = 5;

    private float zoom() {
        return ZOOMS[zi];
    }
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
        if ((search || !Gps.active) && !collapsed && !mode.equals("coords") && my > sheetTop) {
            listScroll = Math.max(0, listScroll - (int) (d * 14));
            return true;
        }
        if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
            heading = false;
            mapRotFree = ((mapRotFree + (d > 0 ? 15 : -15)) % 360 + 360) % 360;
            if (mapRotFree > 180) mapRotFree -= 360;
            return true;
        }
        // Zoom à la molette en gardant sous la souris le même point du monde
        float before = zoom();
        zi = Math.max(0, Math.min(ZOOMS.length - 1, zi + (d > 0 ? 1 : -1)));
        float after = zoom();
        if (!follow && before != after) {
            double[] l = unrotate(mx - (x + w / 2.0), my - (y + TOP + (h - TOP) / 2.0));
            double ox = l[0], oz = l[1];
            viewX += ox / before - ox / after;
            viewZ += oz / before - oz / after;
        }
        return true;
    }

    // ---------- carte ----------

    /** Texture de carte vue du dessus, centrée sur un point et remplie quelques lignes par image. */
    private static final class MapTex {
        final int size;
        final boolean xaero;
        final String name;
        DynamicTexture tex;
        ResourceLocation texId;
        int centerX = Integer.MIN_VALUE, centerZ, row;
        String dim = "";

        MapTex(int size, boolean xaero, String name) {
            this.size = size;
            this.xaero = xaero;
            this.name = name;
        }

        void update(int px, int pz) {
            var mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            if (tex == null) {
                tex = new DynamicTexture(size, size, true);
                texId = mc.getTextureManager().register(MinePhone.MODID + name, tex);
            }
            String d = mc.level.dimension().location().toString();
            int lim = size / 5;
            NativeImage img = tex.getPixels();
            if (img == null) return;
            if (centerX == Integer.MIN_VALUE || Math.abs(px - centerX) > lim || Math.abs(pz - centerZ) > lim || !d.equals(dim)) {
                centerX = px;
                centerZ = pz;
                dim = d;
                row = 0;
                img.fillRect(0, 0, size, size, 0xFF2A2420);
            }
            // Xaero présent : sa carte est dessinée telle quelle, rien à recalculer ici
            if (xaero && com.minephone.client.XaeroMap.available()) return;
            var lv = mc.level;
            BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
            int rows = xaero ? 16 : 8;
            for (int k = 0; k < rows; k++, row = (row + 1) % size) {
                int z = centerZ - size / 2 + row;
                for (int i = 0; i < size; i++) {
                    int x = centerX - size / 2 + i;
                    int argb = 0;
                    if (argb == 0) {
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
                        }
                    }
                    // NativeImage : ABGR
                    img.setPixelRGBA(i, row, (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16));
                }
            }
            tex.upload();
        }

        /** Dessine la zone (x, y, w, h) centrée sur le point (cx, cz) du monde, à ppb pixels par bloc. */
        void blit(GuiGraphics g, int x, int y, int w, int h, float ppb, double cx, double cz) {
            if (xaero && com.minephone.client.XaeroMap.available()) {
                g.fill(x, y, x + w, y + h, 0xFF2A2420);
                if (com.minephone.client.XaeroMap.draw(g, x, y, w, h, ppb, cx, cz)) return;
            }
            if (texId == null) return;
            float u0 = (float) (cx - centerX + size / 2.0 - (w / 2.0) / ppb), v0 = (float) (cz - centerZ + size / 2.0 - (h / 2.0) / ppb);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(ppb, ppb, 1);
            int vw = (int) Math.ceil(w / ppb) + 1, vh = (int) Math.ceil(h / ppb) + 1;
            g.blit(texId, 0, 0, vw, vh, u0, v0, vw, vh, size, size);
            g.pose().popPose();
        }
    }

    // ---------- rendu ----------

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        var mc = Minecraft.getInstance();
        g.fill(x, y, x + w, y + h, 0xFF1C1C1E);
        if (mc.player == null) return;
        if (follow) {
            viewX = mc.player.getX();
            viewZ = mc.player.getZ();
        }
        APP.update((int) Math.floor(viewX), (int) Math.floor(viewZ));
        int top = y + TOP, mh = h - TOP;
        // Carte : nord en haut, centrée sur le joueur (ou sur l'endroit choisi en faisant glisser)
        float ppb = zoom(); // pixels écran par bloc
        double px = viewX, pz = viewZ;
        int cxs = x + w / 2, cys = top + mh / 2;
        float rot = mapRot();
        int D = (int) Math.ceil(Math.hypot(w, mh)) + 4, bx0 = cxs - D / 2, by0 = cys - D / 2;
        os.pushClip(g, x, top, x + w, y + h);
        // Carte tournée autour de son centre (boussole) : tout ce qui suit est dessiné dans ce repère
        g.pose().pushPose();
        g.pose().translate(cxs, cys, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rot));
        g.pose().translate(-cxs, -cys, 0);
        APP.blit(g, bx0, by0, D, D, ppb, px, pz);
        // Appui sur la carte (priorité la plus basse : les boutons déclarés après passent devant)
        final float fppb = ppb;
        os.hit(x, top, w, mh, () -> {
            mapPress = true;
            moved = 0;
            pressPpb = fppb;
        });
        // Noms des rues (sans tracé)
        drawRoads(g, bx0, by0, D, D, cxs, cys, px, pz, ppb);
        // Itinéraire
        if (Gps.active) {
            for (int i = Math.max(0, Gps.nearest); i < Gps.ROUTE.size(); i++) {
                int[] p = Gps.ROUTE.get(i);
                int sx = cxs + (int) ((p[0] + 0.5 - px) * ppb), sy = cys + (int) ((p[1] + 0.5 - pz) * ppb);
                if (Math.abs(sx - cxs) > D / 2 + 4 || Math.abs(sy - cys) > D / 2 + 4) continue;
                int r = Math.max(2, (int) ppb + 1);
                g.fill(sx - r, sy - r, sx + r, sy + r, 0xFF1A73E8);
            }
            int dx = cxs + (int) ((Gps.destX - px) * ppb), dz = cys + (int) ((Gps.destZ - pz) * ppb);
            if (rot == 0) {
                dx = Math.max(x + 6, Math.min(x + w - 6, dx));
                dz = Math.max(top + 6, Math.min(y + h - 6, dz));
            }
            Ui.circle(g, dx, dz - 4, 5, 0xFFEA4335);
            Ui.circle(g, dx, dz - 4, 2, 0xFFFFFFFF);
            g.fill(dx - 1, dz, dx + 1, dz + 4, 0xFFEA4335);
        }
        // Point choisi en touchant la carte
        if (pin) {
            int qx = cxs + (int) ((pinX + 0.5 - px) * ppb), qz = cys + (int) ((pinZ + 0.5 - pz) * ppb);
            Ui.circle(g, qx, qz - 6, 6, 0xFFFFFFFF);
            Ui.circle(g, qx, qz - 6, 5, 0xFFFF3B30);
            Ui.circle(g, qx, qz - 6, 2, 0xFFFFFFFF);
            g.fill(qx - 1, qz - 1, qx + 1, qz + 3, 0xFFFF3B30);
        }
        // Joueur : flèche orientée
        float yaw = mc.player.getYRot();
        int ax = cxs + (int) ((mc.player.getX() - px) * ppb), az = cys + (int) ((mc.player.getZ() - pz) * ppb);
        g.pose().pushPose();
        g.pose().translate(ax, az, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(yaw + 180));
        Ui.circle(g, 0, 0, 6, 0xFFFFFFFF);
        Ui.circle(g, 0, 0, 5, 0xFF1A73E8);
        g.fill(-1, -9, 1, -5, 0xFF1A73E8);
        g.fill(-2, -7, 2, -5, 0xFF1A73E8);
        g.pose().popPose();
        g.pose().popPose();
        os.popClip(g);
        // Boutons de carte (façon Plans) : boussole et zoom dans une colonne blanche
        int bxc = x + w - 24, byc = top + 6;
        int ctl = Ui.dark() ? 0xF02C2C2E : 0xF5FFFFFF, sepc = Ui.dark() ? 0xFF48484A : 0xFFD1D1D6, ink = Ui.dark() ? 0xFFFFFFFF : 0xFF007AFF;
        Ui.roundRect(g, bxc, byc, 18, 54, 6, ctl);
        // Boussole : aiguille tournée comme la carte (rouge = nord) ; la toucher remet le nord en haut.
        // Clic droit glissé sur la carte = rotation, clic gauche glissé = déplacement.
        g.pose().pushPose();
        g.pose().translate(bxc + 9, byc + 9, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rot));
        for (int i = 0; i < 6; i++) g.fill(-(3 - i / 2), -7 + i, 3 - i / 2, -6 + i, 0xFFFF3B30);
        for (int i = 0; i < 6; i++) g.fill(-(3 - i / 2), 6 - i, 3 - i / 2, 7 - i, Ui.dark() ? 0xFF8E8E93 : 0xFFAEAEB2);
        g.pose().popPose();
        if (rot == 0) Ui.scaled(g, "§lN", bxc + 9, byc + 6, 0.5f, 0xFFFFFFFF, true);
        os.hit(bxc, byc, 18, 18, () -> mapRotFree = 0);
        g.fill(bxc + 3, byc + 18, bxc + 15, byc + 19, sepc);
        Ui.centered(g, "+", bxc + 9, byc + 23, ink);
        g.fill(bxc + 3, byc + 36, bxc + 15, byc + 37, sepc);
        Ui.centered(g, "−", bxc + 9, byc + 41, ink);
        os.hit(bxc, byc + 18, 18, 18, () -> zi = Math.min(ZOOMS.length - 1, zi + 1));
        os.hit(bxc, byc + 36, 18, 18, () -> zi = Math.max(0, zi - 1));
        // Recentrer sur ma position
        Ui.roundRect(g, bxc, byc + 58, 18, 18, 6, ctl);
        Ui.centered(g, "⌖", bxc + 9, byc + 63, follow ? 0xFF007AFF : ink);
        os.hit(bxc, byc + 58, 18, 18, () -> follow = true);
        sheetTop = y + h;
        if (search || !Gps.active) renderSearch(g, top);
        else renderGuidance(g, top);
        if (pin) renderPin(g);
        if (share) renderShare(g);
    }

    /** Rotation de la carte : libre (Maj + molette) ou mode boussole (suit le regard du joueur). */
    private static float mapRotFree;
    private static boolean heading;

    private static float mapRot() {
        var p = Minecraft.getInstance().player;
        return mapRotFree;
    }

    /** Décalage écran → décalage dans le repère (non tourné) de la carte. */
    private static double[] unrotate(double ox, double oy) {
        double a = Math.toRadians(mapRot()), c = Math.cos(a), sn = Math.sin(a);
        return new double[]{ox * c + oy * sn, -ox * sn + oy * c};
    }

    /** Point posé en touchant la carte. */
    private static boolean pin;
    private static int pinX, pinZ, pinY = Integer.MIN_VALUE;
    private static String pinName = "";

    /** Sélectionne un lieu (carte d'info avec S'y rendre / favori / partage) et centre la carte dessus. */
    private void select(String name, int px, int py, int pz) {
        pin = true;
        pinX = px;
        pinY = py;
        pinZ = pz;
        pinName = name;
        follow = false;
        viewX = px + 0.5;
        viewZ = pz + 0.5;
        collapsed = true;
        os.focused = null;
    }
    private boolean mapPress, collapsed;
    private double moved;
    private float pressPpb = 1;

    @Override
    public void release(double mx, double my) {
        if (mapPress && moved < 3 && my < sheetTop - 2 && my > y + TOP && (search || !Gps.active) && !collapsed) {
            // Volet ouvert : toucher la carte le replie (le point ne se pose qu'en carte plein écran)
            collapsed = true;
            os.focused = null;
        } else if (mapPress && moved < 3 && my < sheetTop - 2 && my > y + TOP) {
            float ppb = zoom();
            int top = y + TOP, mh = h - TOP;
            double[] l = unrotate(mx - (x + w / 2.0), my - (top + mh / 2.0));
            pinX = (int) Math.floor(viewX + l[0] / ppb);
            pinZ = (int) Math.floor(viewZ + l[1] / ppb);
            pinY = Integer.MIN_VALUE;
            pinName = "Point sur la carte";
            // Une adresse (ou un lieu) à moins de 5 blocs : on affiche son nom à la place
            var lvl = Minecraft.getInstance().level;
            String dm = lvl == null ? "" : lvl.dimension().location().toString();
            double bestD = 5;
            for (var pl : Gps.PLACES) {
                if (!pl.getString("dim").equals(dm)) continue;
                double dd = Math.hypot(pl.getInt("x") - pinX, pl.getInt("z") - pinZ);
                if (dd < bestD) {
                    bestD = dd;
                    pinX = pl.getInt("x");
                    pinZ = pl.getInt("z");
                    pinY = pl.getInt("y");
                    String where = com.minephone.client.Roads.addressPlace(pl);
                    pinName = pl.getString("name") + (where.isEmpty() ? "" : ", " + where);
                }
            }
            pin = true;
        }
        mapPress = false;
    }

    /** Carte flottante au-dessus du volet : lieu choisi, S'y rendre, favori, partage. */
    private void renderPin(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        int cx = x + 8, cw = w - 16;
        // Adresse complète sur plusieurs lignes : la carte grandit au lieu de faire défiler le texte
        java.util.List<String> lines = Ui.wrap(font, "§l" + pinName, (int) ((cw - 26) / 0.75f));
        if (lines.size() > 4) lines = lines.subList(0, 4);
        int nameH = lines.size() * 9;
        int ch = nameH + 32, cy = sheetTop - ch - 6;
        os.hit(cx, cy, cw, ch, () -> {});
        Ui.roundRect(g, cx, cy, cw, ch, 10, sheetBg());
        double d = Math.hypot(pinX + 0.5 - mc.player.getX(), pinZ + 0.5 - mc.player.getZ());
        int bw = 50, right = cx + cw - 8;
        int ly = cy + 5;
        for (String l : lines) {
            Ui.scaled(g, l.startsWith("§l") ? l : "§l" + l, cx + 8, ly, 0.75f, ink(), false);
            ly += 9;
        }
        int ry = cy + 5 + nameH; // ligne des boutons
        Ui.scaled(g, pinX + ", " + pinZ + " · " + (d >= 1000 ? String.format("%.1f km", d / 1000) : (int) d + " m"), cx + 8, ry + 9, 0.65f, 0xFF8E8E93, false);
        int ty = pinY != Integer.MIN_VALUE ? pinY : mc.level.hasChunk(pinX >> 4, pinZ >> 4)
                ? mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pinX, pinZ) : mc.player.getBlockY();
        // ✕
        Ui.centered(g, "✕", right - 2, cy + 3, 0xFF8E8E93);
        os.hit(right - 8, cy + 1, 12, 11, () -> pin = false);
        // S'y rendre
        int gx = right - bw;
        Ui.roundRect(g, gx, ry + 5, bw, 15, 7, BLUE);
        Ui.scaled(g, "§lS'y rendre", gx + bw / 2f, ry + 9, 0.65f, 0xFFFFFFFF, true);
        os.hit(gx, ry + 5, bw, 15, () -> {
            pin = false;
            startTo(pinX, ty, pinZ, pinName.equals("Point sur la carte") ? "Point " + pinX + ", " + pinZ : pinName);
        });
        int round = Ui.dark() ? 0xFF3A3A3C : 0xFFE9E9EE;
        // Favori
        boolean fav = com.minephone.client.GpsFavs.is(pinX, pinZ);
        int fx0 = gx - 11;
        Ui.circle(g, fx0, ry + 12, 7, round);
        Ui.centered(g, fav ? "★" : "☆", fx0, ry + 8, fav ? 0xFFFFCC00 : ink());
        os.hit(fx0 - 7, ry + 5, 14, 15, () -> com.minephone.client.GpsFavs.toggle(pinName.equals("Point sur la carte") ? "Point " + pinX + ", " + pinZ : pinName, pinX, ty, pinZ, Gps.car));
        // Partager
        int sx0 = fx0 - 17;
        Ui.circle(g, sx0, ry + 12, 7, round);
        Ui.centered(g, "⇪", sx0, ry + 8, ink());
        os.hit(sx0 - 7, ry + 5, 14, 15, () -> openShare(pinName, pinX, ty, pinZ));
    }

    private String shareName = "";
    private int shareX, shareY, shareZ;

    private void openShare(String name, int sx, int sy, int sz) {
        shareName = name;
        shareX = sx;
        shareY = sy;
        shareZ = sz;
        share = true;
    }

    /** Centre de la carte affichée ; suit le joueur tant qu'on n'a pas fait glisser la carte. */
    private static double viewX, viewZ;
    private static boolean follow = true;
    private int sheetTop;

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        if (my < y + TOP || my > sheetTop - 2) return false;
        if (com.minephone.client.gui.PhoneScreen.dragButton == 1) {
            // Clic droit : on tourne la carte autour de son centre comme une feuille
            double cx = x + w / 2.0, cy = y + TOP + (h - TOP) / 2.0;
            double a0 = Math.atan2(my - dy - cy, mx - dx - cx), a1 = Math.atan2(my - cy, mx - cx);
            mapRotFree = (float) (((mapRotFree + Math.toDegrees(a1 - a0)) % 360 + 540) % 360 - 180);
            moved += 10;
            return true;
        }
        follow = false;
        moved += Math.abs(dx) + Math.abs(dy);
        double[] l = unrotate(dx, dy);
        viewX -= l[0] / zoom();
        viewZ -= l[1] / zoom();
        return true;
    }

    private String mode = "places"; // places, waypoints, coords
    private final TextField query = new TextField("Rechercher un lieu, une rue…");
    private int listScroll;

    private static final int BLUE = 0xFF007AFF, RED = 0xFFFF3B30;

    private static int sheetBg() {
        return Ui.dark() ? 0xF61C1C1E : 0xF8FFFFFF;
    }

    private static int fieldBg() {
        return Ui.dark() ? 0xFF2C2C2E : 0xFFE9E9EE;
    }

    private static int ink() {
        return Ui.dark() ? 0xFFFFFFFF : 0xFF111111;
    }

    /** Volet du bas aux coins arrondis, avec sa poignée. */
    private void sheet(GuiGraphics g, int sy) {
        Ui.roundRect(g, x, sy, w, y + h - sy, 14, sheetBg());
        Ui.roundRect(g, x + w / 2 - 16, sy + 5, 32, 4, 2, Ui.dark() ? 0xFF545458 : 0xFFC7C7CC);
    }

    /** Destination de la liste : titre, sous-titre, pastille (couleur, symbole) et coordonnées. */
    private record Dest(String title, String sub, int color, String glyph, int tx, int ty, int tz, double dist) {}

    private List<Dest> destinations(String q) {
        var mc = Minecraft.getInstance();
        String dim = mc.level == null ? "" : mc.level.dimension().location().toString();
        double px = mc.player.getX(), pz = mc.player.getZ();
        List<Dest> out = new ArrayList<>();
        for (var pl : Gps.PLACES) {
            if (!pl.getString("dim").isEmpty() && !pl.getString("dim").equals(dim)) continue;
            String title = com.minephone.client.Roads.address(pl);
            String what = pl.contains("way") ? (pl.getString("label").isEmpty() ? "Adresse" : pl.getString("label")) : pl.getString("cat");
            String where = com.minephone.client.Roads.addressPlace(pl);
            double d = Math.hypot(pl.getInt("x") - px, pl.getInt("z") - pz);
            String sub = join(what, where, Gps.distanceText((int) d));
            boolean shop = pl.contains("way") && !pl.getString("label").isEmpty();
            out.add(new Dest(title, sub, shop ? 0xFFFF9500 : RED, shop ? "★" : "⚑", pl.getInt("x"), pl.getInt("y"), pl.getInt("z"), d));
        }
        java.util.Map<String, Dest> streets = new java.util.HashMap<>();
        for (var wy : com.minephone.client.Roads.WAYS) {
            if (!wy.dim.equals(dim) || wy.roundabout() && wy.name.isBlank()) continue;
            int[] m = com.minephone.client.Roads.middle(wy);
            if (m == null) continue;
            double d = Math.hypot(m[0] - px, m[2] - pz);
            String key = wy.name.isBlank() ? "#" + wy.id : wy.name + "|" + com.minephone.client.Roads.place(wy);
            if (streets.containsKey(key) && streets.get(key).dist() <= d) continue;
            String kind = Character.toUpperCase(wy.type.charAt(0)) + wy.type.substring(1)
                    + (wy.kind.isEmpty() ? "" : " · " + wy.kind) + (wy.toll > 0 ? " · péage" : "");
            streets.put(key, new Dest(wy.label(), join(kind, com.minephone.client.Roads.place(wy), Gps.distanceText((int) d)),
                    0xFF8E8E93, "≡", m[0], m[1] + 1, m[2], d));
        }
        out.addAll(streets.values());
        if (!q.isEmpty()) out.removeIf(dd -> !(dd.title + " " + dd.sub).toLowerCase().contains(q));
        out.sort(java.util.Comparator.comparing((Dest dd) -> q.isEmpty() || !dd.title.toLowerCase().startsWith(q))
                .thenComparingDouble(Dest::dist));
        return out;
    }

    private static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (p != null && !p.isBlank()) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    private void renderSearch(GuiGraphics g, int top) {
        var mc = Minecraft.getInstance();
        int ch = collapsed ? 40 : Math.min(h - TOP - 46, 200);
        int cy = y + h - ch;
        sheetTop = cy;
        sheet(g, cy);
        // Poignée : replier / déplier le volet pour voir la carte
        os.hit(x + w / 2 - 30, cy, 60, 11, () -> {
            collapsed = !collapsed;
            os.focused = null;
        });
        if (collapsed) {
            int fcol = fieldBg();
            Ui.roundRect(g, x + 10, cy + 13, w - 20, 17, 8, fcol);
            Ui.text(g, "⌕", x + 15, cy + 17, 0xFF8E8E93);
            Ui.scaled(g, "Rechercher un lieu, une rue…", x + 26, cy + 18, 0.75f, 0xFF8E8E93, false);
            os.hit(x + 10, cy + 13, w - 20, 17, () -> {
                collapsed = false;
                mode = "places";
                os.focused = query;
            });
            return;
        }
        int fg = ink(), sub = 0xFF8E8E93, field = fieldBg();
        int cx = x + 10, cw = w - 20;
        if (Gps.active) {
            Ui.circle(g, x + w - 16, cy + 18, 7, field);
            Ui.centered(g, "✕", x + w - 16, cy + 14, sub);
            os.hit(x + w - 24, cy + 10, 16, 16, () -> search = false);
            cw -= 18;
        }
        // Champ de recherche arrondi avec loupe
        Ui.roundRect(g, cx, cy + 12, cw, 17, 8, field);
        Ui.text(g, "⌕", cx + 5, cy + 16, sub);
        query.render(os, g, cx + 15, cy + 13, cw - 19, 15, field);
        if (!mode.equals("places") && query.value.isEmpty()) {
            os.hit(cx, cy + 12, cw, 17, () -> {
                mode = "places";
                os.focused = query;
            });
        }
        // Contrôle segmenté
        String[][] tabs = {{"places", "Lieux"}, {"favs", "Favoris"}, {"waypoints", "Balises"}, {"coords", "X Y Z"}};
        int sw = w - 20, tw = (sw - 4) / 4, ty = cy + 34;
        Ui.roundRect(g, x + 10, ty, sw, 14, 6, field);
        for (int i = 0; i < tabs.length; i++) {
            boolean on = mode.equals(tabs[i][0]);
            if (on) Ui.roundRect(g, x + 12 + i * tw, ty + 2, tw, 10, 5, Ui.dark() ? 0xFF636366 : 0xFFFFFFFF);
            Ui.scaled(g, tabs[i][1], x + 12 + i * tw + tw / 2f, ty + 3.5f, 0.7f, fg, true);
            String id = tabs[i][0];
            os.hit(x + 12 + i * tw, ty, tw, 14, () -> {
                mode = id;
                listScroll = 0;
                error = "";
                os.focused = id.equals("coords") ? fx : id.equals("places") ? query : null;
            });
        }
        // Moyens de transport (bas du volet)
        int by = y + h - 22;
        int half = (w - 24) / 2;
        Ui.roundRect(g, x + 10, by, w - 20, 15, 7, field);
        Ui.roundRect(g, x + 12 + (Gps.car ? 0 : half), by + 2, half, 11, 5, Ui.dark() ? 0xFF636366 : 0xFFFFFFFF);
        Ui.scaled(g, "Voiture", x + 12 + half / 2f, by + 4, 0.75f, fg, true);
        Ui.scaled(g, "À pied", x + 12 + half + half / 2f, by + 4, 0.75f, fg, true);
        os.hit(x + 10, by, half + 2, 15, () -> Gps.car = true);
        os.hit(x + 12 + half, by, half, 15, () -> Gps.car = false);
        int py = by - 16, px = x + 10;
        px = pill(g, Gps.voice ? "♪ Voix" : "✕ Muet", px, py, Gps.voice, () -> Gps.voice = !Gps.voice) + 4;
        if (Gps.car && !com.minephone.client.Roads.WAYS.isEmpty()) pill(g, "Sans péage", px, py, Gps.avoidTolls, () -> Gps.avoidTolls = !Gps.avoidTolls);
        int ly = cy + 52, lh = py - 3 - ly;
        switch (mode) {
            case "coords" -> {
                int third = (w - 28) / 3;
                fx.render(os, g, x + 10, ly, third, 16, field);
                fy.render(os, g, x + 14 + third, ly, third, 16, field);
                fz.render(os, g, x + 18 + 2 * third, ly, third, 16, field);
                fname.render(os, g, x + 10, ly + 20, w - 20, 16, field);
                Ui.scaled(g, "Ma position : " + mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ(),
                        x + 10, ly + 40, 0.65f, sub, false);
                if (!error.isEmpty()) Ui.scaled(g, error, x + 10, ly + 49, 0.7f, RED, false);
                Ui.roundRect(g, x + 10, py - 20, w - 20, 16, 8, BLUE);
                Ui.centered(g, "§lItinéraire", x + w / 2, py - 16, 0xFFFFFFFF);
                os.hit(x + 10, py - 20, w - 20, 16, this::go);
            }
            case "favs" -> {
                List<net.minecraft.nbt.CompoundTag> favs = new ArrayList<>(com.minephone.client.GpsFavs.all());
                renderList(g, x, ly, w, lh, favs.size(), i -> {
                    var f = favs.get(i);
                    return new Object[]{f.getString("name"), f.getInt("x") + ", " + f.getInt("y") + ", " + f.getInt("z") + " · " + (f.getBoolean("car") ? "Voiture" : "À pied"),
                            0xFFFFCC00, "★"};
                }, i -> {
                    var f = favs.get(i);
                    Gps.car = f.getBoolean("car");
                    startTo(f.getInt("x"), f.getInt("y"), f.getInt("z"), f.getString("name"));
                }, "Aucun favori : touche ☆ sur un lieu ou pendant un trajet");
            }
            case "waypoints" -> {
                var wps = com.minephone.client.XaeroBridge.waypoints();
                List<Object[]> items = new ArrayList<>(wps);
                renderList(g, x, ly, w, lh, items.size(), i -> {
                    Object[] o = items.get(i);
                    return new Object[]{(String) o[0], o[1] + ", " + o[2] + ", " + o[3], 0xFF5856D6, "◆"};
                }, i -> {
                    Object[] o = items.get(i);
                    select((String) o[0], (int) o[1], (int) o[2], (int) o[3]);
                }, com.minephone.client.XaeroBridge.present() ? "Aucune balise dans Xaero's Minimap" : "Xaero's Minimap n'est pas installé");
            }
            default -> {
                List<Dest> items = destinations(query.value.trim().toLowerCase());
                if (query.value.isBlank() && !items.isEmpty()) {
                    Ui.scaled(g, "§lÀ proximité", x + 12, ly, 0.7f, sub, false);
                    ly += 9;
                    lh -= 9;
                }
                renderList(g, x, ly, w, lh, items.size(), i -> {
                    Dest d = items.get(i);
                    return new Object[]{d.title, d.sub, d.color, d.glyph};
                }, i -> {
                    Dest d = items.get(i);
                    select(d.title, d.tx, d.ty, d.tz);
                }, Gps.PLACES.isEmpty() && com.minephone.client.Roads.WAYS.isEmpty()
                        ? "Aucun lieu : trace des rues avec l'Outil Voirie et numérote les maisons avec l'Outil Adresses"
                        : "Aucun résultat");
            }
        }
    }

    /** Liste défilante façon Plans : pastille colorée, titre, sous-titre, séparateurs. */
    private void renderList(GuiGraphics g, int cx, int ly, int cw, int lh, int n, java.util.function.IntFunction<Object[]> label,
                            java.util.function.IntConsumer pick, String empty) {
        int fg = ink();
        if (n == 0) {
            for (String l : Ui.wrap(font, empty, cw - 24)) {
                Ui.scaled(g, l, cx + 12, ly + 4, 0.7f, 0xFF8E8E93, false);
                ly += 8;
            }
            return;
        }
        os.pushClip(g, cx, ly, cx + cw, ly + lh);
        int ry = ly - listScroll;
        for (int i = 0; i < n; i++) {
            Object[] l = label.apply(i);
            if (ry + 24 > ly && ry < ly + lh) {
                Ui.circle(g, cx + 20, ry + 11, 7, (int) l[2]);
                Ui.centered(g, (String) l[3], cx + 20, ry + 7, 0xFFFFFFFF);
                g.drawString(font, Ui.clip(font, (String) l[0], cw - 42), cx + 32, ry + 3, fg, false);
                Ui.scaled(g, Ui.clip(font, (String) l[1], (int) ((cw - 42) / 0.65f)), cx + 32, ry + 13, 0.65f, 0xFF8E8E93, false);
                if (i < n - 1) g.fill(cx + 32, ry + 23, cx + cw - 8, ry + 24, Ui.dark() ? 0xFF38383A : 0xFFE5E5EA);
                int k = i;
                os.hit(cx, Math.max(ry, ly), cw, Math.min(24, ly + lh - Math.max(ry, ly)), () -> pick.accept(k));
            }
            ry += 25;
        }
        os.popClip(g);
        listScroll = Math.max(0, Math.min(listScroll, n * 25 - lh));
    }

    private void startTo(int tx, int ty, int tz, String name) {
        error = "";
        Gps.start(tx, ty, tz, name);
        search = false;
        os.focused = null;
    }

    private int pill(GuiGraphics g, String label, int px, int py, boolean on, Runnable r) {
        int pw = font.width(label) + 10;
        Ui.roundRect(g, px, py, pw, 13, 6, on ? 0xFF007AFF : (Ui.dark() ? 0xFF3A3A3C : 0xFFE9E9EE));
        g.drawString(font, label, px + 5, py + 3, on ? 0xFFFFFFFF : (Ui.dark() ? 0xFFFFFFFF : 0xFF111111), false);
        os.hit(px, py, pw, 13, r);
        return px + pw;
    }

    /** Mini-carte du trajet en bas à gauche de l'écran de jeu (téléphone rangé). */
    /**
     * Dessine la carte du monde autour du joueur (nord en haut). Renvoie le facteur pixels/bloc utilisé ;
     * le centre de la zone correspond au point (cx, cz) du monde.
     */
    public static void drawMap(GuiGraphics g, int x, int y, int w, int h, float ppb, double cx, double cz) {
        MINI.update((int) Math.floor(cx), (int) Math.floor(cz));
        if (MINI.texId == null) return;
        g.fill(x, y, x + w, y + h, 0xFF2A2420);
        MINI.blit(g, x, y, w, h, ppb, cx, cz);
    }

    /** Zoom de la mini-carte : 1 très éloigné, 2 éloigné, 3 moyen (défaut), 4 rapproché (touche N). */
    public static int miniZoom = 3;
    public static final float[] MINI_ZOOMS = {0.5f, 1f, 1.5f, 2.5f};
    private static double spdX, spdZ, speedKmh;
    private static long spdT;

    /** Vitesse réelle (véhicule ou à pied), lissée, en km/h. */
    private static double speed(net.minecraft.world.entity.Entity e) {
        long now = System.nanoTime();
        double x = e.getX(), z = e.getZ();
        if (spdT != 0) {
            double dt = (now - spdT) / 1e9;
            if (dt > 0.05) {
                double v = Math.hypot(x - spdX, z - spdZ) / dt * 3.6;
                if (v > 400) v = speedKmh;
                speedKmh = speedKmh * 0.6 + v * 0.4;
                spdX = x;
                spdZ = z;
                spdT = now;
            }
        } else {
            spdX = x;
            spdZ = z;
            spdT = now;
        }
        return speedKmh;
    }

    public static void renderMini(GuiGraphics g, int x, int y, int s) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MINI.update(mc.player.getBlockX(), mc.player.getBlockZ());
        if (MINI.texId == null) return;
        float z = MINI_ZOOMS[Math.max(1, Math.min(4, miniZoom)) - 1];
        Ui.roundRect(g, x - 3, y - 3, s + 6, s + 6, 8, 0xE0101012);
        g.enableScissor(x, y, x + s, y + s);
        double px = mc.player.getX(), pz = mc.player.getZ();
        MINI.blit(g, x, y, s, s, z, px, pz);
        int cx = x + s / 2, cy = y + s / 2;
        // Seul l'itinéraire est tracé (pas les autres rues ni leurs noms : la rue actuelle est écrite au-dessus)
        int rr = Math.max(1, Math.round(z));
        for (int i = Math.max(0, Gps.nearest); i < Gps.ROUTE.size(); i++) {
            int[] p = Gps.ROUTE.get(i);
            int sx = cx + (int) ((p[0] + 0.5 - px) * z), sy = cy + (int) ((p[1] + 0.5 - pz) * z);
            if (sx < x - 2 || sx > x + s + 2 || sy < y - 2 || sy > y + s + 2) continue;
            g.fill(sx - rr, sy - rr, sx + rr + 1, sy + rr + 1, 0xFF007AFF);
        }
        int dx = Math.max(x + 4, Math.min(x + s - 4, cx + (int) ((Gps.destX - px) * z))), dz = Math.max(y + 4, Math.min(y + s - 4, cy + (int) ((Gps.destZ - pz) * z)));
        Ui.circle(g, dx, dz, 3, 0xFFEA4335);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(mc.player.getYRot() + 180));
        Ui.circle(g, 0, 0, 4, 0xFFFFFFFF);
        Ui.circle(g, 0, 0, 3, 0xFF1A73E8);
        g.fill(-1, -7, 1, -3, 0xFF1A73E8);
        g.pose().popPose();
        g.disableScissor();
        g.drawString(com.minephone.client.Hd.font(), "N", x + s - 8, y + 2, 0xFFEA4335, true);
        // Vitesse (et limitation de la rue) en bas à droite
        int kmh = (int) Math.round(speed(mc.player.getRootVehicle()));
        var way = Gps.currentWay();
        boolean over = way != null && Gps.car && kmh > way.speed + 3;
        int bx = x + s - 2, by = y + s - 2;
        String sp = String.valueOf(kmh);
        int bw = Math.max(26, com.minephone.client.Hd.font().width(sp) + 12);
        Ui.roundRect(g, bx - bw, by - 20, bw, 18, 6, over ? 0xF0FF3B30 : 0xF0FFFFFF);
        Ui.scaled(g, "§l" + sp, bx - bw / 2f, by - 18, 1f, over ? 0xFFFFFFFF : 0xFF111111, true);
        Ui.scaled(g, "km/h", bx - bw / 2f, by - 9, 0.5f, over ? 0xFFFFFFFF : 0xFF666666, true);
        if (way != null && Gps.car) {
            int lx = bx - bw - 12, ly = by - 11;
            Ui.circle(g, lx, ly, 9, 0xFFFFFFFF);
            Ui.circle(g, lx, ly, 8, 0xFFFF3B30);
            Ui.circle(g, lx, ly, 6, 0xFFFFFFFF);
            Ui.scaled(g, "§l" + way.speed, lx, ly - 2.5f, way.speed >= 100 ? 0.5f : 0.6f, 0xFF111111, true);
        }
        // Rue actuelle au-dessus de la mini-carte
        var cur = Gps.currentWay();
        if (cur != null) {
            String name = Ui.clip(com.minephone.client.Hd.font(), cur.label(), (int) ((s + 4) / 0.7f));
            int tw = (int) (com.minephone.client.Hd.font().width(name) * 0.7f);
            Ui.roundRect(g, x + s / 2 - tw / 2 - 4, y - 16, tw + 8, 10, 5, 0xE0101012);
            Ui.scaled(g, name, x + s / 2f, y - 14, 0.7f, 0xFFFFFFFF, true);
        }
    }

    /** Voies du réseau dessinées sur la carte, avec le nom des rues (sans chevauchement). */
    private static void drawRoads(GuiGraphics g, int x, int top, int w, int mh, int cxs, int cys, double px, double pz, float ppb) {
        drawRoads(g, x, top, w, mh, cxs, cys, px, pz, ppb, 0.55f);
    }

    private static void drawRoads(GuiGraphics g, int x, int top, int w, int mh, int cxs, int cys, double px, double pz, float ppb, float sc) {
        var mc = Minecraft.getInstance();
        var font = Minecraft.getInstance().font; // noms de rues minuscules : police pixel, plus lisible que la police lisse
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
                // (plus de tracé des rues : seuls leurs noms sont affichés)
                int mxp = (ax + bx) / 2, myp = (ay + by) / 2;
                if (len > bestLen && mxp > x + 10 && mxp < x + w - 10 && myp > top + 6 && myp < top + mh - 6) {
                    bestLen = len;
                    // Angle à l'écran (rotation de la carte comprise) ramené pour rester lisible
                    double ang = Math.toDegrees(Math.atan2(by - ay, bx - ax)) + mapRot();
                    ang = ((ang % 360) + 540) % 360 - 180;
                    if (ang > 90) ang -= 180;
                    if (ang < -90) ang += 180;
                    ang -= mapRot();
                    best = new int[]{mxp, myp, (int) Math.round(ang)};
                }
            }
            if (best != null && !wy.name.isBlank() && bestLen > 20) labels.add(new Object[]{wy.name, best});
        }
        for (Object[] l : labels) {
            String name = (String) l[0];
            int[] p = (int[]) l[1];
            int tw = (int) (font.width(name) * sc), th = 6;
            int lx = p[0] - tw / 2, ly = p[1] - th / 2;
            boolean clash = false;
            for (int[] u : used) if (lx < u[2] && lx + tw > u[0] && ly < u[3] && ly + th > u[1]) clash = true;
            if (clash) continue;
            used.add(new int[]{lx - 2, ly - 1, lx + tw + 2, ly + th + 1});
            // Nom posé le long de la route (toujours lisible de gauche à droite)
            g.pose().pushPose();
            g.pose().translate(p[0], p[1], 0);
            if (p.length > 2) g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(p[2]));
            g.fill(-tw / 2 - 2, -th / 2 - 1, tw / 2 + 2, th / 2 + 1, 0xB0000000);
            g.pose().translate(-tw / 2f, -th / 2f, 0);
            g.pose().scale(sc, sc, 1);
            g.drawString(font, name, 0, 0, 0xFFFFFFFF, false);
            g.pose().popPose();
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
        // Bandeau sombre de la prochaine manœuvre (façon Plans)
        int[] t = Gps.nextTurn();
        Ui.roundRect(g, x + 6, top + 4, w - 36, 46, 12, 0xF51C1C1E);
        if (t != null) {
            int d = Gps.distTo(t[0]);
            String arrow = switch (t[1]) {
                case -1 -> "↰";
                case 1 -> "↱";
                case 2 -> "⚑";
                case 3 -> "⟳";
                default -> "↑";
            };
            Ui.scaled(g, arrow, x + 22, top + 13, 2.4f, 0xFFFFFFFF, true);
            Ui.scaled(g, "§l" + Gps.distanceText(d), x + 40, top + 9, 1.3f, 0xFFFFFFFF, false);
            String tn = Gps.turnName(t);
            String txt = switch (t[1]) {
                case -1 -> tn.isEmpty() ? "Tournez à gauche" : tn;
                case 1 -> tn.isEmpty() ? "Tournez à droite" : tn;
                case 2 -> Gps.destName;
                case 3 -> "Rond-point : " + Gps.exit(t) + " sortie";
                default -> tn.isEmpty() ? "Continuez tout droit" : tn;
            };
            Ui.scaled(g, "§l" + Ui.clip(font, txt, (int) ((w - 86) / 0.8f)), x + 40, top + 25, 0.8f, 0xFFFFFFFF, false);
            String then = t[1] == -1 ? "Tournez à gauche" : t[1] == 1 ? "Tournez à droite" : t[1] == 2 ? "Arrivée" : t[1] == 3 ? (tn.isEmpty() ? "" : "Vers " + tn) : "Tout droit";
            if (!tn.isEmpty() && t[1] != 2) Ui.scaled(g, then, x + 40, top + 37, 0.6f, 0xFFAEAEB2, false);
        }
        // Volet du bas : durée, distance, heure d'arrivée
        int sh = 58, cy = y + h - sh;
        sheetTop = cy - 30;
        var cur = Gps.currentWay();
        // Panneau de limitation de vitesse
        if (cur != null && Gps.car) {
            int sx = x + 18, sy = cy - 16;
            Ui.circle(g, sx, sy, 11, 0xFFFFFFFF);
            Ui.circle(g, sx, sy, 10, RED);
            Ui.circle(g, sx, sy, 7, 0xFFFFFFFF);
            Ui.scaled(g, "§l" + cur.speed, sx, sy - 3, cur.speed >= 100 ? 0.6f : 0.75f, 0xFF111111, true);
        }
        sheet(g, cy);
        int rem = Gps.remaining();
        int fg = ink();
        Ui.scaled(g, "§l" + Gps.durationText(rem), x + 12, cy + 13, 1.35f, fg, false);
        Ui.scaled(g, Gps.distanceText(rem) + " · " + Gps.eta(), x + 12, cy + 29, 0.75f, 0xFF8E8E93, false);
        String info = cur == null ? (Gps.car ? "Voiture" : "À pied")
                : (cur.kind.equals("pont") ? "Pont · " : cur.kind.equals("tunnel") ? "Tunnel · " : "") + cur.label();
        if (Gps.toll > 0 && Gps.car) info += " · péage " + Gps.toll + " €";
        Ui.scaled(g, Ui.clip(font, info, (int) ((w - 96) / 0.62f)), x + 12, cy + 40, 0.62f, 0xFF8E8E93, false);
        // Boutons ronds + Fin
        int bx = x + w - 40, by = cy + 18;
        int round = Ui.dark() ? 0xFF3A3A3C : 0xFFE9E9EE;
        Ui.roundRect(g, bx, by, 32, 18, 9, RED);
        Ui.centered(g, "§lFin", bx + 16, by + 5, 0xFFFFFFFF);
        os.hit(bx, by, 32, 18, () -> {
            Gps.stop();
            search = true;
        });
        boolean fav = com.minephone.client.GpsFavs.is(Gps.destX, Gps.destZ);
        int[] cxs = {bx - 12, bx - 34, bx - 56, bx - 78};
        String[] gl = {"⌕", Gps.voice ? "♪" : "✕", "⇪", fav ? "★" : "☆"};
        Runnable[] act = {() -> search = true, () -> Gps.voice = !Gps.voice, () -> openShare(Gps.destName, Gps.destX, Gps.destY, Gps.destZ),
                () -> com.minephone.client.GpsFavs.toggle(Gps.destName, Gps.destX, Gps.destY, Gps.destZ, Gps.car)};
        for (int i = 0; i < 4; i++) {
            Ui.circle(g, cxs[i], by + 9, 9, round);
            Ui.centered(g, gl[i], cxs[i], by + 5, i == 1 && Gps.voice ? BLUE : i == 3 && fav ? 0xFFFFCC00 : fg);
            os.hit(cxs[i] - 9, by, 18, 18, act[i]);
        }
    }

    private boolean share;

    /** Feuille de partage : envoie la destination dans une messagerie (texte prérempli). */
    private void renderShare(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0x88000000);
        os.hit(x, y, w, h, () -> share = false);
        int sh = 104, sy = y + h - sh - 6;
        int fg = Ui.dark() ? 0xFFFFFFFF : 0xFF111111;
        Ui.roundRect(g, x + 6, sy, w - 12, sh, 12, Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF);
        Ui.text(g, "§lPartager", x + 14, sy + 8, fg);
        Ui.scaled(g, Ui.clip(font, shareName + " · " + shareX + " " + shareY + " " + shareZ, (int) ((w - 30) / 0.7f)),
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
                com.minephone.client.GpsShare.pending = com.minephone.client.GpsShare.text(shareName, shareX, shareY, shareZ);
                os.launch(id, "");
            });
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
