package com.minephone.client.gui;

import com.minephone.MinePhone;
import com.minephone.client.ClientPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * « Mise à jour logicielle » façon iPhone : à chaque nouvelle version du mod, le téléphone propose (et impose)
 * l'installation de la nouvelle version de MineOS, avec téléchargement, installation sur écran noir, puis
 * la page des nouveautés. Vue une seule fois par version (mémorisée dans les réglages du téléphone).
 */
public final class OsUpdate {
    private OsUpdate() {}

    private static String modVersion;
    private static List<String> news;
    private static int step; // 0 proposition, 1 téléchargement, 2 installation, 3 nouveautés
    private static long t0;
    private static int scroll;

    public static String modVersion() {
        if (modVersion == null) {
            modVersion = net.minecraftforge.fml.ModList.get().getModContainerById(MinePhone.MODID)
                    .map(c -> c.getModInfo().getVersion().toString()).orElse("0.0.0");
        }
        return modVersion;
    }

    /** Version de MineOS affichée (ex. mod 2.20.2 → MineOS 20.2). */
    public static String osVersion() {
        String[] p = modVersion().split("\\.");
        return "MineOS " + (p.length >= 3 ? p[1] + "." + p[2] : modVersion());
    }

    /** Version installée sur ce téléphone (celle qu'il affiche dans Réglages). */
    public static String installed() {
        String s = ClientPhone.settings().getString("osSeen");
        if (s.isEmpty()) return osVersion();
        String[] p = s.split("\\.");
        return "MineOS " + (p.length >= 3 ? p[1] + "." + p[2] : s);
    }

    private static String logged;

    /** Téléphone pas encore à jour : vrai dès que la version du mod (ou ses nouveautés) a changé. */
    public static boolean pending() {
        if (ClientPhone.id == null) return false; // téléphone pas encore reçu du serveur
        String seen = ClientPhone.settings().getString("osSeen");
        boolean p = !seen.equals(modVersion()) || !ClientPhone.settings().getString("osNews").equals(newsKey());
        String l = seen + "|" + p;
        if (!l.equals(logged)) {
            logged = l;
            MinePhone.LOGGER.info("MineOS : installé {} / mod {} → mise à jour {}", seen, modVersion(), p ? "proposée" : "non");
        }
        return p;
    }

    private static String newsKey() {
        return Integer.toHexString(news().hashCode());
    }

    private static List<String> news() {
        if (news != null) return news;
        news = new ArrayList<>();
        try (var in = Minecraft.getInstance().getResourceManager()
                .open(new ResourceLocation(MinePhone.MODID, "nouveautes.txt"));
             var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) if (!l.isBlank()) news.add(l.trim());
        } catch (Exception ignored) {}
        if (news.isEmpty()) news.add("Améliorations et corrections.");
        return news;
    }

    private static void finish() {
        ClientPhone.settings().putString("osSeen", modVersion());
        ClientPhone.settings().putString("osNews", newsKey());
        ClientPhone.saveSettings();
        step = 0;
    }

    public static void render(PhoneScreen os, GuiGraphics g, int x, int y, int w, int h) {
        var font = Ui.font();
        long now = System.currentTimeMillis();
        int top = y + 22;
        if (step == 2) {
            // Installation : écran noir, logo, barre de progression
            g.fill(x, y, x + w, y + h, 0xFF000000);
            float p = Math.min(1f, (now - t0) / 7000f);
            int cx = x + w / 2, cy = y + h / 2 - 20;
            Ui.circle(g, cx, cy, 14, 0xFFFFFFFF);
            Ui.circle(g, cx + 6, cy - 8, 6, 0xFF000000);
            g.fill(cx - 2, cy - 22, cx + 3, cy - 15, 0xFFFFFFFF);
            int bw = w / 2, bx = cx - bw / 2, by = cy + 40;
            Ui.roundRect(g, bx, by, bw, 4, 2, 0xFF3A3A3C);
            Ui.roundRect(g, bx, by, Math.max(4, (int) (bw * p)), 4, 2, 0xFFFFFFFF);
            if (p >= 1) {
                step = 3;
                scroll = 0;
            }
            return;
        }
        g.fill(x, y, x + w, y + h, Ui.bg());
        int fg = Ui.fg(), sub = Ui.sub();
        if (step == 3) {
            Ui.scaled(g, "§lNouveautés", x + 10, top, 1.4f, fg, false);
            Ui.scaled(g, osVersion(), x + 10, top + 16, 0.8f, sub, false);
            int ly = top + 30 - scroll;
            os.pushClip(g, x, top + 28, x + w, y + h - 40);
            for (String l : news()) {
                boolean bullet = l.startsWith("-");
                String t = bullet ? l.substring(1).trim() : l;
                List<String> lines = Ui.wrap(font, t, (int) ((w - 30) / 0.75f));
                if (bullet) Ui.circle(g, x + 13, ly + 3, 2, Ui.BLUE);
                for (String s : lines) {
                    Ui.scaled(g, bullet ? s : "§l" + s, x + (bullet ? 20 : 10), ly, 0.75f, fg, false);
                    ly += 9;
                }
                ly += 4;
            }
            os.popClip(g);
            int total = ly + scroll - (top + 30), view = h - 40 - 58;
            if (total > view) {
                os.hit(x, top + 28, w, 30, () -> scroll = Math.max(0, scroll - 30));
                os.hit(x, y + h - 70, w, 30, () -> scroll = Math.min(total - view, scroll + 30));
            }
            Ui.roundRect(g, x + 10, y + h - 34, w - 20, 20, 10, Ui.BLUE);
            Ui.centered(g, "§lContinuer", x + w / 2, y + h - 28, 0xFFFFFFFF);
            os.hit(x + 10, y + h - 34, w - 20, 20, OsUpdate::finish);
            return;
        }
        // Page « Mise à jour logicielle »
        Ui.scaled(g, "§lMise à jour logicielle", x + w / 2f, top, 0.9f, fg, true);
        int cy = top + 22;
        Ui.roundRect(g, x + 8, cy, w - 16, 112, 10, Ui.card());
        // Icône (engrenage stylisé)
        Ui.roundRect(g, x + 16, cy + 8, 26, 26, 7, 0xFF8E8E93);
        Ui.circle(g, x + 29, cy + 21, 8, 0xFFE5E5EA);
        Ui.circle(g, x + 29, cy + 21, 4, 0xFF8E8E93);
        float ts = Math.min(0.8f, (w - 60) / (float) font.width("§lNouvelle mise à jour"));
        Ui.scaled(g, "§lNouvelle mise à jour", x + 48, cy + 9, ts, fg, false);
        Ui.scaled(g, osVersion(), x + 48, cy + 19, 0.75f, fg, false);
        Ui.scaled(g, "La Papeterie · 1,4 Go", x + 48, cy + 28, 0.6f, sub, false);
        int ly = cy + 42;
        int n = 0;
        outer:
        for (String l : news()) {
            String t = l.startsWith("-") ? "• " + l.substring(1).trim() : l;
            for (String s : Ui.wrap(font, t, (int) ((w - 32) / 0.6f))) {
                if (n >= 6) break outer;
                Ui.scaled(g, s, x + 16, ly, 0.6f, fg, false);
                ly += 8;
                n++;
            }
        }
        Ui.scaled(g, "Mise à jour requise pour utiliser le téléphone.", x + 16, cy + 100, 0.55f, sub, false);
        int by = cy + 122;
        if (step == 0) {
            Ui.roundRect(g, x + 10, by, w - 20, 20, 10, Ui.BLUE);
            float bs = Math.min(0.85f, (w - 36) / (float) font.width("§lTélécharger et installer"));
            Ui.scaled(g, "§lTélécharger et installer", x + w / 2f, by + 10 - 4 * bs, bs, 0xFFFFFFFF, true);
            os.hit(x + 10, by, w - 20, 20, () -> {
                step = 1;
                t0 = System.currentTimeMillis();
            });
        } else {
            float p = Math.min(1f, (now - t0) / 6000f);
            Ui.roundRect(g, x + 10, by + 4, w - 20, 5, 2, Ui.dark() ? 0xFF3A3A3C : 0xFFD1D1D6);
            Ui.roundRect(g, x + 10, by + 4, Math.max(5, (int) ((w - 20) * p)), 5, 2, Ui.BLUE);
            String st = p < 0.85f ? String.format("Téléchargement… %.1f Go sur 1,4 Go", 1.4f * p).replace('.', ',')
                    : "Préparation de la mise à jour…";
            Ui.scaled(g, st, x + w / 2f, by + 14, 0.65f, sub, true);
            if (p >= 1) {
                step = 2;
                t0 = System.currentTimeMillis();
            }
        }
    }
}
