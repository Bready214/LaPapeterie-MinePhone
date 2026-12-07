package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.Lumi;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

/** Appli Lumi : l'orbe, le bouton pour parler, l'activation de « Lumi » et des exemples. */
public class LumiApp extends App {
    private static final String[] EXAMPLES = {
            "« Lumi, appelle Paul »",
            "« Lumi, envoie un message à Léa : j'arrive »",
            "« Lumi, mets Daft Punk »",
            "« Lumi, emmène-moi à la mairie »",
            "« Lumi, monte le son » / « baisse le son »",
            "« Lumi ? » … « Oui ? »"};

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Ui.roundRectV(g, x, y, w, h, 0, 0xFF140A2E, 0xFF05050C);
        int top = y + TOP + 6;
        Ui.scaled(g, "§lLumi", x + w / 2f, top, 1.4f, 0xFFFFFFFF, true);
        String st = Lumi.state;
        long t = System.currentTimeMillis();
        int cx = x + w / 2, cy = top + 60;
        float p = st.equals("listening") ? 1 + Lumi.level * 1.5f + (float) Math.sin(t / 140.0) * 0.08f
                : st.equals("speaking") ? 1 + (float) Math.abs(Math.sin(t / 90.0)) * 0.15f : 1 + (float) Math.sin(t / 600.0) * 0.04f;
        int r = (int) (26 * p);
        Ui.circle(g, cx, cy, r + 6, 0x307A5CFF);
        Ui.circle(g, cx, cy, r, 0xFF7A5CFF);
        Ui.circle(g, cx - 3, cy - 3, (int) (r * 0.75f), 0xFF34C8FF);
        Ui.circle(g, cx + 4, cy + 3, (int) (r * 0.45f), 0xFFFF5CC8);
        Ui.circle(g, cx, cy, (int) (r * 0.2f), 0xFFFFFFFF);
        os.hit(cx - 34, cy - 34, 68, 68, Lumi::talk);
        String label = switch (st) {
            case "loading" -> "Préparation…";
            case "listening" -> "Je t'écoute…";
            case "thinking" -> "…";
            case "speaking" -> "";
            case "error" -> Lumi.error;
            default -> Lumi.enabled() ? "Dis « Lumi » ou touche l'orbe" : "Touche l'orbe pour parler";
        };
        int ly = cy + 40;
        for (String l : Ui.wrap(font, label, (int) ((w - 20) / 0.75f))) {
            Ui.scaled(g, l, x + w / 2f, ly, 0.75f, 0xFFB8B8D0, true);
            ly += 9;
        }
        if (!Lumi.heard.isEmpty()) {
            for (String l : Ui.wrap(font, "« " + Lumi.heard + " »", (int) ((w - 20) / 0.7f))) {
                Ui.scaled(g, l, x + w / 2f, ly, 0.7f, 0xFF8E8EA8, true);
                ly += 8;
            }
        }
        if (!Lumi.answer.isEmpty() && !st.equals("listening") && !st.equals("error")) {
            ly += 3;
            int limit = y + h - 30 - EXAMPLES.length * 11 - 26 - 10;
            for (String l : Ui.wrap(font, Lumi.answer, (int) ((w - 20) / 0.7f))) {
                if (ly > limit) break;
                Ui.scaled(g, l, x + w / 2f, ly, 0.7f, 0xFFFFFFFF, true);
                ly += 8;
            }
        }
        // Activation de « Lumi »
        int by = y + h - 30 - EXAMPLES.length * 11 - 26;
        Ui.roundRect(g, x + 8, by, w - 16, 20, 8, 0x40FFFFFF);
        Ui.scaled(g, "Écouter « Lumi »", x + 14, by + 7, 0.75f, 0xFFFFFFFF, false);
        boolean on = Lumi.enabled();
        int tx = x + w - 34;
        Ui.roundRect(g, tx, by + 4, 22, 12, 6, on ? 0xFF34C759 : 0xFF3A3A3C);
        Ui.circle(g, on ? tx + 16 : tx + 6, by + 10, 5, 0xFFFFFFFF);
        os.hit(x + 8, by, w - 16, 20, () -> {
            ClientPhone.settings().putBoolean("lumiOff", on);
            ClientPhone.saveSettings();
        });
        int ey = by + 26;
        Ui.scaled(g, "§lEssaie :", x + 10, ey, 0.7f, 0xFFB8B8D0, false);
        ey += 9;
        for (String e : EXAMPLES) {
            for (String l : Ui.wrap(font, e, (int) ((w - 20) / 0.6f))) {
                Ui.scaled(g, l, x + 10, ey, 0.6f, 0xFF9A9AB8, false);
                ey += 7;
            }
            ey += 2;
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
