package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Apps;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

import java.util.*;

/** Store : télécharger / supprimer des applications. */
public class StoreApp extends App {
    private final Map<String, Integer> downloads = new HashMap<>();
    private String detail = "";
    private String tab = "today";
    private int scroll, cy;

    @Override
    public void tick() {
        for (var it = downloads.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            e.setValue(e.getValue() + 1);
            Apps.Info info = Apps.ALL.get(e.getKey());
            int need = (int) Math.max(20, info.sizeMo() / 3);
            if (e.getValue() >= need) {
                List<String> l = new ArrayList<>(ClientPhone.apps());
                if (!l.contains(e.getKey())) l.add(e.getKey());
                ClientPhone.setApps(l);
                it.remove();
            }
        }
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
            g.drawString(font, Ui.clip(font, i.category(), w - 100), x + 38, cy + 14, Ui.sub(), false);
            os.hit(x, cy, w - 60, 26, () -> detail = i.id());
            getButton(g, i.id(), x + w - 56, cy + 5);
            g.fill(x + 38, cy + 27, x + w, cy + 28, Ui.sep());
            cy += 30;
        }
        cy += 6;
    }

    private void renderDetail(GuiGraphics g) {
        Apps.Info i = Apps.ALL.get(detail);
        navBar(g, "", "Retour", () -> detail = "", null, null);
        int dy = y + TOP + 26;
        Apps.drawIcon(g, i.id(), x + 10, dy, 48);
        Ui.scaled(g, Ui.clip(font, i.name(), (int) ((w - 80) / 1.3f)), x + 66, dy + 2, 1.3f, Ui.fg(), false);
        g.drawString(font, Ui.clip(font, i.dev(), w - 76), x + 66, dy + 16, Ui.sub(), false);
        getButton(g, i.id(), x + 66, dy + 32);
        boolean installed = ClientPhone.apps().contains(i.id());
        if (installed && !i.system()) {
            Ui.text(g, "Supprimer", x + w - 60, dy + 35, Ui.RED);
            os.hit(x + w - 62, dy + 32, 58, 14, () -> {
                List<String> l = new ArrayList<>(ClientPhone.apps());
                l.remove(i.id());
                ClientPhone.setApps(l);
            });
        }
        dy += 58;
        g.fill(x + 8, dy, x + w - 8, dy + 1, Ui.sep());
        String[][] stats = {{"4," + (6 + Math.abs(i.id().hashCode()) % 4), "★★★★★"}, {i.category(), "Catégorie"},
                {i.sizeMo() > 0 ? String.format("%.0f Mo", i.sizeMo()) : "Intégrée", "Taille"}};
        for (int k = 0; k < 3; k++) {
            int cx = x + w * (2 * k + 1) / 6;
            Ui.centered(g, Ui.clip(font, stats[k][0], w / 3 - 4), cx, dy + 6, Ui.fg());
            Ui.scaled(g, stats[k][1], cx, dy + 18, 0.7f, Ui.sub(), true);
        }
        dy += 30;
        g.fill(x + 8, dy, x + w - 8, dy + 1, Ui.sep());
        dy += 6;
        // Aperçu
        Ui.roundRect(g, x + 10, dy, w / 2 - 14, (w / 2 - 14) * 2 - 20, 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
        Apps.drawIcon(g, i.id(), x + 10 + (w / 2 - 14) / 2 - 14, dy + (w / 2 - 14) - 24, 28);
        int tx = x + w / 2 + 2;
        int ty = dy;
        for (String l : Ui.wrap(font, i.desc(), w / 2 - 10)) {
            g.drawString(font, l, tx, ty, Ui.fg(), false);
            ty += 10;
        }
    }
}
