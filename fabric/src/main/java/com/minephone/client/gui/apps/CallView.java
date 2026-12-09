package com.minephone.client.gui.apps;

import com.minephone.MinePhone;
import com.minephone.client.ClientPhone;
import com.minephone.client.VoiceClient;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import com.minephone.item.PhoneItem;
import com.minephone.network.Net;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Écran d'appel : entrant, sortant, en cours. Appel audio ou FaceTime : en FaceTime, la « caméra frontale »
 * montre le correspondant de face, son téléphone à la main, et soi-même en vignette.
 */
public class CallView extends App {
    private static RemotePlayer peerModel;
    private static UUID peerId;

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        String st = ClientPhone.callState;
        boolean video = ClientPhone.callFt && !st.equals("in");
        if (video) renderVideo(g, st, pt);
        else renderAudio(g, st);
        if (ClientPhone.ftAsked && st.equals("active") && !ClientPhone.callFt) renderFtAsk(g);
        if (!st.equals("in")) {
            Ui.text(g, "‹ Réduire", x + 6, y + TOP + 4, video ? 0xFFFFFFFF : Ui.BLUE);
            os.hit(x, y + TOP, 60, 14, os::hideCall);
        }
    }

    // ------------------------------------------------------------ audio

    private void renderAudio(GuiGraphics g, String st) {
        String num = ClientPhone.callNum;
        String name = ClientPhone.callName();
        int hue = name.isEmpty() ? 0 : Math.abs(name.hashCode());
        int top = 0xFF000000 | ((0x30 + hue % 0x30) << 16) | ((0x30 + (hue >> 8) % 0x28) << 8) | (0x48 + (hue >> 16) % 0x30);
        g.fillGradient(x, y, x + w, y + h, top, 0xFF08080A);
        int cx = x + w / 2;
        // Avatar, avec des ondes pendant que ça sonne
        int ay = y + 66;
        if (!st.equals("active")) {
            float t = (System.currentTimeMillis() % 1600) / 1600f;
            int a = (int) ((1 - t) * 0x50);
            Ui.circle(g, cx, ay, (int) (26 + t * 14), (a << 24) | 0xFFFFFF);
        }
        if (ClientPhone.contactPics.getLong(num) > 0) MessagesApp.contactAvatar(g, num, name, cx - 24, ay - 24, 48);
        else {
            Ui.circle(g, cx, ay, 24, 0xFF8E8E93);
            String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            Ui.scaled(g, ini, cx, ay - 9, 2.2f, 0xFFFFFFFF, true);
        }
        Ui.scaled(g, Ui.clip(font, name, (int) ((w - 16) / 1.5f)), cx, ay + 34, 1.5f, 0xFFFFFFFF, true);
        String sub = switch (st) {
            case "in" -> ClientPhone.callFt ? "FaceTime vidéo…" : ClientPhone.callLabel.isEmpty() ? "Appel audio MinePhone…" : "Appel de groupe…";
            case "out" -> ClientPhone.callFt ? "FaceTime…" : "Appel…";
            default -> Ui.duration(System.currentTimeMillis() - ClientPhone.callSince);
        };
        Ui.centered(g, sub, cx, ay + 50, 0xFFC8C8CC);
        if (st.equals("active") && !ClientPhone.callLabel.isEmpty())
            Ui.scaled(g, ClientPhone.callPeople + " participant" + (ClientPhone.callPeople > 1 ? "s" : ""), cx, ay + 62, 0.8f, 0xFFC8C8CC, true);
        else if (st.equals("active") && !ClientPhone.callSvc && !VoiceClient.micError.isEmpty())
            Ui.scaled(g, VoiceClient.micError, cx, ay + 62, 0.8f, Ui.RED, true);

        int bs = Math.min(32, w / 5);
        int by = y + h - bs - 30;
        if (st.equals("in")) {
            round(g, x + w / 4, by, bs, Ui.RED, "✆", "Refuser", () -> ClientPhone.send("call_hangup"));
            round(g, x + w * 3 / 4, by, bs, Ui.GREEN, ClientPhone.callFt ? "▶" : "✆", "Accepter", () -> ClientPhone.send("call_answer"));
            return;
        }
        if (st.equals("active")) {
            // Panneau de commandes en verre
            int py = by - bs - 34;
            Ui.roundRect(g, x + 8, py - 8, w - 16, bs + 30, 10, 0x30FFFFFF);
            boolean solo = ClientPhone.callLabel.isEmpty();
            int n = solo ? 3 : 2;
            int[] cols = new int[n];
            for (int i = 0; i < n; i++) cols[i] = x + 8 + (w - 16) * (2 * i + 1) / (2 * n);
            int i = 0;
            round(g, cols[i++], py, bs, VoiceClient.muted ? 0xFFFFFFFF : 0x40FFFFFF, "✕",
                    VoiceClient.muted ? "Muet activé" : "Muet", () -> VoiceClient.muted = !VoiceClient.muted);
            if (solo) round(g, cols[i++], py, bs, 0x40FFFFFF, "▶", "FaceTime", () -> ft("ask"));
            round(g, cols[i], py, bs, VoiceClient.speaker ? 0xFFFFFFFF : 0x40FFFFFF, "◀)", "Haut-parleur", CallView::toggleSpeaker);
            if (!ClientPhone.callSvc) {
                int lv = (int) Math.min(10, VoiceClient.level * 40);
                for (int k = 0; k < 10; k++)
                    g.fill(cx - 25 + k * 5, by - 12, cx - 22 + k * 5, by - 8, k < lv ? Ui.GREEN : 0x30FFFFFF);
            }
        }
        round(g, cx, by, bs, Ui.RED, "✆", "Raccrocher", () -> ClientPhone.send("call_hangup"));
    }

    // ------------------------------------------------------------ FaceTime

    private void renderVideo(GuiGraphics g, String st, float pt) {
        var mc = Minecraft.getInstance();
        int vy = y, vh = h;
        // Fond de « pièce » : ciel et sol flous derrière la personne
        g.fillGradient(x, vy, x + w, vy + vh * 2 / 3, 0xFF6E8FB8, 0xFFB9C9DA);
        g.fillGradient(x, vy + vh * 2 / 3, x + w, vy + vh, 0xFF8C7A62, 0xFF4E4234);
        AbstractClientPlayer main = st.equals("active") ? peer() : mc.player;
        os.pushClip(g, x, vy, x + w, vy + vh);
        if (main != null) camera(g, main, x + w / 2, vy + 12, vh * 0.42f, pt);
        else Ui.centered(g, "Connexion vidéo…", x + w / 2, vy + vh / 2, 0xFFFFFFFF);
        os.popClip(g);
        // Bandeau du haut
        g.fillGradient(x, vy, x + w, vy + 56, 0xA0000000, 0x00000000);
        Ui.scaled(g, Ui.clip(font, ClientPhone.callName(), (int) ((w - 70) / 1.2f)), x + 8, y + TOP + 18, 1.2f, 0xFFFFFFFF, false);
        String sub = st.equals("active") ? "FaceTime · " + Ui.duration(System.currentTimeMillis() - ClientPhone.callSince) : "FaceTime…";
        Ui.scaled(g, sub, x + 8, y + TOP + 31, 0.75f, 0xFFE0E0E0, false);
        // Vignette : soi-même
        if (st.equals("active") && mc.player != null) {
            int pw = w / 3, ph = pw * 4 / 3, px = x + w - pw - 6, py = y + TOP + 4;
            Ui.roundRect(g, px - 1, py - 1, pw + 2, ph + 2, 6, 0xFFFFFFFF);
            g.fillGradient(px, py, px + pw, py + ph, 0xFF7E9CC4, 0xFF4E4234);
            os.pushClip(g, px, py, px + pw, py + ph);
            camera(g, mc.player, px + pw / 2, py + 4, ph * 0.42f, pt);
            os.popClip(g);
        }
        // Barre de commandes
        int bs = Math.min(28, w / 6);
        int by = y + h - bs - 26;
        g.fillGradient(x, by - 14, x + w, y + h, 0x00000000, 0xC0000000);
        if (st.equals("active")) {
            int[] cols = {x + w / 8, x + w * 3 / 8, x + w * 5 / 8, x + w * 7 / 8};
            round(g, cols[0], by, bs, VoiceClient.muted ? 0xFFFFFFFF : 0x50FFFFFF, "✕", "Muet", () -> VoiceClient.muted = !VoiceClient.muted);
            round(g, cols[1], by, bs, 0x50FFFFFF, "▣", "Caméra off", () -> ft("off"));
            round(g, cols[2], by, bs, VoiceClient.speaker ? 0xFFFFFFFF : 0x50FFFFFF, "◀)", "H.-parleur", CallView::toggleSpeaker);
            round(g, cols[3], by, bs, Ui.RED, "✆", "Fin", () -> ClientPhone.send("call_hangup"));
        } else round(g, x + w / 2, by, bs, Ui.RED, "✆", "Annuler", () -> ClientPhone.send("call_hangup"));
    }

    /** Le joueur vu par la caméra frontale : cadré buste, de face, téléphone à la main. */
    private static void camera(GuiGraphics g, AbstractClientPlayer p, int cx, int headTop, float scale, float pt) {
        int s = Math.max(8, (int) scale);
        // Les pieds tombent hors du cadre : on ne garde que la tête et le buste.
        int feet = headTop + (int) (s * 1.95f);
        float sway = (float) Math.sin((System.currentTimeMillis() % 6000) / 6000.0 * Math.PI * 2) * 3;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, feet, s, sway, -4, p);
    }

    /** Modèle du correspondant : son skin (liste des joueurs), même s'il est loin ; il tient son téléphone. */
    private static AbstractClientPlayer peer() {
        var mc = Minecraft.getInstance();
        UUID id = ClientPhone.callPeer;
        if (id == null || mc.level == null || mc.getConnection() == null) return null;
        if (peerModel == null || !id.equals(peerId) || peerModel.level() != mc.level) {
            var info = mc.getConnection().getPlayerInfo(id);
            GameProfile gp = info != null ? info.getProfile() : new GameProfile(id, ClientPhone.callName());
            peerModel = new RemotePlayer(mc.level, gp);
            peerId = id;
            peerModel.setItemInHand(InteractionHand.MAIN_HAND, phoneStack());
        }
        // Gestes : posture et main reprises du vrai joueur s'il est chargé
        var real = mc.level.getPlayerByUUID(id);
        peerModel.tickCount = mc.player == null ? 0 : mc.player.tickCount;
        if (real != null) peerModel.setShiftKeyDown(real.isShiftKeyDown());
        return peerModel;
    }

    private static ItemStack phoneStack() {
        var p = Minecraft.getInstance().player;
        if (p != null) {
            if (p.getMainHandItem().getItem() instanceof PhoneItem) return p.getMainHandItem().copy();
            if (p.getOffhandItem().getItem() instanceof PhoneItem) return p.getOffhandItem().copy();
        }
        return new ItemStack(MinePhone.PHONES.get(0).get());
    }

    // ------------------------------------------------------------ demande FaceTime

    private void renderFtAsk(GuiGraphics g) {
        int bw = w - 20, bh = 58, bx = x + 10, by = y + TOP + 20;
        Ui.roundRect(g, bx, by, bw, bh, 10, 0xF0202024);
        Ui.scaled(g, "FaceTime", bx + 10, by + 7, 0.8f, Ui.GREEN, false);
        Ui.scaled(g, Ui.clip(font, ClientPhone.callName() + " veut passer en vidéo", (int) ((bw - 20) / 0.85f)), bx + 10, by + 18, 0.85f, 0xFFFFFFFF, false);
        int half = (bw - 30) / 2;
        Ui.roundRect(g, bx + 10, by + 34, half, 16, 8, 0xFF3A3A3E);
        Ui.centered(g, "Refuser", bx + 10 + half / 2, by + 38, 0xFFFFFFFF);
        os.hit(bx + 10, by + 34, half, 16, () -> ft("no"));
        Ui.roundRect(g, bx + 20 + half, by + 34, half, 16, 8, Ui.GREEN);
        Ui.centered(g, "Accepter", bx + 20 + half + half / 2, by + 38, 0xFFFFFFFF);
        os.hit(bx + 20 + half, by + 34, half, 16, () -> ft("yes"));
    }

    private static void ft(String what) {
        if (what.equals("yes") || what.equals("no")) ClientPhone.ftAsked = false;
        if (what.equals("ask")) ClientPhone.notify("phone", "FaceTime", "Demande envoyée à " + ClientPhone.callName());
        CompoundTag t = ClientPhone.action("call_ft");
        t.putString("w", what);
        Net.toServer(t);
    }

    private static void toggleSpeaker() {
        VoiceClient.speaker = !VoiceClient.speaker;
        com.minephone.client.ClientBt.speakerChanged();
    }

    private void round(GuiGraphics g, int cx, int ty, int s, int color, String glyph, String label, Runnable r) {
        Ui.circle(g, cx, ty + s / 2, s / 2, color);
        boolean darkGlyph = (color & 0xFFFFFF) == 0xFFFFFF && (color >>> 24) == 0xFF;
        Ui.scaled(g, glyph, cx, ty + s / 2f - 6, 1.3f, darkGlyph ? 0xFF000000 : 0xFFFFFFFF, true);
        Ui.scaled(g, label, cx, ty + s + 4, 0.75f, 0xFFFFFFFF, true);
        os.hit(cx - s / 2, ty, s, s, r);
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
