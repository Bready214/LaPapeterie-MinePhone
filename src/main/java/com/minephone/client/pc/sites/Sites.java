package com.minephone.client.pc.sites;

import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Annuaire des sites internes et petits outils de mise en page web. */
public final class Sites {
    public record Entry(String host, String name, String desc, String icon) {}

    public static final List<Entry> ALL = List.of(
            new Entry("minemail.fr", "MineMail", "Ta boîte mail et ton compte MineConnect", "mail"),
            new Entry("minegram.com", "MineGram", "Photos et stories de tes amis", "minegram"),
            new Entry("ants.gouv.fr", "ANTS", "Agence Nationale des Titres Sécurisés : amendes, permis, titres", "gov"),
            new Entry("info.gouv.fr", "Info.gouv", "Tes papiers d'identité : créer et consulter ta carte d'identité", "gov"),
            new Entry("creditcraft.fr", "CréditCraft", "Ta banque en ligne : solde, IBAN, virements", "bank"));

    private Sites() {}

    public static String normalize(String u) {
        u = u.trim();
        if (u.isEmpty()) return "";
        String low = u.toLowerCase();
        if (low.startsWith("https://")) low = low.substring(8);
        if (low.startsWith("http://")) low = low.substring(7);
        if (low.startsWith("www.")) low = low.substring(4);
        if (low.endsWith("/")) low = low.substring(0, low.length() - 1);
        if (low.matches("\\d+\\.\\d+\\.\\d+\\.\\d+(/.*)?")) return low;
        if (!low.contains(".") || low.contains(" ")) return "recherche?q=" + u.trim();
        return low;
    }

    public static BrowserWin.Site resolve(String url, ComputerScreen os) {
        String host = url.contains("/") ? url.substring(0, url.indexOf('/')) : url;
        if (url.isEmpty()) return new HomeSite();
        if (os != null && !os.online) return new OfflineSite();
        if (host.equals("192.1.1.18")) return new BoxSite();
        if (url.startsWith("recherche?q=")) return new SearchSite(url.substring(12));
        return switch (host) {
            case "minegram.com" -> new GramSite();
            case "minemail.fr" -> new MailSite();
            case "ants.gouv.fr" -> new AntsSite();
            case "info.gouv.fr" -> new GouvSite();
            case "creditcraft.fr" -> new BankSite();
            default -> new NotFoundSite(url);
        };
    }

    // ---------- Mise en page ----------

    public static final int TEXT = 0xFF1B1B1B, GRAY = 0xFF6B6B6B, LINE = 0xFFE3E3E3;

    /** Paragraphe qui revient à la ligne ; renvoie le y suivant. */
    public static int para(GuiGraphics g, String s, int x, int y, int w, int color) {
        for (String l : Pc.wrap(s, w)) {
            Pc.text(g, l, x, y, color);
            y += 10;
        }
        return y;
    }

    public static void title(GuiGraphics g, String s, int x, int y, float scale, int color) {
        Pc.scaled(g, s, x, y, scale, color);
    }

    public static void link(ComputerScreen os, GuiGraphics g, BrowserWin b, String label, String url, int x, int y, int color) {
        Pc.text(g, "§n" + label, x, y, color);
        os.hit(x, y - 1, Pc.font().width(label), 10, () -> b.go(url));
    }

    public static void box(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x, y, x + w, y + h, bg);
        if (border != 0) {
            g.fill(x, y, x + w, y + 1, border);
            g.fill(x, y + h - 1, x + w, y + h, border);
            g.fill(x, y, x + 1, y + h, border);
            g.fill(x + w - 1, y, x + w, y + h, border);
        }
    }

    public static void btn(ComputerScreen os, GuiGraphics g, String label, int x, int y, int w, int h, int bg, int fg, Runnable r) {
        Pc.round(g, x, y, w, h, 3, bg);
        Pc.centered(g, Pc.clip(label, w - 4), x + w / 2, y + (h - 8) / 2, fg);
        os.hit(x, y, w, h, r);
    }

    /** Petite icône de site (dans les tuiles). */
    public static void siteIcon(GuiGraphics g, String icon, int x, int y, int s) {
        if (icon.equals("minegram")) com.minephone.client.gui.Apps.drawIcon(g, "minegram", x, y, s);
        else Pc.icon(g, icon, x, y, s);
    }

    // ---------- Pages simples ----------

    static class HomeSite implements BrowserWin.Site {
        private final com.minephone.client.pc.PcField search = new com.minephone.client.pc.PcField("Rechercher sur le web").max(100);

        public String title() {
            return "Nouvel onglet";
        }

        public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
            g.fillGradient(x, y, x + w, y + Math.max(viewH, 200), 0xFFEAF2FF, 0xFFFFFFFF);
            int cx = x + w / 2;
            Pc.scaled(g, "MineSearch", cx - Pc.font().width("MineSearch"), y + 24, 2f, 0xFF0067C0);
            search.onEnter = v -> b.go(v);
            int sw = Math.min(260, w - 40);
            search.render(os, g, cx - sw / 2, y + 50, sw, 16);
            int tw = 70, n = ALL.size(), tx = cx - (n * (tw + 8) - 8) / 2;
            for (int i = 0; i < n; i++) {
                Entry e = ALL.get(i);
                int bx = tx + i * (tw + 8), by = y + 82;
                Pc.round(g, bx, by, tw, 50, 6, 0xFFFFFFFF);
                box(g, bx, by, tw, 50, 0, LINE);
                siteIcon(g, e.icon(), bx + tw / 2 - 9, by + 8, 18);
                Pc.centered(g, Pc.clip(e.name(), tw - 4), bx + tw / 2, by + 34, TEXT);
                os.hit(bx, by, tw, 50, () -> b.go(e.host()));
            }
            return 200;
        }
    }

    static class OfflineSite implements BrowserWin.Site {
        public String title() {
            return "Pas de connexion";
        }

        public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
            int cy = y + 30;
            Pc.scaled(g, "Vous n'êtes pas connecté", x + 20, cy, 1.3f, TEXT);
            cy += 22;
            cy = para(g, "Ce PC n'est relié à aucune box. Connecte-toi au Wi-Fi : Paramètres › Réseau et Internet, choisis le réseau "
                    + "de ta box et saisis la clé écrite sur son étiquette (clic droit sur la box).", x + 20, cy, w - 40, GRAY) + 8;
            btn(os, g, "Ouvrir les paramètres réseau", x + 20, cy, 150, 16, 0xFF0067C0, 0xFFFFFFFF, () -> os.openApp("network"));
            return cy - y + 30;
        }
    }

    static class SearchSite implements BrowserWin.Site {
        private final String q;

        SearchSite(String q) {
            this.q = q;
        }

        public String title() {
            return q + " - MineSearch";
        }

        public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
            int cy = y + 10;
            Pc.scaled(g, "MineSearch", x + 12, cy, 1.4f, 0xFF0067C0);
            cy += 20;
            Pc.text(g, "Résultats pour « " + q + " »", x + 12, cy, GRAY);
            cy += 16;
            String ql = q.toLowerCase();
            int found = 0;
            for (Entry e : ALL) {
                boolean match = e.name().toLowerCase().contains(ql) || e.desc().toLowerCase().contains(ql) || e.host().contains(ql)
                        || ql.contains(e.name().toLowerCase());
                for (String word : ql.split(" ")) if (word.length() > 2 && (e.desc().toLowerCase().contains(word))) match = true;
                if (!match) continue;
                found++;
                Pc.scaled(g, "https://" + e.host(), x + 12, cy, 0.7f, 0xFF0E6E2E);
                link(os, g, b, e.name(), e.host(), x + 12, cy + 8, 0xFF1A0DAB);
                cy = para(g, e.desc(), x + 12, cy + 20, w - 30, GRAY) + 8;
            }
            if (found == 0) {
                cy = para(g, "Aucun résultat. Sites disponibles :", x + 12, cy, w - 30, TEXT) + 4;
                for (Entry e : ALL) {
                    link(os, g, b, e.name() + " (" + e.host() + ")", e.host(), x + 16, cy, 0xFF1A0DAB);
                    cy += 12;
                }
            }
            return cy - y + 10;
        }
    }

    static class NotFoundSite implements BrowserWin.Site {
        private final String url;

        NotFoundSite(String url) {
            this.url = url;
        }

        public String title() {
            return url;
        }

        public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
            int cy = y + 30;
            Pc.scaled(g, "Hmmm… impossible d'atteindre cette page", x + 20, cy, 1.2f, TEXT);
            cy += 20;
            cy = para(g, "Vérifie l'orthographe de " + url + ". Sites disponibles sur le réseau :", x + 20, cy, w - 40, GRAY) + 6;
            for (Entry e : ALL) {
                link(os, g, b, e.host(), e.host(), x + 24, cy, 0xFF1A0DAB);
                cy += 12;
            }
            return cy - y + 10;
        }
    }
}
