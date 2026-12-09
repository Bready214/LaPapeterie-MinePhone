package com.minephone.client.pc;

import com.minephone.client.Gps;
import com.minephone.client.Roads;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * « GPS Studio » : logiciel de gestion du GPS sur l'ordinateur. Carte (Xaero) où l'on trace les rues à la souris,
 * liste des rues et des adresses, fiches d'édition. Tout est partagé avec le GPS de tous les joueurs ;
 * modification réservée aux administrateurs.
 */
public class GpsAdminWin extends Win {
    // ---- Palette (thème sombre façon logiciel de bureau)
    private static final int BG = 0xFF0F1623, SIDE = 0xFF0A101B, CARD = 0xFF172131, CARD2 = 0xFF1F2B3E, BORDER = 0xFF2A3850,
            TXT = 0xFFF1F5F9, SUB = 0xFF94A3B8, MUTED = 0xFF64748B, ACC = 0xFF3B82F6, CYAN = 0xFF22D3EE, OK = 0xFF22C55E,
            WARN = 0xFFF59E0B, BAD = 0xFFEF4444, VIOLET = 0xFFA78BFA, ORANGE = 0xFFFF7A2F;
    private static final int SB = 132, HEAD = 42, IW = 196;

    /** Onglet : 0 carte, 1 rues, 2 adresses. */
    private int tab;
    private boolean synced;
    private int scroll, hmx, hmy;

    // ---- Adresses
    private final PcField name = new PcField("ex. 12 rue de la Paix").max(48), cat = new PcField("Rue, Lieu, Commerce…").max(24),
            fx = new PcField("X").max(9), fy = new PcField("Y").max(5), fz = new PcField("Z").max(9), search = new PcField("Rechercher…").max(40);
    private long editId;
    private String error = "";

    // ---- Rues
    private final PcField rName = new PcField("Vide = sans nom / rond-point").max(48), rSpeed = new PcField("50").max(3), rToll = new PcField("0").max(6),
            rCity = new PcField("Ville").max(32), rCp = new PcField("CP").max(10), rCountry = new PcField("Pays").max(32);
    private Roads.Way sel;
    private int rType, rDir, rKind, rWidth;
    private boolean rNoCar;
    private static final int[] WIDTHS = {0, 2, 3, 4, 5, 6, 8, 10, 12, 16};

    // ---- Carte
    /** Points du tracé en cours : x, y (Integer.MIN_VALUE = surface du sol), z. */
    private final List<int[]> pts = new ArrayList<>();
    private boolean drawing = true, mInit, panning;
    private double mvx, mvz, lastX, lastY, moved;
    private float mppb = 1f;
    private int mX, mY, mW, mH, pressB;

    public GpsAdminWin() {
        super("GPS Studio", "gps", 640, 390);
    }

    // ================================================================ outils de dessin

    private static Font f() {
        return net.minecraft.client.Minecraft.getInstance().font;
    }

    /** Police Minecraft par défaut : jamais plus petite que 3/4, sinon illisible. */
    private static float ef(float sc) {
        return Math.max(sc, 0.75f);
    }

    /** Texte lisse à la taille voulue. */
    private static void t(GuiGraphics g, String s, float x, float y, float sc, int c) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        sc = ef(sc);
        g.pose().scale(sc, sc, 1);
        g.drawString(f(), s, 0, 0, c, false);
        g.pose().popPose();
    }

    private static float tw(String s, float sc) {
        return f().width(s) * ef(sc);
    }

    private static String clip(String s, float w, float sc) {
        return Ui.clip(f(), s, (int) (w / ef(sc)));
    }

    private boolean over(int x, int y, int w, int h) {
        return hmx >= x && hmx < x + w && hmy >= y && hmy < y + h;
    }

    private static int lighten(int c, int d) {
        int r = Math.min(255, (c >> 16 & 255) + d), gg = Math.min(255, (c >> 8 & 255) + d), b = Math.min(255, (c & 255) + d);
        return c & 0xFF000000 | r << 16 | gg << 8 | b;
    }

    private static int alpha(int c, int a) {
        return a << 24 | c & 0xFFFFFF;
    }

    /** Bouton : 0 principal, 1 secondaire, 2 danger (contour rouge). */
    private void btn(GuiGraphics g, String label, int x, int y, int w, int h, int kind, Runnable r) {
        boolean hov = over(x, y, w, h);
        int bg = kind == 0 ? (hov ? lighten(ACC, 25) : ACC) : kind == 2 ? (hov ? alpha(BAD, 0x40) : alpha(BAD, 0x18)) : (hov ? lighten(CARD2, 14) : CARD2);
        Pc.round(g, x, y, w, h, 5, bg);
        if (kind != 0) Pc.outline(g, x, y, w, h, kind == 2 ? alpha(BAD, 0xA0) : BORDER);
        float sc = 0.8f;
        t(g, label, x + (w - tw(label, sc)) / 2f, y + (h - 8 * sc) / 2f + 0.5f, sc, kind == 2 ? 0xFFFCA5A5 : 0xFFFFFFFF);
        os.hit(x, y, w, h, r);
    }

    /** Petit titre de section en capitales colorées avec un filet. */
    private void section(GuiGraphics g, String title, int x, int y, int w, int col) {
        Pc.round(g, x, y + 1, 3, 7, 1, col);
        t(g, "§l" + title, x + 6, y + 1, 0.62f, col);
        int lx = (int) (x + 10 + tw("§l" + title, 0.62f));
        g.fill(lx, y + 4, x + w, y + 5, alpha(col, 0x30));
    }

    private void label(GuiGraphics g, String s, int x, int y) {
        t(g, s.toUpperCase(), x, y, 0.55f, MUTED);
    }

    /** Champ de saisie stylé : étiquette au-dessus, boîte arrondie, curseur. Renvoie le bas. */
    private int field(GuiGraphics g, PcField fl, String lab, int x, int y, int w) {
        label(g, lab, x, y);
        int by = y + 7, h = 15;
        boolean focus = os.focused == fl;
        Pc.round(g, x, by, w, h, 4, focus ? 0xFF0B1424 : 0xFF111A2A);
        Pc.outline(g, x, by, w, h, focus ? ACC : over(x, by, w, h) ? lighten(BORDER, 20) : BORDER);
        float sc = 0.8f;
        String v = fl.value;
        if (v.isEmpty() && !focus) t(g, clip(fl.placeholder, w - 10, sc), x + 5, by + 4, sc, MUTED);
        else {
            String vis = v;
            while (tw(vis, sc) > w - 12 && !vis.isEmpty()) vis = vis.substring(1);
            t(g, vis, x + 5, by + 4, sc, TXT);
            if (focus && System.currentTimeMillis() / 500 % 2 == 0) {
                int cx = (int) (x + 5 + tw(vis, sc));
                g.fill(cx, by + 3, cx + 1, by + 12, CYAN);
            }
        }
        os.hit(x, by, w, h, () -> os.focused = fl);
        return by + h + 4;
    }

    /** Menu déroulant ouvert : son libellé, sa position, ses choix. */
    private String ddKey;
    private int ddX, ddY, ddW;
    private String[] ddLabels;
    private int[] ddDots;
    private int ddCur;
    private java.util.function.IntConsumer ddPick;

    /** Liste déroulante : un clic ouvre le menu, un clic sur un choix le sélectionne. */
    private int select(GuiGraphics g, String lab, String[] labels, int[] dots, int cur, int x, int y, int w,
                       java.util.function.IntConsumer pick) {
        label(g, lab, x, y);
        int by = y + 7, h = 15;
        boolean open = lab.equals(ddKey);
        Pc.round(g, x, by, w, h, 4, open || over(x, by, w, h) ? 0xFF16223A : 0xFF111A2A);
        Pc.outline(g, x, by, w, h, open ? ACC : BORDER);
        int tx = x + 5;
        int dot = dots == null ? 0 : dots[cur];
        if (dot != 0) {
            Ui.circle(g, x + 8, by + 7, 3, dot);
            tx += 9;
        }
        t(g, clip(labels[cur], w - 22 - (tx - x), 0.8f), tx, by + 4, 0.8f, TXT);
        t(g, open ? "▴" : "▾", x + w - 10, by + 4, 0.8f, SUB);
        os.hit(x, by, w, h, () -> {
            if (open) ddKey = null;
            else {
                ddKey = lab;
                ddX = x;
                ddY = by + h + 1;
                ddW = w;
                ddLabels = labels;
                ddDots = dots;
                ddCur = cur;
                ddPick = pick;
            }
        });
        return by + h + 4;
    }

    /** Dessine le menu ouvert par-dessus tout (appelé en dernier : ses zones cliquables gagnent). */
    private void dropdown(GuiGraphics g, int wx, int wy, int ww, int wh) {
        if (ddKey == null) return;
        os.hit(wx, wy, ww, wh, () -> ddKey = null); // clic ailleurs : fermeture
        int rh = 13, n = ddLabels.length;
        int top = ddY;
        if (top + n * rh + 4 > wy + wh) top = Math.max(wy, ddY - 17 - n * rh - 4);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        Pc.round(g, ddX, top, ddW, n * rh + 4, 5, 0xFF0B1220);
        Pc.outline(g, ddX, top, ddW, n * rh + 4, ACC);
        for (int i = 0; i < n; i++) {
            int ry = top + 2 + i * rh, k = i;
            if (i == ddCur) Pc.round(g, ddX + 2, ry, ddW - 4, rh, 3, 0xFF1E3A6B);
            else if (over(ddX, ry, ddW, rh)) Pc.round(g, ddX + 2, ry, ddW - 4, rh, 3, CARD2);
            int tx = ddX + 6;
            if (ddDots != null && ddDots[i] != 0) {
                Ui.circle(g, ddX + 9, ry + 6, 3, ddDots[i]);
                tx += 9;
            }
            t(g, clip(ddLabels[i], ddW - (tx - ddX) - 6, 0.8f), tx, ry + 3, 0.8f, i == ddCur ? 0xFFFFFFFF : TXT);
            os.hit(ddX, ry, ddW, rh, () -> {
                ddKey = null;
                ddPick.accept(k);
            });
        }
        g.pose().popPose();
    }

    /** Boutons segmentés. */
    private int seg(GuiGraphics g, String lab, String[] opts, int cur, int x, int y, int w, java.util.function.IntConsumer on) {
        int by = y;
        if (lab != null) {
            label(g, lab, x, y);
            by += 7;
        }
        Pc.round(g, x, by, w, 15, 5, 0xFF111A2A);
        Pc.outline(g, x, by, w, 15, BORDER);
        int sw = w / opts.length;
        for (int i = 0; i < opts.length; i++) {
            int k = i, sx = x + i * sw;
            boolean on2 = i == cur;
            if (on2) Pc.round(g, sx + 1, by + 1, sw - 2, 13, 4, ACC);
            else if (over(sx, by, sw, 15)) Pc.round(g, sx + 1, by + 1, sw - 2, 13, 4, CARD2);
            t(g, opts[i], sx + (sw - tw(opts[i], 0.75f)) / 2f, by + 4, 0.75f, on2 ? 0xFFFFFFFF : SUB);
            os.hit(sx, by, sw, 15, () -> on.accept(k));
        }
        return by + 19;
    }

    /** Interrupteur. */
    private int toggle(GuiGraphics g, String lab, boolean on, int x, int y, Runnable r) {
        Pc.round(g, x, y, 20, 11, 5, on ? OK : 0xFF334155);
        Ui.circle(g, on ? x + 14 : x + 5, y + 5, 4, 0xFFFFFFFF);
        t(g, lab, x + 25, y + 2, 0.75f, on ? TXT : SUB);
        os.hit(x, y, (int) (28 + tw(lab, 0.75f)), 11, r);
        return y + 16;
    }

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        Pc.round(g, x, y, w, h, 7, CARD);
        Pc.outline(g, x, y, w, h, BORDER);
    }

    // ================================================================ rendu

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (!synced) {
            synced = true;
            CompoundTag t = new CompoundTag();
            t.putString("a", "gps_sync");
            Net.toServer(t);
        }
        hmx = mx;
        hmy = my;
        if (sel != null && !Roads.WAYS.contains(sel)) sel = null;
        g.fill(x, y, x + w, y + h, BG);
        sidebar(g, x, y, h);
        int cx = x + SB, cw = w - SB;
        header(g, cx, y, cw);
        int by = y + HEAD, bh = h - HEAD;
        switch (tab) {
            case 0 -> renderMap(g, cx, by, cw, bh, mx, my);
            case 1 -> renderRoads(g, cx, by, cw, bh);
            default -> renderPlaces(g, cx, by, cw, bh);
        }
        dropdown(g, x, y, w, h);
    }

    private void sidebar(GuiGraphics g, int x, int y, int h) {
        g.fillGradient(x, y, x + SB, y + h, SIDE, 0xFF0D1626);
        g.fill(x + SB - 1, y, x + SB, y + h, BORDER);
        com.minephone.client.gui.Apps.drawIcon(g, "gps", x + 10, y + 10, 22);
        t(g, "§lGPS Studio", x + 38, y + 12, 0.95f, TXT);
        t(g, "Cartographie du serveur", x + 38, y + 23, 0.52f, SUB);
        t(g, "§lNAVIGATION", x + 12, y + 44, 0.55f, MUTED);
        String[] names = {"Carte", "Rues", "Adresses"}, icons = {"◫", "≡", "⌂"};
        int[] cols = {CYAN, ACC, VIOLET};
        int[] counts = {-1, Roads.WAYS.size(), Gps.PLACES.size()};
        for (int i = 0; i < 3; i++) {
            int iy = y + 54 + i * 22, k = i;
            boolean on = tab == i;
            if (on) {
                Pc.round(g, x + 6, iy, SB - 12, 19, 5, CARD2);
                Pc.round(g, x + 6, iy + 4, 2, 11, 1, cols[i]);
            } else if (over(x + 6, iy, SB - 12, 19)) Pc.round(g, x + 6, iy, SB - 12, 19, 5, 0xFF141E2E);
            t(g, icons[i], x + 14, iy + 5, 0.9f, on ? cols[i] : MUTED);
            t(g, (on ? "§l" : "") + names[i], x + 28, iy + 5, 0.85f, on ? TXT : SUB);
            if (counts[i] >= 0) {
                String c = String.valueOf(counts[i]);
                int bw = (int) tw(c, 0.6f) + 8;
                Pc.round(g, x + SB - 12 - bw, iy + 5, bw, 10, 5, on ? alpha(cols[i], 0x50) : 0xFF1A2536);
                t(g, c, x + SB - 8 - bw, iy + 7.5f, 0.6f, on ? TXT : SUB);
            }
            os.hit(x + 6, iy, SB - 12, 19, () -> {
                tab = k;
                ddKey = null;
                scroll = 0;
            });
        }
        // Statistiques
        int sy = y + 132;
        t(g, "§lSTATISTIQUES", x + 12, sy, 0.55f, MUTED);
        double len = 0;
        java.util.Set<String> named = new java.util.HashSet<>();
        for (var v : Roads.WAYS) {
            len += Roads.length(v);
            if (!v.name.isBlank()) named.add(v.name.toLowerCase());
        }
        stat(g, x + 10, sy + 10, String.format("%.1f km", len / 1000), "de voies tracées", CYAN);
        stat(g, x + 10, sy + 36, String.valueOf(named.size()), "rues nommées", ACC);
        stat(g, x + 10, sy + 62, String.valueOf(Gps.PLACES.size()), "adresses", VIOLET);
        // Rôle
        String role = Gps.admin ? "● Administrateur" : "● Lecture seule";
        int rc = Gps.admin ? OK : WARN;
        Pc.round(g, x + 8, y + h - 22, SB - 16, 15, 7, alpha(rc, 0x22));
        t(g, role, x + 8 + (SB - 16 - tw(role, 0.65f)) / 2f, y + h - 17.5f, 0.65f, rc);
    }

    private void stat(GuiGraphics g, int x, int y, String big, String small, int col) {
        Pc.round(g, x, y, SB - 20, 23, 5, 0xFF121B2B);
        Pc.round(g, x, y + 4, 2, 15, 1, col);
        t(g, "§l" + big, x + 7, y + 3, 0.95f, TXT);
        t(g, small, x + 7, y + 14, 0.55f, SUB);
    }

    private void header(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y + HEAD - 1, x + w, y + HEAD, BORDER);
        String[] titles = {"Carte du monde", "Rues du GPS", "Adresses"};
        String[] subs = {drawing ? "§bMode tracé§7 · clique sur la carte pour poser les points d'une rue" : "§aMode déplacement§7 · clique sur une rue pour la modifier",
                "Toutes les voies tracées, partagées avec le GPS de chaque joueur",
                "Lieux, commerces et numéros de rue visibles dans la recherche du GPS"};
        t(g, "§l" + titles[tab], x + 12, y + 9, 1.35f, TXT);
        t(g, subs[tab], x + 12, y + 26, 0.65f, SUB);
    }

    // ================================================================ page Carte

    private static String dim() {
        var mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().location().toString();
    }

    private float sx(double wx) {
        return (float) (mX + mW / 2.0 + (wx + 0.5 - mvx) * mppb);
    }

    private float sy(double wz) {
        return (float) (mY + mH / 2.0 + (wz + 0.5 - mvz) * mppb);
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int t, int c) {
        float dx = x1 - x0, dy = y1 - y0;
        int n = (int) Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)));
        if (n > 3000) return;
        int r = t / 2;
        for (int i = 0; i <= n; i++) {
            int px = Math.round(x0 + dx * i / n), py = Math.round(y0 + dy * i / n);
            g.fill(px - r, py - r, px - r + t, py - r + t, c);
        }
    }

    private boolean inMap(double mx, double my) {
        return tab == 0 && mx >= mX && mx < mX + mW && my >= mY && my < mY + mH;
    }

    private void renderMap(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        var mc = Minecraft.getInstance();
        if (!mInit && mc.player != null) {
            mInit = true;
            mvx = mc.player.getX();
            mvz = mc.player.getZ();
        }
        // Barre d'outils
        int tx = x + 10, ty = y + 7;
        seg(g, null, new String[]{"✏ Tracer", "✋ Déplacer"}, drawing ? 0 : 1, tx, ty, 128, i -> drawing = i == 0);
        btn(g, "↶ Point", tx + 134, ty, 50, 15, 1, () -> {
            if (!pts.isEmpty()) pts.remove(pts.size() - 1);
        });
        btn(g, "✕ Effacer", tx + 188, ty, 54, 15, 2, () -> {
            pts.clear();
            sel = null;
        });
        int zx = x + w - IW - 20 - 62;
        btn(g, "−", zx, ty, 18, 15, 1, () -> mppb = Math.max(0.125f, mppb / 2));
        btn(g, "+", zx + 21, ty, 18, 15, 1, () -> mppb = Math.min(8f, mppb * 2));
        btn(g, "◎", zx + 42, ty, 18, 15, 1, () -> {
            if (mc.player != null) {
                mvx = mc.player.getX();
                mvz = mc.player.getZ();
            }
        });
        mX = x + 10;
        mY = y + 28;
        mW = w - IW - 30;
        mH = h - 28 - 26;
        // Cadre et carte
        Pc.round(g, mX - 2, mY - 2, mW + 4, mH + 4, 6, BORDER);
        os.pushClip(g, mX, mY, mX + mW, mY + mH);
        g.fill(mX, mY, mX + mW, mY + mH, 0xFF1B2230);
        com.minephone.client.gui.apps.GpsApp.drawMap(g, mX, mY, mW, mH, mppb, mvx, mvz);
        String dim = dim();
        for (var v : Roads.WAYS) {
            if (!dim.equals(v.dim) || v.n == null) continue;
            int wd = v.width > 0 ? v.width : v.dir == 0 ? 6 : 3;
            int th = Math.max(2, Math.min(24, Math.round(wd * mppb * 0.8f)));
            int c = v == sel ? 0xFFFFD60A : alpha(com.minephone.client.RoadOverlay.color(v), 0xE0);
            int[] a = null;
            for (long id : v.n) {
                int[] b = Roads.NODES.get(id);
                if (b == null) continue;
                if (a != null) {
                    float x0 = sx(a[0]), y0 = sy(a[2]), x1 = sx(b[0]), y1 = sy(b[2]);
                    if (Math.max(x0, x1) >= mX - th && Math.min(x0, x1) <= mX + mW + th && Math.max(y0, y1) >= mY - th && Math.min(y0, y1) <= mY + mH + th)
                        line(g, x0, y0, x1, y1, th, c);
                }
                a = b;
            }
            if (mppb >= 1 && !v.name.isBlank()) {
                int[] m = Roads.middle(v);
                if (m != null) {
                    float lw = tw(v.label(), 0.6f);
                    Pc.round(g, (int) (sx(m[0]) - lw / 2 - 3), (int) sy(m[2]) - 5, (int) lw + 6, 10, 4, 0xB0000000);
                    t(g, v.label(), sx(m[0]) - lw / 2, sy(m[2]) - 2.5f, 0.6f, 0xFFFFFFFF);
                }
            }
        }
        for (int i = 1; i < pts.size(); i++) {
            int[] p = pts.get(i), q = pts.get(i - 1);
            line(g, sx(q[0]), sy(q[2]), sx(p[0]), sy(p[2]), 4, 0xFF000000);
            line(g, sx(q[0]), sy(q[2]), sx(p[0]), sy(p[2]), 2, ORANGE);
        }
        if (drawing && !pts.isEmpty() && inMap(mx, my)) {
            int[] q = pts.get(pts.size() - 1), s = snapAt(mx, my);
            line(g, sx(q[0]), sy(q[2]), sx(s[0]), sy(s[2]), 1, 0xC0FFFFFF);
        }
        for (int i = 0; i < pts.size(); i++) {
            int[] p = pts.get(i);
            Ui.circle(g, (int) sx(p[0]), (int) sy(p[2]), 4, 0xFFFFFFFF);
            Ui.circle(g, (int) sx(p[0]), (int) sy(p[2]), 3, i == 0 ? OK : ORANGE);
        }
        if (mc.level != null) for (var pl : mc.level.players()) {
            boolean me = pl == mc.player;
            int px = (int) sx(pl.getX() - 0.5), pz = (int) sy(pl.getZ() - 0.5);
            Ui.circle(g, px, pz, 5, 0xFFFFFFFF);
            Ui.circle(g, px, pz, 4, me ? ACC : OK);
            if (!me) {
                String n = pl.getGameProfile().getName();
                Pc.round(g, px + 6, pz - 5, (int) tw(n, 0.6f) + 6, 10, 4, 0xB0000000);
                t(g, n, px + 9, pz - 2.5f, 0.6f, 0xFFFFFFFF);
            }
        }
        // Boussole
        Ui.circle(g, mX + mW - 14, mY + 14, 9, 0xC0000000);
        t(g, "§lN", mX + mW - 16.5f, mY + 10.5f, 0.8f, BAD);
        os.popClip(g);
        // Barre d'état
        int sy0 = mY + mH + 6;
        Pc.round(g, mX - 2, sy0, mW + 4, 16, 5, CARD);
        String pos = "—";
        boolean snap = false;
        if (inMap(mx, my)) {
            int[] s = snapAt(mx, my);
            pos = "X " + s[0] + "   Z " + s[2];
            snap = s[1] != Integer.MIN_VALUE;
        }
        t(g, "⌖ " + pos, mX + 4, sy0 + 4.5f, 0.7f, TXT);
        if (snap) t(g, "● accroché à une rue", mX + 90, sy0 + 4.5f, 0.7f, OK);
        String right = "Zoom ×" + (mppb >= 1 ? String.valueOf((int) mppb) : String.format("%.2f", mppb)) + "   ·   " + pts.size() + " point(s)"
                + (com.minephone.client.XaeroMap.available() ? "   ·   §bXaero" : "");
        t(g, right, mX + mW - tw(right, 0.7f) - 4, sy0 + 4.5f, 0.7f, SUB);
        // Inspecteur
        inspector(g, x + w - IW - 10, y + 7, IW, h - 14);
    }

    private void inspector(GuiGraphics g, int x, int y, int w, int h) {
        card(g, x, y, w, h);
        int ix = x + 10, iw = w - 20, iy = y + 10;
        if (!Gps.admin) {
            t(g, "§l⊘ Lecture seule", ix, iy, 0.95f, WARN);
            iy += 16;
            for (String l : Ui.wrap(f(), "Seuls les administrateurs du serveur peuvent tracer et modifier les rues.", (int) (iw / 0.75f))) {
                t(g, l, ix, iy, 0.75f, SUB);
                iy += 9;
            }
            return;
        }
        if (pts.size() >= 2 || sel != null) {
            roadForm(g, ix, iy, iw);
            return;
        }
        t(g, "§lTracer une rue", ix, iy, 1.1f, TXT);
        iy += 16;
        String[][] steps = {
                {"1", "Pose les points", "Clique sur la carte, dans le sens de circulation. Près d'une rue, le point s'y accroche (carrefour).", "" + ACC},
                {"2", "Remplis la fiche", "Dès 2 points : nom, type, sens, largeur, vitesse, ville…", "" + CYAN},
                {"3", "Enregistre", "La rue part aussitôt dans le GPS de tous les joueurs.", "" + OK}};
        for (String[] s : steps) {
            int col = Integer.parseInt(s[3]);
            Ui.circle(g, ix + 6, iy + 6, 6, col);
            t(g, "§l" + s[0], ix + 3.6f, iy + 2.8f, 0.75f, 0xFFFFFFFF);
            t(g, "§l" + s[1], ix + 17, iy + 2, 0.8f, TXT);
            iy += 12;
            for (String l : Ui.wrap(f(), s[2], (int) ((iw - 17) / 0.75f))) {
                t(g, l, ix + 17, iy, 0.65f, SUB);
                iy += 8;
            }
            iy += 6;
        }
        section(g, "ASTUCES", ix, iy, iw, VIOLET);
        iy += 12;
        for (String tip : new String[]{"§eClic droit§7 : retire le dernier point", "§eClic droit glissé§7 : déplace la carte",
                "§eMolette§7 : zoom sous la souris", "§eRond-point§7 : nom vide, reviens sur le 1er point (vert)"}) {
            for (String l : Ui.wrap(f(), tip, (int) (iw / 0.75f))) {
                t(g, l, ix, iy, 0.65f, SUB);
                iy += 8;
            }
            iy += 2;
        }
    }

    // ================================================================ fiche d'une rue

    private void roadForm(GuiGraphics g, int x, int y, int w) {
        boolean isNew = sel == null;
        t(g, "§l" + (isNew ? "Nouvelle voie" : "Modifier la voie"), x, y, 1.1f, TXT);
        y += 13;
        String info = !isNew && pts.size() < 2 ? "Tracé inchangé" : pts.size() + " points" + (isNew ? "" : " · nouveau tracé");
        if (!isNew) info += " · " + (int) Roads.length(sel) + " blocs";
        t(g, info, x, y, 0.62f, isNew ? ORANGE : SUB);
        y += 11;
        section(g, "IDENTITÉ", x, y, w, ACC);
        y += 11;
        y = field(g, rName, "Nom", x, y, w);
        String[] T = Roads.TYPES;
        String[] tl = new String[T.length];
        int[] td = new int[T.length];
        for (int i = 0; i < T.length; i++) {
            tl[i] = cap(T[i]);
            td[i] = typeColor(T[i]);
        }
        y = select(g, "Type", tl, td, rType, x, y, w, i -> {
            rType = i;
            if (T[rType].equals("rond-point") && rDir == 0) rDir = 1;
            rSpeed.value = String.valueOf(Roads.defSpeed(T[rType]));
        });
        section(g, "CIRCULATION", x, y, w, CYAN);
        y += 11;
        y = seg(g, "Sens", new String[]{"⇄ Double", "→ Unique", "← Inverse"}, rDir == 0 ? 0 : rDir > 0 ? 1 : 2, x, y, w, i -> rDir = i == 0 ? 0 : i == 1 ? 1 : -1);
        int half = (w - 6) / 2;
        String[] wl = new String[WIDTHS.length];
        int wc = 0;
        for (int i = 0; i < WIDTHS.length; i++) {
            wl[i] = WIDTHS[i] == 0 ? "Auto" : WIDTHS[i] + " blocs";
            if (WIDTHS[i] == rWidth) wc = i;
        }
        select(g, "Largeur", wl, null, wc, x, y, half, i -> rWidth = WIDTHS[i]);
        String[] kl = new String[Roads.KINDS.length];
        for (int i = 0; i < kl.length; i++) kl[i] = com.minephone.client.RoadToolScreen.kindLabel(Roads.KINDS[i]);
        y = select(g, "Ouvrage", kl, null, rKind, x + half + 6, y, half, i -> rKind = i);
        field(g, rSpeed, "Vitesse km/h", x, y, half);
        y = field(g, rToll, "Péage €", x + half + 6, y, half);
        y = toggle(g, rNoCar ? "Interdit aux voitures" : "Voitures autorisées", !rNoCar, x, y, () -> rNoCar = !rNoCar);
        section(g, "LOCALISATION", x, y, w, VIOLET);
        y += 11;
        int big = w * 2 / 3;
        field(g, rCity, "Ville", x, y, big - 4);
        y = field(g, rCp, "Code postal", x + big, y, w - big);
        y = field(g, rCountry, "Pays", x, y, w);
        y += 2;
        btn(g, isNew ? "✔ Enregistrer" : "✔ Mettre à jour", x, y, w - 56, 17, 0, this::saveRoad);
        btn(g, "Annuler", x + w - 52, y, 52, 17, 1, () -> {
            sel = null;
            pts.clear();
        });
        if (!isNew) {
            y += 21;
            Roads.Way v = sel;
            btn(g, "⇢ Y aller", x, y, (w - 4) / 2, 15, 1, () -> tp(v));
            btn(g, "✕ Supprimer", x + (w - 4) / 2 + 4, y, (w - 4) / 2, 15, 2, () -> del(v));
        }
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static int typeColor(String type) {
        return switch (type) {
            case "autoroute" -> 0xFF3B82F6;
            case "voie rapide" -> 0xFF06B6D4;
            case "boulevard", "avenue" -> 0xFFF59E0B;
            case "rond-point" -> 0xFFA78BFA;
            case "piéton", "allée" -> 0xFF22C55E;
            case "chemin", "route" -> 0xFFB45309;
            case "parking" -> 0xFF64748B;
            default -> 0xFFE2E8F0;
        };
    }

    private void tp(Roads.Way v) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_road_tp");
        t.putLong("id", v.id);
        Net.toServer(t);
    }

    private void del(Roads.Way v) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_road_del");
        t.putLong("id", v.id);
        Net.toServer(t);
        if (sel == v) sel = null;
    }

    // ================================================================ page Rues

    private void renderRoads(GuiGraphics g, int x, int y, int w, int h) {
        int lx = x + 10, lw = w - IW - 30;
        field(g, search, "Rechercher une voie", lx, y + 6, Math.min(200, lw));
        String q = search.value.trim().toLowerCase();
        List<Roads.Way> list = new ArrayList<>();
        for (var v : Roads.WAYS)
            if (q.isEmpty() || (v.label() + " " + v.type + " " + Roads.place(v)).toLowerCase().contains(q)) list.add(v);
        list.sort(Comparator.comparing(v -> v.label().toLowerCase()));
        t(g, list.size() + " résultat(s)", lx + Math.min(200, lw) + 8, y + 17, 0.65f, MUTED);
        int ty = y + 34;
        // En-tête du tableau
        int[] cols = {lx + 14, lx + (int) (lw * 0.40), lx + (int) (lw * 0.58), lx + (int) (lw * 0.73), lx + (int) (lw * 0.84)};
        String[] heads = {"NOM", "TYPE", "SENS", "VITESSE", "LIEU"};
        Pc.round(g, lx, ty, lw, 14, 4, CARD2);
        for (int i = 0; i < heads.length; i++) t(g, "§l" + heads[i], cols[i], ty + 4, 0.58f, SUB);
        int top = ty + 16, bottom = y + h - 6;
        os.pushClip(g, lx, top, lx + lw, bottom);
        int ry = top - scroll, i = 0;
        for (var v : list) {
            boolean vis = ry + 20 > top && ry < bottom, hov = vis && over(lx, ry, lw, 20) && hmy >= top && hmy < bottom;
            int bg = v == sel ? alpha(ACC, 0x40) : hov ? 0xFF1C2940 : i % 2 == 0 ? 0xFF131C2B : BG;
            g.fill(lx, ry, lx + lw, ry + 20, bg);
            if (v == sel) g.fill(lx, ry, lx + 2, ry + 20, ACC);
            Ui.circle(g, lx + 7, ry + 10, 3, com.minephone.client.RoadOverlay.color(v));
            t(g, clip(v.label(), cols[1] - cols[0] - 6, 0.8f), cols[0], ry + 6, 0.8f, v.name.isBlank() ? SUB : TXT);
            t(g, cap(v.type), cols[1], ry + 6.5f, 0.7f, typeColor(v.type));
            t(g, v.dir == 0 ? "⇄ double" : v.dir > 0 ? "→ unique" : "← unique", cols[2], ry + 6.5f, 0.7f, SUB);
            t(g, v.speed + " km/h", cols[3], ry + 6.5f, 0.7f, v.speed >= 90 ? WARN : TXT);
            String pl = Roads.place(v);
            t(g, clip(pl.isEmpty() ? "—" : pl, lx + lw - cols[4] - 30, 0.7f), cols[4], ry + 6.5f, 0.7f, SUB);
            if (vis && hmy >= top && hmy < bottom) {
                os.hit(lx, ry, lw, 20, () -> editRoad(v));
                if (hov && Gps.admin) {
                    t(g, "⇢", lx + lw - 26, ry + 6, 0.8f, CYAN);
                    os.hit(lx + lw - 30, ry, 13, 20, () -> tp(v));
                    t(g, "✕", lx + lw - 12, ry + 6, 0.8f, BAD);
                    os.hit(lx + lw - 16, ry, 13, 20, () -> del(v));
                }
            }
            ry += 20;
            i++;
        }
        if (list.isEmpty()) t(g, Roads.WAYS.isEmpty() ? "Aucune rue : trace-en une dans l'onglet Carte" : "Aucune voie ne correspond", lx + 8, top + 8, 0.8f, MUTED);
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (bottom - top)));
        // Fiche
        int ix = x + w - IW - 10;
        card(g, ix, y + 6, IW, h - 12);
        if (sel != null && Gps.admin) roadForm(g, ix + 10, y + 16, IW - 20);
        else {
            t(g, "§lAucune voie choisie", ix + 10, y + 16, 1f, TXT);
            int yy = y + 32;
            for (String l : Ui.wrap(f(), Gps.admin ? "Clique sur une ligne du tableau pour la modifier. Pour en créer une, trace-la dans l'onglet Carte."
                    : "Seuls les administrateurs peuvent modifier les rues.", (int) ((IW - 20) / 0.75f))) {
                t(g, l, ix + 10, yy, 0.72f, SUB);
                yy += 9;
            }
            if (Gps.admin) btn(g, "◫ Ouvrir la carte", ix + 10, yy + 6, IW - 20, 17, 0, () -> tab = 0);
        }
    }

    private void editRoad(Roads.Way v) {
        sel = v;
        rName.value = v.name;
        rType = Math.max(0, java.util.Arrays.asList(Roads.TYPES).indexOf(v.type));
        rDir = v.dir;
        rKind = Math.max(0, java.util.Arrays.asList(Roads.KINDS).indexOf(v.kind));
        rNoCar = v.noCar;
        rWidth = v.width;
        pts.clear();
        rSpeed.value = String.valueOf(v.speed);
        rToll.value = String.valueOf(v.toll);
        rCity.value = v.city;
        rCp.value = v.cp;
        rCountry.value = v.country;
    }

    private void saveRoad() {
        if (sel == null && pts.size() < 2) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_road_save");
        t.putLong("id", sel == null ? 0 : sel.id);
        t.putInt("width", rWidth);
        if (pts.size() >= 2) {
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (int[] p : pts) {
                CompoundTag c = new CompoundTag();
                c.putInt("x", p[0]);
                if (p[1] != Integer.MIN_VALUE) c.putInt("y", p[1]); // sinon le serveur prend la surface du sol
                c.putInt("z", p[2]);
                l.add(c);
            }
            t.put("pts", l);
        }
        t.putString("name", rName.value.trim());
        t.putString("type", Roads.TYPES[rType]);
        t.putInt("dir", rDir);
        t.putString("kind", Roads.KINDS[rKind]);
        int sp, tl;
        try {
            sp = Integer.parseInt(rSpeed.value.trim());
        } catch (NumberFormatException e) {
            sp = Roads.defSpeed(Roads.TYPES[rType]);
        }
        try {
            tl = Integer.parseInt(rToll.value.trim());
        } catch (NumberFormatException e) {
            tl = 0;
        }
        t.putInt("speed", sp);
        t.putInt("toll", tl);
        t.putBoolean("nocar", rNoCar);
        t.putString("city", rCity.value.trim());
        t.putString("cp", rCp.value.trim());
        t.putString("country", rCountry.value.trim());
        Net.toServer(t);
        sel = null;
        pts.clear();
        rName.value = "";
    }

    // ================================================================ page Adresses

    private void renderPlaces(GuiGraphics g, int x, int y, int w, int h) {
        int lx = x + 10, lw = w - IW - 30;
        field(g, search, "Rechercher une adresse", lx, y + 6, Math.min(200, lw));
        String q = search.value.trim().toLowerCase();
        int ty = y + 34;
        int[] cols = {lx + 14, lx + (int) (lw * 0.42), lx + (int) (lw * 0.60), lx + (int) (lw * 0.80)};
        String[] heads = {"NOM", "CATÉGORIE", "RUE", "COORDONNÉES"};
        Pc.round(g, lx, ty, lw, 14, 4, CARD2);
        for (int i = 0; i < heads.length; i++) t(g, "§l" + heads[i], cols[i], ty + 4, 0.58f, SUB);
        int top = ty + 16, bottom = y + h - 6;
        os.pushClip(g, lx, top, lx + lw, bottom);
        int ry = top - scroll, i = 0;
        for (CompoundTag p : Gps.PLACES) {
            if (!q.isEmpty() && !(p.getString("name") + " " + p.getString("cat")).toLowerCase().contains(q)) continue;
            boolean vis = ry + 20 > top && ry < bottom, hov = vis && over(lx, ry, lw, 20) && hmy >= top && hmy < bottom;
            boolean on = editId == p.getLong("id");
            g.fill(lx, ry, lx + lw, ry + 20, on ? alpha(VIOLET, 0x40) : hov ? 0xFF1C2940 : i % 2 == 0 ? 0xFF131C2B : BG);
            if (on) g.fill(lx, ry, lx + 2, ry + 20, VIOLET);
            t(g, "⌂", lx + 4, ry + 6, 0.75f, VIOLET);
            t(g, clip(p.getString("name"), cols[1] - cols[0] - 6, 0.8f), cols[0], ry + 6, 0.8f, TXT);
            t(g, clip(p.getString("cat").isEmpty() ? "—" : p.getString("cat"), cols[2] - cols[1] - 4, 0.7f), cols[1], ry + 6.5f, 0.7f, CYAN);
            if (vis) {
                var street = Roads.nearest(p.getString("dim"), p.getInt("x"), p.getInt("y"), p.getInt("z"), 24);
                t(g, clip(street == null ? "—" : street.label(), cols[3] - cols[2] - 4, 0.7f), cols[2], ry + 6.5f, 0.7f, SUB);
            }
            t(g, p.getInt("x") + ", " + p.getInt("y") + ", " + p.getInt("z"), cols[3], ry + 6.5f, 0.65f, MUTED);
            if (vis && hmy >= top && hmy < bottom) {
                os.hit(lx, ry, lw, 20, () -> edit(p));
                if (hov && Gps.admin) {
                    t(g, "✕", lx + lw - 12, ry + 6, 0.8f, BAD);
                    os.hit(lx + lw - 16, ry, 13, 20, () -> {
                        CompoundTag t = new CompoundTag();
                        t.putString("a", "gps_del");
                        t.putLong("id", p.getLong("id"));
                        Net.toServer(t);
                        if (editId == p.getLong("id")) clear();
                    });
                }
            }
            ry += 20;
            i++;
        }
        if (Gps.PLACES.isEmpty()) t(g, "Aucune adresse pour l'instant", lx + 8, top + 8, 0.8f, MUTED);
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (bottom - top)));
        // Fiche
        int ix = x + w - IW - 10, fxp = ix + 10, fw = IW - 20, cy = y + 16;
        card(g, ix, y + 6, IW, h - 12);
        if (!Gps.admin) {
            t(g, "§l⊘ Lecture seule", fxp, cy, 0.95f, WARN);
            cy += 16;
            for (String l : Ui.wrap(f(), "Seuls les administrateurs du serveur peuvent ajouter ou modifier les adresses.", (int) (fw / 0.75f))) {
                t(g, l, fxp, cy, 0.72f, SUB);
                cy += 9;
            }
            return;
        }
        t(g, "§l" + (editId > 0 ? "Modifier l'adresse" : "Nouvelle adresse"), fxp, cy, 1.1f, TXT);
        cy += 16;
        section(g, "ADRESSE", fxp, cy, fw, VIOLET);
        cy += 11;
        cy = field(g, name, "Nom", fxp, cy, fw);
        cy = field(g, cat, "Catégorie", fxp, cy, fw);
        section(g, "POSITION", fxp, cy, fw, CYAN);
        cy += 11;
        int third = (fw - 8) / 3;
        field(g, fx, "X", fxp, cy, third);
        field(g, fy, "Y", fxp + third + 4, cy, third);
        cy = field(g, fz, "Z", fxp + 2 * third + 8, cy, third);
        btn(g, "⌖ Utiliser ma position", fxp, cy, fw, 15, 1, () -> {
            var p = Minecraft.getInstance().player;
            if (p == null) return;
            fx.value = String.valueOf(p.getBlockX());
            fy.value = String.valueOf(p.getBlockY());
            fz.value = String.valueOf(p.getBlockZ());
        });
        cy += 22;
        btn(g, editId > 0 ? "✔ Mettre à jour" : "✔ Enregistrer", fxp, cy, fw - 56, 17, 0, this::save);
        btn(g, "Annuler", fxp + fw - 52, cy, 52, 17, 1, this::clear);
        cy += 22;
        if (!error.isEmpty()) t(g, "⚠ " + error, fxp, cy, 0.72f, BAD);
    }

    private void edit(CompoundTag p) {
        editId = p.getLong("id");
        name.value = p.getString("name");
        cat.value = p.getString("cat");
        fx.value = String.valueOf(p.getInt("x"));
        fy.value = String.valueOf(p.getInt("y"));
        fz.value = String.valueOf(p.getInt("z"));
        error = "";
    }

    private void clear() {
        editId = 0;
        name.value = cat.value = fx.value = fy.value = fz.value = "";
        error = "";
    }

    private void save() {
        try {
            if (name.value.isBlank()) {
                error = "Donne un nom à l'adresse";
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putString("a", "gps_save");
            t.putLong("id", editId);
            t.putString("name", name.value.trim());
            t.putString("cat", cat.value.trim());
            t.putInt("x", Integer.parseInt(fx.value.trim()));
            t.putInt("y", fy.value.isBlank() ? 64 : Integer.parseInt(fy.value.trim()));
            t.putInt("z", Integer.parseInt(fz.value.trim()));
            Net.toServer(t);
            clear();
        } catch (NumberFormatException e) {
            error = "Coordonnées invalides";
        }
    }

    // ================================================================ souris sur la carte

    /** Point du monde sous la souris, accroché à un point de rue (ou au 1er point du tracé) s'il est à moins de 8 px. */
    private int[] snapAt(double mx, double my) {
        int wx = (int) Math.floor(mvx + (mx - mX - mW / 2.0) / mppb), wz = (int) Math.floor(mvz + (my - mY - mH / 2.0) / mppb);
        int[] best = null;
        double bd = 8;
        if (!pts.isEmpty()) {
            int[] f = pts.get(0);
            double d = Math.hypot(sx(f[0]) - mx, sy(f[2]) - my);
            if (d < bd) {
                bd = d;
                best = f;
            }
        }
        String dim = dim();
        for (var v : Roads.WAYS) {
            if (!dim.equals(v.dim) || v.n == null) continue;
            for (long id : v.n) {
                int[] b = Roads.NODES.get(id);
                if (b == null) continue;
                double d = Math.hypot(sx(b[0]) - mx, sy(b[2]) - my);
                if (d < bd) {
                    bd = d;
                    best = b;
                }
            }
        }
        return best != null ? new int[]{best[0], best[1], best[2]} : new int[]{wx, Integer.MIN_VALUE, wz};
    }

    /** Rue la plus proche du clic (à moins de 6 px de son tracé). */
    private Roads.Way wayAt(double mx, double my) {
        Roads.Way best = null;
        double bd = 6;
        String dim = dim();
        for (var v : Roads.WAYS) {
            if (!dim.equals(v.dim) || v.n == null) continue;
            int[] a = null;
            for (long id : v.n) {
                int[] b = Roads.NODES.get(id);
                if (b == null) continue;
                if (a != null) {
                    double x0 = sx(a[0]), y0 = sy(a[2]), x1 = sx(b[0]), y1 = sy(b[2]), dx = x1 - x0, dy = y1 - y0;
                    double l2 = dx * dx + dy * dy, k = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((mx - x0) * dx + (my - y0) * dy) / l2));
                    double d = Math.hypot(x0 + k * dx - mx, y0 + k * dy - my);
                    if (d < bd) {
                        bd = d;
                        best = v;
                    }
                }
                a = b;
            }
        }
        return best;
    }

    @Override
    public boolean press(double mx, double my, int b) {
        if (ddKey != null || !inMap(mx, my)) return false;
        os.focused = null;
        pressB = b;
        lastX = mx;
        lastY = my;
        moved = 0;
        if (b == 0 && drawing && Gps.admin) {
            int[] p = snapAt(mx, my);
            int[] last = pts.isEmpty() ? null : pts.get(pts.size() - 1);
            if (last == null || last[0] != p[0] || last[2] != p[2]) pts.add(p);
            return true;
        }
        panning = true;
        return true;
    }

    @Override
    public void move(double mx, double my) {
        if (!panning) return;
        moved += Math.abs(mx - lastX) + Math.abs(my - lastY);
        mvx -= (mx - lastX) / mppb;
        mvz -= (my - lastY) / mppb;
        lastX = mx;
        lastY = my;
    }

    @Override
    public void release(double mx, double my, int b) {
        if (!panning) return;
        panning = false;
        if (moved > 3 || !inMap(mx, my) || !Gps.admin) return;
        if (pressB == 1 && drawing) {
            if (!pts.isEmpty()) pts.remove(pts.size() - 1);
        } else if (pressB == 0) {
            var v = wayAt(mx, my);
            if (v != null) editRoad(v);
        }
    }

    @Override
    public boolean scrollAt(double mx, double my, double d) {
        if (!inMap(mx, my)) return false;
        double wx = mvx + (mx - mX - mW / 2.0) / mppb, wz = mvz + (my - mY - mH / 2.0) / mppb;
        mppb = (float) Math.max(0.125, Math.min(8, mppb * (d > 0 ? 1.25 : 0.8)));
        mvx = wx - (mx - mX - mW / 2.0) / mppb;
        mvz = wz - (my - mY - mH / 2.0) / mppb;
        return true;
    }

    @Override
    public void scroll(double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
    }
}
