package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Apps;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

import java.util.*;

/** Store : télécharger / supprimer des applications. */
public class StoreApp extends App {
    /** Téléchargements en cours (globaux : ils continuent quand on quitte le Store). */
    public static final Map<String, Integer> DOWNLOADS = new java.util.LinkedHashMap<>();
    /** Action à lancer une fois l'appli installée (ex. demandée par Lumi). */
    public static final Map<String, Runnable> DONE = new HashMap<>();
    private final Map<String, Integer> downloads = DOWNLOADS;

    public static int need(String id) {
        Apps.Info info = Apps.ALL.get(id);
        return info == null ? 40 : (int) Math.max(20, info.sizeMo() / 3);
    }

    public static float progress(String id) {
        Integer v = DOWNLOADS.get(id);
        return v == null ? 1 : Math.min(1f, v / (float) need(id));
    }

    public static void start(String id) {
        DOWNLOADS.putIfAbsent(id, 0);
    }
    private String detail = "";
    private String tab = "today";
    private int scroll, cy;

    /** Appelé à chaque tick client, Store ouvert ou non. */
    public static void tickAll() {
        if (DOWNLOADS.isEmpty() || ClientPhone.id == null) return;
        for (var it = DOWNLOADS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            e.setValue(e.getValue() + 1);
            if (e.getValue() >= need(e.getKey())) {
                List<String> l = new ArrayList<>(ClientPhone.apps());
                if (!l.contains(e.getKey())) l.add(e.getKey());
                ClientPhone.setApps(l);
                it.remove();
                Runnable r = DONE.remove(e.getKey());
                if (r != null) r.run();
            }
        }
    }

    private final com.minephone.client.gui.TextField review = new com.minephone.client.gui.TextField("Écris ton avis (facultatif)").emoji();
    private int myStars;
    private String loaded = "";

    @Override
    public void open(String arg) {
        review.maxLen = 200;
        com.minephone.network.Net.toServer(storeTag("store_get", "messages"));
    }

    private static net.minecraft.nbt.CompoundTag storeTag(String a, String app) {
        var t = ClientPhone.action(a);
        t.putString("app", app);
        return t;
    }

    @Override
    public boolean back() {
        if (!detail.isEmpty()) {
            detail = "";
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private boolean internet() {
        return !ClientPhone.flag("airplane") && (!ClientPhone.flag("noWifi") || ClientPhone.online());
    }

    private void getButton(GuiGraphics g, String id, int bx, int by) {
        boolean installed = ClientPhone.apps().contains(id);
        Integer dl = downloads.get(id);
        if (dl != null) {
            Apps.Info info = Apps.ALL.get(id);
            int need = (int) Math.max(20, info.sizeMo() / 3);
            Ui.circle(g, bx + 24, by + 7, 7, Ui.sep());
            Ui.circle(g, bx + 24, by + 7, 5, Ui.card());
            int pct = dl * 100 / need;
            g.fill(bx + 21, by + 4, bx + 21 + 6 * pct / 100 + 1, by + 10, Ui.BLUE);
            return;
        }
        String label = installed ? "OUVRIR" : "OBTENIR";
        Ui.roundRect(g, bx, by, 48, 14, 7, Ui.dark() ? 0xFF2C2C2E : 0xFFEEEEF0);
        Ui.scaled(g, label, bx + 24, by + 4, 0.75f, Ui.BLUE, true);
        os.hit(bx, by, 48, 14, () -> {
            if (installed) os.launch(id, "");
            else if (!internet()) ClientPhone.notify("store", "Store", "Pas de connexion Internet");
            else if (com.minephone.client.ClientStorage.free() < (long) (Apps.ALL.get(id).sizeMo() * 1024 * 1024))
                ClientPhone.notify("store", "Store", "Espace insuffisant : supprime des photos, vidéos ou applis");
            else downloads.put(id, 0);
        });
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (!detail.isEmpty()) {
            renderDetail(g);
            return;
        }
        int tabH = 28;
        int top = y + TOP + 28;
        os.pushClip(g, x, top, x + w, y + h - tabH - 8);
        cy = top + 4 - scroll;
        List<Apps.Info> store = new ArrayList<>();
        for (Apps.Info i : Apps.ALL.values()) if (!i.system()) store.add(i);
        if (tab.equals("today")) {
            // Carte à la une
            Ui.roundRectV(g, x + 8, cy, w - 16, 90, 12, 0xFFFFF46B, 0xFFFFC400);
            g.drawString(font, "À LA UNE", x + 16, cy + 8, 0xFF8A6D00, false);
            Ui.scaled(g, "MineChats", x + 16, cy + 20, 1.6f, 0xFF000000, false);
            g.drawString(font, "Tes snaps disparaissent", x + 16, cy + 38, 0xFF3A3000, false);
            g.drawString(font, "après lecture.", x + 16, cy + 48, 0xFF3A3000, false);
            Apps.drawIcon(g, "minechats", x + 16, cy + 62, 20);
            getButton(g, "minechats", x + w - 64, cy + 66);
            os.hit(x + 8, cy, w - 66, 90, () -> detail = "minechats");
            cy += 100;
            section(g, "Jeux populaires", store, "Jeux");
            section(g, "Apps essentielles", store, "!Jeux");
        } else if (tab.equals("games")) {
            section(g, "Jeux", store, "Jeux");
        } else {
            section(g, "Applications", store, "!Jeux");
            section(g, "Installées", store, "installed");
        }
        int contentH = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, contentH - (y + h - tabH - 8 - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        largeTitle(g, tab.equals("today") ? "Aujourd'hui" : tab.equals("games") ? "Jeux" : "Apps", y + TOP + 8);
        if (!internet()) Ui.text(g, "Hors ligne", x + w - 60, y + TOP + 10, Ui.RED);
        int ty = y + h - tabH - 8;
        g.fill(x, ty, x + w, y + h, Ui.dark() ? 0xF0121212 : 0xF0F7F7F9);
        g.fill(x, ty, x + w, ty + 1, Ui.sep());
        String[][] tabs = {{"today", "▤", "Aujourd'hui"}, {"games", "♠", "Jeux"}, {"apps", "▦", "Apps"}};
        for (int i = 0; i < 3; i++) {
            String id = tabs[i][0];
            int cx = x + w * (2 * i + 1) / 6;
            int col = tab.equals(id) ? Ui.BLUE : Ui.GRAY;
            Ui.scaled(g, tabs[i][1], cx, ty + 4, 1.2f, col, true);
            Ui.scaled(g, tabs[i][2], cx, ty + 17, 0.7f, col, true);
            os.hit(cx - w / 6, ty, w / 3, tabH, () -> {
                tab = id;
                scroll = 0;
            });
        }
    }

    private void section(GuiGraphics g, String title, List<Apps.Info> store, String filter) {
        Ui.text(g, title, x + 8, cy, Ui.fg());
        cy += 14;
        for (Apps.Info i : store) {
            if (filter != null) {
                if (filter.equals("installed") && !ClientPhone.apps().contains(i.id())) continue;
                if (filter.equals("Jeux") && !i.category().equals("Jeux")) continue;
                if (filter.equals("!Jeux") && i.category().equals("Jeux")) continue;
            }
            Apps.drawIcon(g, i.id(), x + 8, cy, 24);
            Ui.text(g, Ui.clip(font, i.name(), w - 100), x + 38, cy + 3, Ui.fg());
            float av = ClientPhone.storeAvgs.getFloat(i.id());
            String sub = i.category() + (av > 0 ? String.format(" · %.1f ★", av) : "");
            g.drawString(font, Ui.clip(font, sub, w - 100), x + 38, cy + 14, Ui.sub(), false);
            os.hit(x, cy, w - 60, 26, () -> detail = i.id());
            getButton(g, i.id(), x + w - 56, cy + 5);
            g.fill(x + 38, cy + 27, x + w, cy + 28, Ui.sep());
            cy += 30;
        }
        cy += 6;
    }

    private void renderDetail(GuiGraphics g) {
        Apps.Info i = Apps.ALL.get(detail);
        if (!loaded.equals(detail)) {
            loaded = detail;
            myStars = 0;
            review.value = "";
            scroll = 0;
            com.minephone.network.Net.toServer(storeTag("store_get", detail));
        }
        net.minecraft.nbt.CompoundTag rv = ClientPhone.storeReviews.get(detail);
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, y + h);
        int dy = top + 6 - scroll;
        Apps.drawIcon(g, i.id(), x + 10, dy, 48);
        Ui.fit(g, i.name(), x + 66, dy + 2, w - 76, 1.3f, Ui.fg(), false);
        g.drawString(font, Ui.clip(font, i.dev(), w - 76), x + 66, dy + 16, Ui.sub(), false);
        getButton(g, i.id(), x + 66, dy + 32);
        boolean installed = ClientPhone.apps().contains(i.id());
        if (installed && !i.system()) {
            // juste après le bouton « Ouvrir », sans jamais le chevaucher
            int sx = x + 66 + 54, sw = font.width("Supprimer");
            float ss = Math.min(1f, (x + w - 6 - sx) / (float) sw);
            Ui.scaled(g, "Supprimer", sx, dy + 35 + (1 - ss) * 4, ss, Ui.RED, false);
            os.hit(sx - 2, dy + 32, (int) (sw * ss) + 4, 14, () -> {
                List<String> l = new ArrayList<>(ClientPhone.apps());
                l.remove(i.id());
                ClientPhone.setApps(l);
            });
        }
        dy += 58;
        g.fill(x + 8, dy, x + w - 8, dy + 1, Ui.sep());
        float avg = rv == null ? 0 : rv.getFloat("avg");
        int n = rv == null ? 0 : rv.getInt("n");
        String[][] stats = {{n == 0 ? "—" : String.format("%.1f", avg), n + " note" + (n > 1 ? "s" : "")}, {i.category(), "Catégorie"},
                {i.sizeMo() > 0 ? String.format("%.0f Mo", i.sizeMo()) : "Intégrée", "Taille"}};
        for (int k = 0; k < 3; k++) {
            int cx = x + w * (2 * k + 1) / 6;
            Ui.fit(g, stats[k][0], cx, dy + 6, w / 3 - 4, 1f, Ui.fg(), true);
            Ui.fit(g, stats[k][1], cx, dy + 18, w / 3 - 4, 0.7f, Ui.sub(), true);
        }
        dy += 30;
        g.fill(x + 8, dy, x + w - 8, dy + 1, Ui.sep());
        dy += 6;
        // Description
        for (String l : Ui.wrap(font, i.desc(), w - 20)) {
            g.drawString(font, l, x + 10, dy, Ui.fg(), false);
            dy += 10;
        }
        dy += 8;
        g.fill(x + 8, dy, x + w - 8, dy + 1, Ui.sep());
        dy += 6;
        // Notes et avis
        Ui.text(g, "§lNotes et avis", x + 10, dy, Ui.fg());
        dy += 14;
        Ui.scaled(g, n == 0 ? "—" : String.format("%.1f", avg), x + 12, dy, 2.2f, Ui.fg(), false);
        int ax = x + 14 + (int) (font.width(n == 0 ? "—" : String.format("%.1f", avg)) * 2.2f) + 8;
        Ui.scaled(g, stars(Math.round(avg)), ax, dy + 2, 1f, 0xFFFF9500, false);
        Ui.fit(g, n == 0 ? "Pas encore de note" : "sur 5 · " + n + " note" + (n > 1 ? "s" : ""), ax, dy + 13, x + w - 8 - ax, 0.7f, Ui.sub(), false);
        dy += 28;
        // Ma note
        Ui.fit(g, "Touche pour noter :", x + 10, dy + 2, w - 20, 1f, Ui.sub(), false);
        dy += 12;
        int sx0 = x + w / 2 - 5 * 16 / 2;
        for (int s = 1; s <= 5; s++) {
            int sx = sx0 + (s - 1) * 16, ss = s;
            Ui.scaled(g, "★", sx + 2, dy, 1.4f, s <= myStars ? 0xFFFF9500 : Ui.sep(), false);
            os.hit(sx, dy - 2, 16, 16, () -> myStars = ss);
        }
        dy += 18;
        review.render(os, g, x + 8, dy, w - 16, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEFEFF4);
        dy += 19;
        boolean ok = myStars > 0;
        Ui.roundRect(g, x + 8, dy, w - 16, 16, 8, ok ? Ui.BLUE : Ui.GRAY);
        Ui.centered(g, "Publier mon avis", x + w / 2, dy + 4, 0xFFFFFFFF);
        if (ok) os.hit(x + 8, dy, w - 16, 16, () -> {
            var t = storeTag("store_rate", detail);
            t.putInt("s", myStars);
            t.putString("t", review.value);
            com.minephone.network.Net.toServer(t);
            review.value = "";
            os.focused = null;
        });
        dy += 22;
        if (rv != null) {
            for (net.minecraft.nbt.Tag x0 : rv.getList("l", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                var e = (net.minecraft.nbt.CompoundTag) x0;
                List<String> lines = e.getString("t").isEmpty() ? List.of() : Ui.wrap(font, e.getString("t"), w - 32);
                int ch = 26 + lines.size() * 10;
                Ui.roundRect(g, x + 8, dy, w - 16, ch, 8, Ui.card());
                g.drawString(font, Ui.clip(font, (e.getBoolean("me") ? "Toi" : e.getString("n")), w - 90), x + 14, dy + 5, Ui.fg(), false);
                Ui.text(g, stars(e.getInt("s")), x + w - 14 - font.width(stars(e.getInt("s"))), dy + 5, 0xFFFF9500);
                Ui.scaled(g, Ui.day(e.getLong("ts")), x + 14, dy + 15, 0.65f, Ui.sub(), false);
                int ly = dy + 24;
                for (String l : lines) {
                    g.drawString(font, l, x + 14, ly, Ui.fg(), false);
                    ly += 10;
                }
                dy += ch + 4;
            }
        }
        int contentH = dy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, contentH - (y + h - top) + 8));
        navBar(g, "", "Retour", () -> detail = "", null, null);
    }

    private static String stars(int n) {
        return "★".repeat(Math.max(0, Math.min(5, n))) + "☆".repeat(5 - Math.max(0, Math.min(5, n)));
    }
}
