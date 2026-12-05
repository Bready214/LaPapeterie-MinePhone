package com.minephone.client.pc;

import com.minephone.client.pc.sites.Sites;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Navigateur interne avec onglets : affiche les sites codés dans le mod (pas de Chromium). */
public class BrowserWin extends Win {
    public interface Site {
        String title();

        /** Dessine la page à partir de y (déjà décalé du défilement) ; renvoie sa hauteur. */
        int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH);

        default void opened(BrowserWin b) {}

        default String icon() {
            return "browser";
        }
    }

    private static final class Tab {
        String url = "";
        Site site;
        final List<String> back = new ArrayList<>(), fwd = new ArrayList<>();
        int scroll;
    }

    private final List<Tab> tabs = new ArrayList<>();
    private Tab cur;
    private final PcField address = new PcField("Rechercher ou saisir une adresse web").max(200);
    private int contentH, viewH;
    private final String start;

    public BrowserWin(String start) {
        super("Navigateur", "browser", 420, 260);
        this.start = start;
        address.onEnter = v -> {
            go(v.trim());
            os.focused = null;
        };
    }

    public ComputerScreen os() {
        return os;
    }

    public String url() {
        return cur == null ? "" : cur.url;
    }

    private void newTab(String u) {
        Tab t = new Tab();
        tabs.add(t);
        cur = t;
        load(u);
    }

    private void load(String u) {
        cur.url = Sites.normalize(u);
        cur.site = Sites.resolve(cur.url, os);
        address.value = cur.url;
        title = cur.site.title() + " - Navigateur";
        cur.scroll = 0;
        cur.site.opened(this);
    }

    private void select(Tab t) {
        cur = t;
        address.value = t.url;
        title = t.site.title() + " - Navigateur";
    }

    public void go(String u) {
        cur.back.add(cur.url);
        cur.fwd.clear();
        load(u);
    }

    private boolean tabGrid;

    /** Version mobile : barre d'adresse arrondie, ‹ › ⟳ et sélecteur d'onglets en bas. */
    private void renderMobile(GuiGraphics g, int x, int y, int w, int h) {
        int barH = 22, bot = y + h - barH;
        if (tabGrid) {
            g.fill(x, y, x + w, y + h, 0xFF2C2C2E);
            Pc.centered(g, "§l" + tabs.size() + " onglet" + (tabs.size() > 1 ? "s" : ""), x + w / 2, y + 6, 0xFFFFFFFF);
            int cw = (w - 24) / 2, ch = 46;
            for (int i = 0; i < tabs.size(); i++) {
                Tab t = tabs.get(i);
                int cx = x + 8 + (i % 2) * (cw + 8), cy = y + 20 + (i / 2) * (ch + 8);
                Pc.round(g, cx, cy, cw, ch, 6, t == cur ? 0xFFFFFFFF : 0xFFE5E5EA);
                Pc.icon(g, t.site.icon(), cx + 6, cy + 6, 10);
                Pc.scaled(g, Pc.clip(t.site.title(), (int) ((cw - 30) / 0.7f)), cx + 20, cy + 8, 0.7f, Sites.TEXT);
                Pc.scaled(g, Pc.clip(t.url.isEmpty() ? "Accueil" : t.url, (int) ((cw - 12) / 0.6f)), cx + 6, cy + 24, 0.6f, Sites.GRAY);
                os.hit(cx, cy, cw - 14, ch, () -> {
                    select(t);
                    tabGrid = false;
                });
                Pc.text(g, "✕", cx + cw - 11, cy + 4, Sites.GRAY);
                os.hit(cx + cw - 14, cy, 14, 14, () -> closeTab(t));
            }
            g.fill(x, bot, x + w, y + h, 0xFF1C1C1E);
            Pc.text(g, "+", x + 14, bot + 7, 0xFFFFFFFF);
            os.hit(x, bot, 34, barH, () -> {
                newTab("");
                tabGrid = false;
            });
            Pc.text(g, "§lOK", x + w - 24, bot + 7, 0xFF0A84FF);
            os.hit(x + w - 34, bot, 34, barH, () -> tabGrid = false);
            return;
        }
        // Page
        viewH = bot - y;
        g.fill(x, y, x + w, bot, 0xFFFFFFFF);
        os.pushClip(g, x, y, x + w, bot);
        contentH = cur.site.render(this, os, g, x, y - cur.scroll, w, viewH);
        os.popClip(g);
        if (contentH > viewH) {
            int th = Math.max(10, viewH * viewH / contentH);
            int tyy = y + (viewH - th) * cur.scroll / Math.max(1, contentH - viewH);
            g.fill(x + w - 2, tyy, x + w, tyy + th, 0x60808080);
        }
        // Barre du bas
        g.fill(x, bot, x + w, y + h, 0xFFF7F7F8);
        g.fill(x, bot, x + w, bot + 1, 0xFFDADADF);
        Pc.text(g, "‹", x + 6, bot + 7, cur.back.isEmpty() ? Sites.GRAY : 0xFF0A84FF);
        os.hit(x, bot, 16, barH, () -> {
            if (!cur.back.isEmpty()) {
                cur.fwd.add(cur.url);
                load(cur.back.remove(cur.back.size() - 1));
            }
        });
        int ax = x + 20, aw = w - 62;
        Pc.round(g, ax, bot + 4, aw, 14, 7, 0xFFE5E5EA);
        if (os.focused == address) address.render(os, g, ax + 4, bot + 4, aw - 8, 14);
        else {
            String host = cur.url.isEmpty() ? "Rechercher ou saisir un site" : (cur.url.contains("/") ? cur.url.substring(0, cur.url.indexOf('/')) : cur.url);
            Pc.scaled(g, Pc.clip(host, (int) ((aw - 8) / 0.75f)), ax + aw / 2f - Math.min(aw - 8, Pc.font().width(host) * 0.75f) / 2, bot + 8, 0.75f,
                    cur.url.isEmpty() ? Sites.GRAY : Sites.TEXT);
            os.hit(ax, bot + 3, aw, 16, () -> {
                address.value = cur.url;
                os.focused = address;
            });
        }
        Pc.text(g, "⟳", x + w - 38, bot + 7, 0xFF0A84FF);
        os.hit(x + w - 42, bot, 16, barH, () -> load(cur.url));
        Pc.round(g, x + w - 20, bot + 5, 13, 12, 3, 0);
        Sites.box(g, x + w - 20, bot + 5, 13, 12, 0, 0xFF0A84FF);
        Pc.centered(g, String.valueOf(tabs.size()), x + w - 13, bot + 7, 0xFF0A84FF);
        os.hit(x + w - 24, bot, 22, barH, () -> tabGrid = true);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (cur == null) newTab(start);
        if (os.isEmbedded()) {
            renderMobile(g, x, y, w, h);
            return;
        }
        // Onglets
        g.fillGradient(x, y, x + w, y + 16, os.dark() ? 0xFF22252B : 0xFFEDEFF3, os.dark() ? 0xFF1B1D22 : 0xFFE2E5EA);
        int tw = Math.max(40, Math.min(130, (w - 24) / Math.max(1, tabs.size())));
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            int tx = x + 4 + i * tw;
            boolean sel = t == cur;
            if (sel) Pc.round(g, tx - 1, y + 1, tw, 15, 5, 0x22000000);
            Pc.round(g, tx, y + 2, tw - 2, 14, 4, sel ? os.winBg() : Ui.in(mx, my, tx, y + 2, tw - 2, 14) ? (os.dark() ? 0xFF30333A : 0xFFD6DAE0) : 0);
            if (sel) g.fill(tx + 4, y + 2, tx + tw - 6, y + 3, Pc.accent());
            Pc.icon(g, t.site.icon(), tx + 4, y + 5, 7);
            Pc.scaled(g, Pc.clip(t.site.title(), (int) ((tw - 28) / 0.75f)), tx + 14, y + 6, 0.75f, sel ? os.fg() : os.sub());
            os.hit(tx, y + 2, tw - 14, 14, () -> select(t));
            Pc.scaled(g, "✕", tx + tw - 11, y + 5, 0.7f, os.sub());
            os.hit(tx + tw - 14, y + 2, 12, 14, () -> closeTab(t));
        }
        int px = x + 4 + tabs.size() * tw + 2;
        if (px + 12 < x + w) {
            Pc.text(g, "+", px + 2, y + 4, os.fg());
            os.hit(px, y + 2, 12, 13, () -> newTab(""));
        }
        // Barre d'adresse
        int by = y + 16;
        g.fill(x, by, x + w, by + 18, os.winBg());
        g.fill(x, by + 18, x + w, by + 19, os.dark() ? 0x30FFFFFF : 0x18000000);
        String[] nav = {"←", "→", "⟳", "⌂"};
        for (int i = 0; i < 4; i++) {
            int bx = x + 4 + i * 14;
            boolean enabled = i == 0 ? !cur.back.isEmpty() : i != 1 || !cur.fwd.isEmpty();
            if (enabled && Ui.in(mx, my, bx, by + 1, 13, 16)) Pc.round(g, bx, by + 2, 13, 14, 7, os.dark() ? 0x26FFFFFF : 0x16000000);
            Pc.centered(g, nav[i], bx + 6, by + 5, enabled ? os.fg() : os.sub());
            int k = i;
            os.hit(bx, by + 1, 13, 16, () -> {
                switch (k) {
                    case 0 -> {
                        if (!cur.back.isEmpty()) {
                            cur.fwd.add(cur.url);
                            load(cur.back.remove(cur.back.size() - 1));
                        }
                    }
                    case 1 -> {
                        if (!cur.fwd.isEmpty()) {
                            cur.back.add(cur.url);
                            load(cur.fwd.remove(cur.fwd.size() - 1));
                        }
                    }
                    case 2 -> load(cur.url);
                    default -> go("");
                }
            });
        }
        address.render(os, g, x + 62, by + 2, w - 84, 14);
        boolean canPin = !cur.url.isEmpty() && !cur.url.startsWith("recherche");
        Pc.centered(g, "☆", x + w - 11, by + 5, canPin ? os.fg() : os.sub());
        Tab c = cur;
        if (canPin) os.hit(x + w - 18, by + 1, 16, 16, () -> os.addShortcut(c.url, c.site.title(), c.site.icon()));
        // Page
        int py = by + 19;
        viewH = h - (py - y);
        g.fill(x, py, x + w, y + h, 0xFFFFFFFF);
        os.pushClip(g, x, py, x + w, y + h);
        contentH = cur.site.render(this, os, g, x, py - cur.scroll, w, viewH);
        os.popClip(g);
        if (contentH > viewH) {
            int th = Math.max(10, viewH * viewH / contentH);
            int tyy = py + (viewH - th) * cur.scroll / Math.max(1, contentH - viewH);
            g.fill(x + w - 3, tyy, x + w - 1, tyy + th, 0x80808080);
        }
    }

    private void closeTab(Tab t) {
        int i = tabs.indexOf(t);
        tabs.remove(t);
        if (tabs.isEmpty()) {
            if (os.isEmbedded()) newTab("");
            else os.close(this);
            return;
        }
        if (cur == t) select(tabs.get(Math.max(0, i - 1)));
    }

    @Override
    public void scroll(double d) {
        if (cur != null) cur.scroll = (int) Math.max(0, Math.min(Math.max(0, contentH - viewH), cur.scroll - d * 16));
    }
}
