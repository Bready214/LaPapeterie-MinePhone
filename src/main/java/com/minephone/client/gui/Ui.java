package com.minephone.client.gui;

import com.minephone.client.ClientPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Dessin façon iOS : rectangles arrondis, cercles, couleurs du thème. */
public final class Ui {
    public static final int BLUE = 0xFF0A84FF, GREEN = 0xFF34C759, RED = 0xFFFF3B30, ORANGE = 0xFFFF9500,
            YELLOW = 0xFFFFCC00, GRAY = 0xFF8E8E93, PURPLE = 0xFFAF52DE, SNAP = 0xFFFFFC00;

    private Ui() {}

    public static Font font() {
        return com.minephone.client.Hd.font();
    }

    // ---------- Couleurs du thème ----------
    public static boolean dark() {
        return ClientPhone.dark();
    }

    public static int bg() {
        return dark() ? 0xFF000000 : 0xFFF2F2F7;
    }

    public static int card() {
        return dark() ? 0xFF1C1C1E : 0xFFFFFFFF;
    }

    public static int fg() {
        if (ClientPhone.flag("contrast")) return dark() ? 0xFFFFFFFF : 0xFF000000;
        return dark() ? 0xFFF5F5F7 : 0xFF111111;
    }

    public static int sub() {
        if (ClientPhone.flag("contrast")) return dark() ? 0xFFCFCFD4 : 0xFF3A3A3C;
        return 0xFF8E8E93;
    }

    public static int sep() {
        return dark() ? 0xFF38383A : 0xFFD8D8DC;
    }

    public static int mix(int a, int b, float t) {
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static int shade(int rgb, float f) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * f), g = (int) Math.min(255, ((rgb >> 8) & 255) * f),
                b = (int) Math.min(255, (rgb & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    // ---------- Formes ----------
    private static int inset(int r, int row) {
        if (r <= 0) return 0;
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, (double) r * r - dy * dy)));
    }

    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        roundRectV(g, x, y, w, h, r, color, color);
    }

    /** Rectangle arrondi avec dégradé vertical. */
    public static void roundRectV(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, mix(top, bottom, i / (float) h));
            g.fill(x + in, y + h - i - 1, x + w - in, y + h - i, mix(top, bottom, (h - i - 1) / (float) h));
        }
        if (top == bottom) g.fill(x, y + r, x + w, y + h - r, top);
        else g.fillGradient(x, y + r, x + w, y + h - r, mix(top, bottom, r / (float) h), mix(top, bottom, (h - r) / (float) h));
    }

    /** Masque les coins d'une zone avec la couleur donnée (pour arrondir l'écran). */
    public static void cornerMask(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            if (in <= 0) continue;
            g.fill(x, y + i, x + in, y + i + 1, color);
            g.fill(x + w - in, y + i, x + w, y + i + 1, color);
            g.fill(x, y + h - i - 1, x + in, y + h - i, color);
            g.fill(x + w - in, y + h - i - 1, x + w, y + h - i, color);
        }
    }

    public static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        roundRect(g, cx - r, cy - r, r * 2, r * 2, r, color);
    }

    // ---------- Texte ----------
    /**
     * Texte qui tient dans w : s'il est trop long, il défile horizontalement (marquee) au lieu d'être coupé.
     * Les codes de format en tête (§l…) sont conservés.
     */
    public static String clip(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        int p = 0;
        while (p + 1 < s.length() && s.charAt(p) == '§') p += 2;
        String fmt = s.substring(0, p), body = s.substring(p);
        // Nombre de décalages nécessaires pour voir la fin.
        int max = 0;
        while (max < body.length() && f.width(fmt + body.substring(max)) > w) max++;
        long step = 160, pause = 1500;
        long cycle = pause * 2 + max * step;
        long t = (System.currentTimeMillis() + (s.hashCode() & 0x3FF)) % cycle;
        int off = t < pause ? 0 : (int) Math.min(max, (t - pause) / step);
        String vis = body.substring(off);
        while (!vis.isEmpty() && f.width(fmt + vis) > w) vis = vis.substring(0, vis.length() - 1);
        return fmt + vis;
    }

    /** Coupe avec « … » (sans défilement). */
    public static String cut(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        while (!s.isEmpty() && f.width(s + "…") > w) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    public static List<String> wrap(Font f, String s, int w) {
        List<String> out = new ArrayList<>();
        for (var line : f.split(net.minecraft.network.chat.Component.literal(s), Math.max(10, w))) {
            StringBuilder sb = new StringBuilder();
            line.accept((i, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            out.add(sb.toString());
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    public static void text(GuiGraphics g, String s, int x, int y, int color) {
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, x, y, color, false);
    }

    public static void centered(GuiGraphics g, String s, int cx, int y, int color) {
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, cx - font().width(s) / 2, y, color, false);
    }

    public static void scaled(GuiGraphics g, String s, float x, float y, float scale, int color, boolean center) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        if (ClientPhone.flag("bold")) s = "§l" + s;
        g.drawString(font(), s, center ? -font().width(s) / 2 : 0, 0, color, false);
        g.pose().popPose();
    }

    /** Texte à l'échelle {@code scale}, réduite si besoin pour tenir dans {@code maxW} pixels. */
    public static void fit(GuiGraphics g, String s, float x, float y, int maxW, float scale, int color, boolean center) {
        int tw = font().width(s);
        float k = tw * scale > maxW && tw > 0 ? Math.max(0.4f, maxW / (float) tw) : scale;
        scaled(g, s, x, y + (scale - k) * 4, k, color, center);
    }

    public static String duration(long ms) {
        long s = ms / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    /** Instant du monde (getDayTime) correspondant à une heure réelle, estimé depuis l'heure du monde actuelle. */
    public static long gt(long ts) {
        var l = Minecraft.getInstance().level;
        if (l == null) return 0;
        return Math.max(0, l.getDayTime() - (System.currentTimeMillis() - ts) / 50);
    }

    /** Heure du monde « HH:mm » d'un instant du monde. */
    public static String hm(long gt) {
        long dt = Math.floorMod(gt + 6000, 24000);
        return String.format("%02d:%02d", dt / 1000, dt % 1000 * 60 / 1000);
    }

    /** Heure Minecraft d'un horodatage réel. */
    public static String time(long ts) {
        return hm(gt(ts));
    }

    /** « 22/03/2010 » (date du monde) d'un horodatage réel. */
    public static String dateNum(long ts) {
        return com.minephone.WorldCalendar.ofTime(gt(ts)).numeric();
    }

    /** « 22/03 14:05 » (date et heure du monde) d'un horodatage réel. */
    public static String dateTime(long ts) {
        String n = dateNum(ts);
        return n.substring(0, 5) + " " + time(ts);
    }

    /** « Mardi 22 Mars 2010 » d'un horodatage réel. */
    public static String dateFull(long ts) {
        return com.minephone.WorldCalendar.ofTime(gt(ts)).full();
    }

    /** Heure du monde Minecraft (6:00 au lever du jour). */
    public static String gameTime() {
        var l = Minecraft.getInstance().level;
        if (l == null) return "--:--";
        long dt = (l.getDayTime() + 6000) % 24000;
        return String.format("%02d:%02d", dt / 1000, dt % 1000 * 60 / 1000);
    }

    /**
     * Heure Minecraft d'un message : « 14:05 » le jour même, sinon « Jour 12 · 14:05 ». Utilise l'heure du monde
     * enregistrée à l'envoi ({@code gt}) ; pour un ancien message sans elle, estimée depuis l'heure réelle.
     */
    public static String gameStamp(net.minecraft.nbt.CompoundTag m) {
        var l = Minecraft.getInstance().level;
        if (l == null) return day(m.getLong("ts"));
        long now = l.getDayTime();
        long gt = m.contains("gt") ? m.getLong("gt") : now - Math.max(0, System.currentTimeMillis() - m.getLong("ts")) / 50;
        if (gt < 0) gt = 0;
        String hm = hm(gt);
        long dayOf = com.minephone.WorldCalendar.dayOf(gt), today = com.minephone.WorldCalendar.dayOf(now); // même « Jour N » que l'écran du téléphone
        return dayOf == today ? hm : com.minephone.WorldCalendar.ofTime(gt).shortText() + " · " + hm;
    }

    /** « 14:05 » le jour même (du monde), sinon « Mar. 22 Mars ». */
    public static String day(long ts) {
        var l = Minecraft.getInstance().level;
        long g = gt(ts);
        if (l != null && com.minephone.WorldCalendar.dayOf(g) == com.minephone.WorldCalendar.dayOf(l.getDayTime())) return hm(g);
        return com.minephone.WorldCalendar.ofTime(g).shortText();
    }

    /** Icône Wi-Fi (éventail, 9 x 7 px). */
    public static void wifiIcon(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 2, y, x + 7, y + 1, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c);
        g.fill(x + 7, y + 1, x + 8, y + 2, c);
        g.fill(x, y + 2, x + 1, y + 3, c);
        g.fill(x + 8, y + 2, x + 9, y + 3, c);
        g.fill(x + 3, y + 3, x + 6, y + 4, c);
        g.fill(x + 2, y + 4, x + 3, y + 5, c);
        g.fill(x + 6, y + 4, x + 7, y + 5, c);
        g.fill(x + 4, y + 5, x + 5, y + 7, c);
    }

    /** Globe barré : pas de connexion. */
    public static void globeOff(GuiGraphics g, int x, int y, int c, int cross) {
        for (int a = 0; a < 32; a++) {
            int px = x + 4 + (int) Math.round(Math.cos(a * Math.PI / 16) * 4), py = y + 4 + (int) Math.round(Math.sin(a * Math.PI / 16) * 4);
            g.fill(px, py, px + 1, py + 1, c);
        }
        g.fill(x, y + 4, x + 9, y + 5, c);
        g.fill(x + 4, y, x + 5, y + 9, c);
        g.fill(x + 1, y + 2, x + 8, y + 3, c);
        g.fill(x + 1, y + 6, x + 8, y + 7, c);
        for (int i = 0; i < 5; i++) {
            g.fill(x + 5 + i, y + 5 + i, x + 6 + i, y + 6 + i, cross);
            g.fill(x + 9 - i, y + 5 + i, x + 10 - i, y + 6 + i, cross);
        }
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- Fonds d'écran ----------
    public static final String[] WALLPAPERS = {"Titane bordeaux", "Océan", "Aurore", "Nuit", "Forêt", "Lavande", "Coucher de soleil", "Graphite"};

    public static void wallpaper(GuiGraphics g, int x, int y, int w, int h) {
        long wp = ClientPhone.settings().getLong("wallPhoto");
        if (wp > 0) {
            var p = com.minephone.client.PhotoCache.get(wp);
            if (p != null) {
                // Remplit l'écran en gardant les proportions (recadrage au centre).
                float s = Math.max(w / (float) p.w(), h / (float) p.h());
                int dw = (int) (p.w() * s), dh = (int) (p.h() * s);
                g.blit(p.tex(), x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0, 0, p.w(), p.h(), p.w(), p.h());
                return;
            }
        }
        int i = ClientPhone.setting("wallpaper", 0);
        if (i >= 0 && i <= 6) {
            com.minephone.client.Hd.cover(g, com.minephone.client.Hd.wall("phone" + i), 720, 1480, x, y, w, h);
            return;
        }
        switch (i) {
            case 0 -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF3A0E16, 0xFF1A0508);
                // Courbes lumineuses façon fond d'écran d'origine
                int r = Math.max(5, w / 7);
                for (int k = 0; k < 4; k++) {
                    int yy = y + h * (2 * k + 1) / 9;
                    int sx = x + (k % 2 == 0 ? w / 3 : w / 5);
                    g.fill(sx + r, yy - 3, x + w, yy + 4, 0x40B04858);
                    g.fill(sx + r, yy, x + w, yy + 1, 0xFFF0B0BC);
                    for (int a = 0; a <= r; a++) {
                        double ang = Math.PI / 2 * a / r;
                        int px = sx + r - (int) Math.round(Math.sin(ang) * r);
                        int py = yy + r - (int) Math.round(Math.cos(ang) * r);
                        g.fill(px - 1, py - 1, px + 2, py + 2, 0x50B04858);
                        g.fill(px, py, px + 1, py + 1, 0xFFF0B0BC);
                    }
                    g.fill(sx - 3, yy + r, sx + 4, yy + h / 9 + r, 0x40B04858);
                    g.fill(sx, yy + r, sx + 1, yy + h / 9 + r, 0xFFF0B0BC);
                }
            }
            case 1 -> g.fillGradient(x, y, x + w, y + h, 0xFF0B4F8A, 0xFF02132B);
            case 2 -> {
                g.fillGradient(x, y, x + w, y + h / 2, 0xFF1D3B5C, 0xFF1C8F7A);
                g.fillGradient(x, y + h / 2, x + w, y + h, 0xFF1C8F7A, 0xFF0A1F2A);
            }
            case 3 -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF0B0B1E, 0xFF000000);
                java.util.Random r;
                r = new java.util.Random(7);
                for (int k = 0; k < 40; k++) {
                    int sx = x + r.nextInt(w), sy = y + r.nextInt(h);
                    g.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFFFF);
                }
            }
            case 4 -> g.fillGradient(x, y, x + w, y + h, 0xFF2E7D32, 0xFF0B2A12);
            case 5 -> g.fillGradient(x, y, x + w, y + h, 0xFFB39DDB, 0xFF4527A0);
            case 6 -> {
                g.fillGradient(x, y, x + w, y + h / 2, 0xFF2B1B5C, 0xFFFF7E5F);
                g.fillGradient(x, y + h / 2, x + w, y + h, 0xFFFF7E5F, 0xFFFEB47B);
            }
            default -> g.fillGradient(x, y, x + w, y + h, 0xFF48484A, 0xFF1C1C1E);
        }
    }
}
