package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.VoiceClient;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

/** Écran d'appel : entrant (accepter/refuser), sortant, en cours (muet, haut-parleur, raccrocher). */
public class CallView extends App {
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(x, y, x + w, y + h, 0xFF3A3A40, 0xFF0E0E10);
        String st = ClientPhone.callState;
        String num = ClientPhone.callNum;
        String name = ClientPhone.callName();
        int cx = x + w / 2;
        // Avatar
        if (ClientPhone.contactPics.getLong(num) > 0) MessagesApp.contactAvatar(g, num, name, cx - 20, y + 38, 40, 0xFF36363C);
        else {
            Ui.circle(g, cx, y + 58, 20, 0xFF8E8E93);
            String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            Ui.scaled(g, ini, cx, y + 50, 2f, 0xFFFFFFFF, true);
        }
        Ui.scaled(g, Ui.clip(font, name, (int) ((w - 16) / 1.4f)), cx, y + 86, 1.4f, 0xFFFFFFFF, true);
        String sub = switch (st) {
            case "in" -> ClientPhone.callLabel.isEmpty() ? "Appel MinePhone…" : "Appel de groupe…";
            case "out" -> "Appel…";
            default -> Ui.duration(System.currentTimeMillis() - ClientPhone.callSince);
        };
        Ui.centered(g, sub, cx, y + 102, 0xFFC8C8CC);
        if (st.equals("active") && !ClientPhone.callLabel.isEmpty())
            Ui.centered(g, ClientPhone.callPeople + " participant" + (ClientPhone.callPeople > 1 ? "s" : ""), cx, y + 114, 0xFFC8C8CC);
        if (st.equals("active") && ClientPhone.callSvc)
            Ui.scaled(g, "Voix : Simple Voice Chat", cx, y + 126, 0.7f, 0xFF8E8E93, true);
        else if (st.equals("active") && !VoiceClient.micError.isEmpty()) Ui.centered(g, VoiceClient.micError, cx, y + 114, Ui.RED);

        int bs = Math.min(34, w / 5);
        int by = y + h - bs - 30;
        if (st.equals("in")) {
            round(g, x + w / 4, by, bs, Ui.RED, "✆", "Refuser", () -> ClientPhone.send("call_hangup"));
            round(g, x + w * 3 / 4, by, bs, Ui.GREEN, "✆", "Accepter", () -> ClientPhone.send("call_answer"));
        } else {
            if (st.equals("active") && !ClientPhone.callSvc) {
                int ry = by - bs - 28;
                round(g, x + w / 4, ry, bs, VoiceClient.muted ? 0xFFFFFFFF : 0x50FFFFFF, "✕",
                        VoiceClient.muted ? "Muet activé" : "Muet", () -> VoiceClient.muted = !VoiceClient.muted);
                round(g, x + w * 3 / 4, ry, bs, VoiceClient.speaker ? 0xFFFFFFFF : 0x50FFFFFF, "◀)",
                        "Haut-parleur", () -> VoiceClient.speaker = !VoiceClient.speaker);
                // Niveau du micro
                int lv = (int) Math.min(10, VoiceClient.level * 40);
                for (int i = 0; i < 10; i++)
                    g.fill(cx - 25 + i * 5, ry + bs / 2 - 2, cx - 22 + i * 5, ry + bs / 2 + 2, i < lv ? Ui.GREEN : 0x40FFFFFF);
            }
            round(g, cx, by, bs, Ui.RED, "✆", "Raccrocher", () -> ClientPhone.send("call_hangup"));
        }
        if (!st.equals("in")) {
            Ui.text(g, "‹ Réduire", x + 6, y + TOP + 4, Ui.BLUE);
            os.hit(x, y + TOP, 60, 14, os::hideCall);
        }
    }

    private void round(GuiGraphics g, int cx, int ty, int s, int color, String glyph, String label, Runnable r) {
        Ui.circle(g, cx, ty + s / 2, s / 2, color);
        boolean darkGlyph = (color & 0xFFFFFF) == 0xFFFFFF && (color >>> 24) == 0xFF;
        Ui.scaled(g, glyph, cx, ty + s / 2f - 6, 1.4f, darkGlyph ? 0xFF000000 : 0xFFFFFFFF, true);
        Ui.scaled(g, label, cx, ty + s + 4, 0.8f, 0xFFFFFFFF, true);
        os.hit(cx - s / 2, ty, s, s, r);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
