package com.minephone.client.pc;

import com.minephone.client.pc.sites.Sites;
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

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (cur == null) newTab(start);
        // Onglets
        g.fill(x, y, x + w, y + 16, os.dark() ? 0xFF1C1C1C : 0xFFE8E8E8);
        int tw = Math.max(40, Math.min(130, (w - 24) / Math.max(1, tabs.size())));
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            int tx = x + 4 + i * tw;
            boolean sel = t == cur;
            Pc.round(g, tx, y + 2, tw - 2, 14, 4, sel ? os.winBg() : (os.dark() ? 0xFF2A2A2A : 0xFFDADADA));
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
        String[] nav = {"←", "→", "⟳", "⌂"};
        for (int i = 0; i < 4; i++) {
            int bx = x + 4 + i * 14;
            boolean enabled = i == 0 ? !cur.back.isEmpty() : i != 1 || !cur.fwd.isEmpty();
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
