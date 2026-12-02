package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** MineMail en version web (minemail.fr) : réception, envoyés, rédaction. */
public class MailSite implements BrowserWin.Site {
    static final int BLUE = 0xFF0F6CBD;
    private final ConnectBox connect = new ConnectBox();
    private String folder = "in";
    private long open = -1;
    private boolean compose;
    private final PcField to = new PcField("Destinataire").max(50), subj = new PcField("Objet").max(60), body = new PcField("Message").max(1500);

    public String title() {
        return "MineMail";
    }

    @Override
    public String icon() {
        return "mail";
    }

    @Override
    public void opened(BrowserWin b) {
        ClientEco.request();
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        g.fill(x, y, x + w, y + Math.max(viewH, 200), 0xFFF5F6F8);
        g.fill(x, y, x + w, y + 26, BLUE);
        Pc.scaled(g, "§lMineMail", x + 12, y + 8, 1.3f, 0xFFFFFFFF);
        int cy = y + 34;
        if (!ClientEco.logged()) {
            cy += connect.render(os, g, x + 16, cy, Math.min(w - 32, 320), BLUE, "ta boîte mail et aux sites MineConnect");
            return cy - y + 20;
        }
        if (!Sites.mobile(os)) Pc.text(g, ClientEco.email, x + w - 12 - Pc.font().width(ClientEco.email), y + 9, 0xFFFFFFFF);
        else {
            Pc.scaled(g, "Déconnexion", x + w - 8 - (int) (Pc.font().width("Déconnexion") * 0.7f), y + 10, 0.7f, 0xFFDCE8F7);
            os.hit(x + w - 60, y + 4, 56, 18, () -> ClientEco.send("mail_logout", new CompoundTag()));
        }
        // Dossiers
        boolean mob = Sites.mobile(os);
        int side = mob ? 8 : 90;
        if (mob) {
            // Barre d'onglets : Nouveau · Réception · Envoyés · Déconnexion
            String[][] tabs = {{"new", "✎ Nouveau"}, {"in", "Réception (" + ClientEco.unread() + ")"}, {"sent", "Envoyés"}};
            int tx = x + 8;
            for (String[] t : tabs) {
                int tw = Pc.font().width(t[1]) + 10;
                boolean sel = t[0].equals("new") ? compose : !compose && folder.equals(t[0]);
                Pc.round(g, tx, cy, tw, 14, 7, sel ? BLUE : 0xFFE8ECF2);
                Pc.text(g, t[1], tx + 5, cy + 3, sel ? 0xFFFFFFFF : Sites.TEXT);
                String id = t[0];
                os.hit(tx, cy, tw, 14, () -> {
                    if (id.equals("new")) {
                        compose = true;
                        open = -1;
                        to.value = subj.value = body.value = "";
                        os.focused = to;
                    } else {
                        folder = id;
                        compose = false;
                        open = -1;
                    }
                });
                tx += tw + 4;
            }
            cy += 20;
        }
        if (!mob) {
        Sites.btn(os, g, "✎ Nouveau", x + 8, cy, side - 12, 16, BLUE, 0xFFFFFFFF, () -> {
            compose = true;
            open = -1;
            to.value = subj.value = body.value = "";
            os.focused = to;
        });
        String[][] folders = {{"in", "Réception (" + ClientEco.unread() + ")"}, {"sent", "Envoyés"}};
        for (int i = 0; i < 2; i++) {
            int fy = cy + 22 + i * 16;
            boolean sel = folder.equals(folders[i][0]) && !compose;
            if (sel) g.fill(x + 6, fy - 2, x + side - 4, fy + 11, 0xFFDCE8F7);
            Pc.text(g, folders[i][1], x + 10, fy, Sites.TEXT);
            String id = folders[i][0];
            os.hit(x + 6, fy - 2, side - 10, 14, () -> {
                folder = id;
                compose = false;
                open = -1;
            });
        }
        Pc.scaled(g, "§nSe déconnecter", x + 10, cy + 62, 0.7f, BLUE);
        os.hit(x + 8, cy + 60, 70, 10, () -> ClientEco.send("mail_logout", new CompoundTag()));
        }
        int lx = x + side, lw = w - side - 8;
        if (compose) {
            Sites.box(g, lx, cy, lw, 150, 0xFFFFFFFF, Sites.LINE);
            Pc.text(g, "À", lx + 8, cy + 9, Sites.GRAY);
            to.render(os, g, lx + 50, cy + 6, lw - 58, 14);
            Pc.text(g, "Objet", lx + 8, cy + 27, Sites.GRAY);
            subj.render(os, g, lx + 50, cy + 24, lw - 58, 14);
            body.onEnter = v -> body.value += " ";
            body.render(os, g, lx + 8, cy + 44, lw - 16, 14);
            int by = cy + 62;
            for (String l : Pc.wrap(body.value, lw - 20)) {
                if (by > cy + 120) break;
                Pc.scaled(g, l, lx + 10, by, 0.8f, Sites.TEXT);
                by += 9;
            }
            Sites.btn(os, g, "Envoyer", lx + lw - 70, cy + 128, 62, 16, BLUE, 0xFFFFFFFF, () -> {
                if (to.value.isBlank()) return;
                CompoundTag t = new CompoundTag();
                t.putString("to", to.value.trim());
                t.putString("subj", subj.value.isBlank() ? "(sans objet)" : subj.value);
                t.putString("body", body.value);
                ClientEco.send("mail_send", t);
                compose = false;
                folder = "sent";
            });
            return cy - y + 170;
        }
        List<CompoundTag> list = folder.equals("in") ? ClientEco.inbox : ClientEco.sent;
        CompoundTag sel = null;
        for (CompoundTag m : list) if (m.getLong("id") == open) sel = m;
        if (sel != null) {
            CompoundTag m = sel;
            Sites.box(g, lx, cy, lw, 22, 0xFFFFFFFF, Sites.LINE);
            Pc.text(g, "§l" + Pc.clip(m.getString("subj"), lw - 16), lx + 8, cy + 3, Sites.TEXT);
            Pc.scaled(g, (folder.equals("in") ? "De " + m.getString("from") : "À " + m.getString("to")) + " · "
                    + new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(m.getLong("ts"))), lx + 8, cy + 13, 0.65f, Sites.GRAY);
            int by = Sites.para(g, m.getString("body").replace("\n", "  "), lx + 8, cy + 30, lw - 16, Sites.TEXT);
            Sites.btn(os, g, "‹ Retour", lx, by + 8, 50, 14, 0xFFEEEEEE, Sites.TEXT, () -> open = -1);
            if (folder.equals("in")) {
                Sites.btn(os, g, "Répondre", lx + 56, by + 8, 60, 14, BLUE, 0xFFFFFFFF, () -> {
                    compose = true;
                    to.value = m.getString("from");
                    subj.value = "RE: " + m.getString("subj");
                    body.value = "";
                    os.focused = body;
                });
                Sites.btn(os, g, "Supprimer", lx + 122, by + 8, 60, 14, 0xFFC42B1C, 0xFFFFFFFF, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", m.getLong("id"));
                    ClientEco.send("mail_del", t);
                    open = -1;
                });
            }
            return by - y + 30;
        }
        if (list.isEmpty()) Pc.text(g, "Aucun message", lx + 6, cy + 4, Sites.GRAY);
        for (CompoundTag m : list) {
            boolean unread = folder.equals("in") && !m.getBoolean("read");
            Sites.box(g, lx, cy, lw, 22, unread ? 0xFFFFFFFF : 0xFFF9F9FA, Sites.LINE);
            if (unread) g.fill(lx, cy, lx + 2, cy + 22, BLUE);
            String who = folder.equals("in") ? m.getString("from") : m.getString("to");
            Pc.text(g, (unread ? "§l" : "") + Pc.clip(who, lw / 2), lx + 6, cy + 3, Sites.TEXT);
            Pc.scaled(g, Pc.clip(m.getString("subj"), (int) ((lw - 12) / 0.7f)), lx + 6, cy + 13, 0.7f, Sites.GRAY);
            String d = new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(m.getLong("ts")));
            Pc.scaled(g, d, lx + lw - 52, cy + 4, 0.65f, Sites.GRAY);
            long id = m.getLong("id");
            os.hit(lx, cy, lw, 22, () -> {
                open = id;
                if (unread) {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", id);
                    ClientEco.send("mail_read", t);
                }
            });
            cy += 24;
        }
        return cy - y + 20;
    }
}
