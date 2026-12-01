package com.minephone.client.pc.sites;

import com.minephone.client.ClientWifi;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Interface d'administration de la box (http://192.1.1.18) : connexion, nom du réseau, clé, identifiants. */
public class BoxSite implements BrowserWin.Site {
    private static final int ORANGE = 0xFFE8590C, DARK = 0xFF26272B;
    private final PcField id = new PcField("Identifiant").max(24), pass = new PcField("Mot de passe").max(24);
    private final PcField ssid = new PcField("Nom du réseau (SSID)").max(24), key = new PcField("Clé Wi-Fi").max(40),
            newId = new PcField("Nouvel identifiant").max(24), newPass = new PcField("Nouveau mot de passe").max(24);
    private boolean logged, filled;
    private String credId = "", credPass = "";
    private long seenAt;

    public String title() {
        return "MineBox - Administration";
    }

    private void login(ComputerScreen os) {
        credId = id.value;
        credPass = pass.value;
        request(os, "info");
    }

    private void request(ComputerScreen os, String op) {
        CompoundTag t = new CompoundTag();
        t.putLong("pc", os.pos.asLong());
        t.putString("id", credId);
        t.putString("pass", credPass);
        t.putString("op", op);
        if (op.equals("set")) {
            t.putString("ssid", ssid.value);
            t.putString("key", key.value);
            t.putString("newId", newId.value);
            t.putString("newPass", newPass.value);
        }
        seenAt = ClientWifi.boxAt;
        ClientWifi.send("box_admin", t);
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        CompoundTag info = ClientWifi.box;
        boolean fresh = ClientWifi.boxAt > seenAt;
        if (fresh && !info.contains("err") && info.contains("ssid")) {
            if (!logged || info.contains("ok")) {
                logged = true;
                // identifiants éventuellement changés
                credId = info.getString("id");
                credPass = info.getString("pass");
                newId.value = "";
                newPass.value = "";
            }
            if (!filled) {
                ssid.value = info.getString("ssid");
                key.value = info.getString("key");
                filled = true;
            }
        }
        g.fill(x, y, x + w, y + Math.max(viewH, 300), 0xFFF2F3F5);
        g.fill(x, y, x + w, y + 28, DARK);
        Pc.scaled(g, "§lMine§6Box", x + 12, y + 9, 1.3f, 0xFFFFFFFF);
        Pc.scaled(g, "Interface de gestion · 192.1.1.18", x + 70, y + 12, 0.65f, 0xFFB0B0B8);
        int cy = y + 40, mx = x + 16, mw = Math.min(w - 32, 300);
        String err = fresh || seenAt > 0 ? info.getString("err") : "";
        if (!logged) {
            Sites.box(g, mx, cy, mw, 110, 0xFFFFFFFF, 0xFFDDDDDD);
            Pc.scaled(g, "§lConnexion", mx + 10, cy + 10, 1.1f, Sites.TEXT);
            Pc.text(g, "Identifiant", mx + 10, cy + 30, Sites.GRAY);
            id.render(os, g, mx + 90, cy + 27, mw - 100, 14);
            Pc.text(g, "Mot de passe", mx + 10, cy + 50, Sites.GRAY);
            pass.secret = true;
            pass.onEnter = v -> login(os);
            pass.render(os, g, mx + 90, cy + 47, mw - 100, 14);
            if (!err.isEmpty()) Pc.text(g, err, mx + 10, cy + 70, 0xFFC42B1C);
            Sites.btn(os, g, "Se connecter", mx + mw - 90, cy + 86, 80, 16, ORANGE, 0xFFFFFFFF, () -> login(os));
            Pc.scaled(g, "Identifiants par défaut : Admin / Admin", mx + 10, cy + 90, 0.6f, Sites.GRAY);
            return cy - y + 130;
        }
        // Réseau Wi-Fi
        Sites.box(g, mx, cy, mw, 86, 0xFFFFFFFF, 0xFFDDDDDD);
        Pc.scaled(g, "§lRéseau Wi-Fi", mx + 10, cy + 8, 1.05f, Sites.TEXT);
        Pc.text(g, "Nom (SSID)", mx + 10, cy + 28, Sites.GRAY);
        ssid.render(os, g, mx + 100, cy + 25, mw - 110, 14);
        Pc.text(g, "Clé Wi-Fi", mx + 10, cy + 48, Sites.GRAY);
        key.render(os, g, mx + 100, cy + 45, mw - 110, 14);
        Pc.scaled(g, "Changer la clé déconnecte les autres appareils.", mx + 10, cy + 70, 0.6f, Sites.GRAY);
        cy += 94;
        // Administration
        Sites.box(g, mx, cy, mw, 66, 0xFFFFFFFF, 0xFFDDDDDD);
        Pc.scaled(g, "§lCompte administrateur", mx + 10, cy + 8, 1.05f, Sites.TEXT);
        Pc.text(g, "Identifiant", mx + 10, cy + 28, Sites.GRAY);
        newId.render(os, g, mx + 100, cy + 25, mw - 110, 14);
        Pc.text(g, "Mot de passe", mx + 10, cy + 48, Sites.GRAY);
        newPass.secret = true;
        newPass.render(os, g, mx + 100, cy + 45, mw - 110, 14);
        cy += 74;
        if (!err.isEmpty()) Pc.text(g, err, mx, cy, 0xFFC42B1C);
        else if (info.contains("ok") && fresh) Pc.text(g, "✔ " + info.getString("ok"), mx, cy, 0xFF2E8B57);
        Sites.btn(os, g, "Enregistrer", mx + mw - 90, cy - 2, 90, 16, ORANGE, 0xFFFFFFFF, () -> request(os, "set"));
        cy += 22;
        // Appareils
        Pc.scaled(g, "§lAppareils connectés", mx, cy, 1.05f, Sites.TEXT);
        cy += 14;
        for (Tag x0 : info.getList("clients", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x0;
            Sites.box(g, mx, cy, mw, 16, 0xFFFFFFFF, 0xFFE5E5E5);
            Pc.text(g, (c.getString("type").equals("pc") ? "▭ " : "▯ ") + c.getString("name"), mx + 6, cy + 4, Sites.TEXT);
            cy += 18;
        }
        if (info.getList("clients", Tag.TAG_COMPOUND).isEmpty()) Pc.text(g, "Aucun appareil", mx, cy, Sites.GRAY);
        Sites.btn(os, g, "Se déconnecter", mx, cy + 22, 90, 14, DARK, 0xFFFFFFFF, () -> {
            logged = false;
            filled = false;
            pass.value = "";
        });
        return cy - y + 50;
    }
}
