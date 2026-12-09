package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.item.SimCardItem;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/** Téléphone : récents, contacts (ajout/suppression), clavier. */
public class PhoneApp extends App {
    private String tab = "keypad";
    private String page = "";
    private String detail = "";
    private boolean fromRecents;
    private String dial = "";
    private int scroll;
    private final TextField name = new TextField("Nom");
    private final TextField num = new TextField("Numéro (10 chiffres)").digits(10);
    private final TextField addr = new TextField("Adresse (rechercher dans le GPS)");
    /** Adresse choisie pour le contact en cours d'édition (null = aucune). */
    private CompoundTag addrSel;

    /** Prépare le formulaire pour un contact (adresse existante comprise). */
    private void loadAddr(String n) {
        CompoundTag a = ClientPhone.contactAddr.getCompound(n);
        addrSel = a.contains("label") ? a.copy() : null;
        addr.value = addrSel == null ? "" : addrSel.getString("label");
    }

    public static void call(String n) {
        call(n, false);
    }

    /** Appel audio ou FaceTime. */
    public static void call(String n, boolean ft) {
        if (!ClientPhone.online()) {
            ClientPhone.notify("phone", "Téléphone", ClientPhone.hasSim() ? "Pas de réseau" : "Aucune carte SIM");
            return;
        }
        CompoundTag t = ClientPhone.action("call");
        t.putString("to", n);
        t.putBoolean("ft", ft);
        Net.toServer(t);
    }

    @Override
    public void open(String arg) {
        ClientPhone.settings().putLong("seenCalls", System.currentTimeMillis());
        ClientPhone.saveSettings();
        if (!ClientPhone.calls.isEmpty()) tab = "recents";
        if (arg.startsWith("card:")) {
            // Fiche contact reçue par message : la fiche si le numéro est connu, sinon l'ajout prérempli.
            String[] cd = arg.substring(5).split("\\|", 2);
            if (cd[0].length() != 10) return;
            detail = cd[0];
            fromRecents = false;
            tab = "contacts";
            if (ClientPhone.contacts.contains(detail)) page = "detail";
            else {
                num.value = cd[0];
                name.value = cd.length > 1 ? cd[1] : "";
                loadAddr("");
                page = "add";
            }
        }
    }

    @Override
    public boolean back() {
        if (page.equals("pic")) {
            page = "detail";
            return true;
        }
        if (!page.isEmpty()) {
            page = "";
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean chr(char c) {
        if (tab.equals("keypad") && page.isEmpty() && (Character.isDigit(c)) && dial.length() < 10) {
            dial += c;
            return true;
        }
        return false;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (tab.equals("keypad") && page.isEmpty()) {
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE && !dial.isEmpty()) {
                dial = dial.substring(0, dial.length() - 1);
                return true;
            }
            if ((key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) && dial.length() == 10) {
                call(dial);
                return true;
            }
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (page.equals("add")) {
            renderAdd(g);
            return;
        }
        if (page.equals("detail")) {
            renderDetail(g);
            return;
        }
        if (page.equals("pic")) {
            renderPic(g);
            return;
        }
        int tabH = 28;
        switch (tab) {
            case "recents" -> renderRecents(g, tabH);
            case "contacts" -> renderContacts(g, tabH);
            default -> renderKeypad(g, tabH);
        }
        // Onglets
        int ty = y + h - tabH - 8;
        g.fill(x, ty, x + w, y + h, Ui.dark() ? 0xF0121212 : 0xF0F7F7F9);
        g.fill(x, ty, x + w, ty + 1, Ui.sep());
        String[][] tabs = {{"recents", "◷", "Récents"}, {"contacts", "☺", "Contacts"}, {"keypad", "⠿", "Clavier"}};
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

    private void renderKeypad(GuiGraphics g, int tabH) {
        String shown = SimCardItem.format(dial.length() == 10 ? dial : "").isEmpty() ? dial : SimCardItem.format(dial);
        Ui.scaled(g, shown, x + w / 2f, y + TOP + 24, 1.7f, Ui.fg(), true);
        if (dial.length() == 10 && ClientPhone.contacts.contains(dial))
            Ui.centered(g, ClientPhone.contacts.getString(dial), x + w / 2, y + TOP + 42, Ui.sub());
        else if (!dial.isEmpty()) {
            Ui.centered(g, "Ajouter le numéro", x + w / 2, y + TOP + 42, Ui.BLUE);
            os.hit(x + w / 4, y + TOP + 40, w / 2, 12, () -> {
                num.value = dial;
                name.value = "";
                loadAddr(""); page = "add";
                os.focused = name;
            });
        }
        int bs = Math.min(w / 5, 30), gap = bs / 3;
        int kx = x + (w - bs * 3 - gap * 2) / 2, ky = y + TOP + 56;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        for (int i = 0; i < 12; i++) {
            int bx = kx + (i % 3) * (bs + gap), by = ky + (i / 3) * (bs + gap / 2);
            String k = keys[i];
            Ui.circle(g, bx + bs / 2, by + bs / 2, bs / 2, Ui.dark() ? 0xFF333335 : 0xFFE5E5EA);
            Ui.scaled(g, k, bx + bs / 2f, by + bs / 2f - 6, 1.5f, Ui.fg(), true);
            os.hit(bx, by, bs, bs, () -> {
                if (Character.isDigit(k.charAt(0)) && dial.length() < 10) dial += k;
            });
        }
        int cy = ky + 4 * (bs + gap / 2) + 2;
        Ui.circle(g, x + w / 2, cy + bs / 2, bs / 2, Ui.GREEN);
        Ui.scaled(g, "✆", x + w / 2f, cy + bs / 2f - 6, 1.4f, 0xFFFFFFFF, true);
        os.hit(x + w / 2 - bs / 2, cy, bs, bs, () -> {
            if (dial.length() == 10) call(dial);
            else ClientPhone.notify("phone", "Téléphone", "Un numéro compte 10 chiffres");
        });
        if (!dial.isEmpty()) {
            Ui.scaled(g, "⌫", x + w / 2f + bs + gap, cy + bs / 2f - 6, 1.3f, Ui.GRAY, true);
            os.hit(x + w / 2 + bs / 2 + gap / 2, cy, bs, bs, () -> dial = dial.substring(0, dial.length() - 1));
        }
        Ui.centered(g, "Mon numéro : " + (ClientPhone.number.isEmpty() ? "—" : SimCardItem.format(ClientPhone.number)),
                x + w / 2, y + h - tabH - 20, Ui.sub());
    }

    private void renderRecents(GuiGraphics g, int tabH) {
        largeTitle(g, "Récents", y + TOP + 6);
        int top = y + TOP + 26;
        os.pushClip(g, x, top, x + w, y + h - tabH - 8);
        int ry = top - scroll;
        List<CompoundTag> calls = new ArrayList<>(ClientPhone.calls);
        java.util.Collections.reverse(calls);
        for (CompoundTag c : calls) {
            boolean out = c.getString("f").equals(ClientPhone.number);
            String other = out ? c.getString("t") : c.getString("f");
            boolean missed = !out && c.getString("st").equals("missed");
            Ui.text(g, Ui.clip(font, ClientPhone.name(other), w - 70), x + 20, ry + 3, missed ? Ui.RED : Ui.fg());
            String sub = (out ? "Sortant" : "Entrant") + (c.getString("st").equals("ok") ? " · " + Ui.duration(c.getInt("dur") * 1000L)
                    : c.getString("st").equals("busy") ? " · occupé" : c.getString("st").equals("declined") ? " · refusé" : " · manqué");
            g.drawString(font, sub, x + 20, ry + 13, Ui.sub(), false);
            if (out) g.drawString(font, "↗", x + 6, ry + 7, Ui.sub(), false);
            String t = Ui.day(c.getLong("ts"));
            g.drawString(font, t, x + w - 8 - font.width(t), ry + 7, Ui.sub(), false);
            g.fill(x + 20, ry + 23, x + w, ry + 24, Ui.sep());
            os.hit(x, ry, w, 24, () -> {
                detail = other;
                fromRecents = true;
                page = "detail";
            });
            ry += 24;
        }
        if (calls.isEmpty()) Ui.centered(g, "Aucun appel récent", x + w / 2, top + 30, Ui.sub());
        os.popClip(g);
    }

    private void renderContacts(GuiGraphics g, int tabH) {
        largeTitle(g, "Contacts", y + TOP + 6);
        Ui.scaled(g, "+", x + w - 12, y + TOP + 2, 1.6f, Ui.BLUE, true);
        os.hit(x + w - 24, y + TOP, 22, 18, () -> {
            num.value = "";
            name.value = "";
            loadAddr(""); page = "add";
            os.focused = name;
        });
        int top = y + TOP + 26;
        // Ma fiche
        Ui.roundRect(g, x + 6, top, w - 12, 26, 8, Ui.card());
        String me = ClientPhone.phoneTag().getString("owner");
        if (me.isEmpty()) me = net.minecraft.client.Minecraft.getInstance().getUser().getName();
        MessagesApp.ownerAvatar(g, me, x + 10, top + 4, 18, Ui.card());
        Ui.text(g, Ui.clip(font, me, w - 50), x + 33, top + 4, Ui.fg());
        g.drawString(font, "Ma fiche · " + SimCardItem.format(ClientPhone.number), x + 33, top + 14, Ui.sub(), false);
        top += 30;
        os.pushClip(g, x, top, x + w, y + h - tabH - 8);
        List<String> keys = new ArrayList<>(ClientPhone.contacts.getAllKeys());
        keys.sort((a, b) -> ClientPhone.contacts.getString(a).compareToIgnoreCase(ClientPhone.contacts.getString(b)));
        int ry = top - scroll;
        for (String k : keys) {
            String n = ClientPhone.contacts.getString(k);
            MessagesApp.contactAvatar(g, k, n, x + 10, ry + 2, 16);
            Ui.text(g, Ui.clip(font, n, w - 50), x + 32, ry + 5, Ui.fg());
            if (ClientPhone.online.contains(k)) Ui.circle(g, x + w - 12, ry + 9, 3, Ui.GREEN);
            g.fill(x + 32, ry + 19, x + w, ry + 20, Ui.sep());
            os.hit(x, ry, w, 20, () -> {
                detail = k;
                fromRecents = false;
                page = "detail";
            });
            ry += 20;
        }
        if (keys.isEmpty()) Ui.centered(g, "Aucun contact — touche +", x + w / 2, top + 20, Ui.sub());
        os.popClip(g);
    }

    private void renderAdd(GuiGraphics g) {
        navBar(g, "Nouveau contact", "Annuler", () -> page = "", "OK", this::saveContact);
        int fy = y + TOP + 30;
        Ui.circle(g, x + w / 2, fy + 14, 16, 0xFF8E8E93);
        fy += 40;
        name.render(os, g, x + 8, fy, w - 16, 18, Ui.card());
        num.render(os, g, x + 8, fy + 24, w - 16, 18, Ui.card());
        name.onEnter = v -> os.focused = num;
        num.onEnter = v -> os.focused = addr;
        addr.maxLen = 48;
        addr.onEnter = v -> saveContact();
        // Adresse : recherche parmi les lieux et adresses du GPS, ou position actuelle
        int ay = fy + 48;
        addr.render(os, g, x + 8, ay, w - 16, 18, Ui.card());
        if (addrSel != null && !addr.value.equals(addrSel.getString("label"))) addrSel = null;
        int sy = ay + 22;
        if (addrSel != null) {
            Ui.scaled(g, "✓ " + addrSel.getInt("x") + ", " + addrSel.getInt("y") + ", " + addrSel.getInt("z"), x + 10, sy, 0.7f, Ui.GREEN, false);
            Ui.scaled(g, "✕ retirer", x + w - 10, sy, 0.7f, Ui.RED, true);
            os.hit(x + w - 50, sy - 2, 42, 10, () -> {
                addrSel = null;
                addr.value = "";
            });
            sy += 12;
        } else {
            String q = addr.value.trim().toLowerCase();
            int shown = 0;
            if (!q.isEmpty()) for (CompoundTag pl : com.minephone.client.Gps.PLACES) {
                if (shown >= 4) break;
                String where = com.minephone.client.Roads.addressPlace(pl);
                String lab = pl.getString("name") + (where.isEmpty() ? "" : ", " + where);
                if (!(lab + " " + pl.getString("cat")).toLowerCase().contains(q)) continue;
                int ry = sy + shown * 20;
                Ui.roundRect(g, x + 8, ry, w - 16, 18, 4, Ui.card());
                Ui.scaled(g, Ui.clip(font, pl.getString("name"), (int) ((w - 24) / 0.75f)), x + 12, ry + 2, 0.75f, Ui.fg(), false);
                Ui.scaled(g, Ui.clip(font, where.isEmpty() ? pl.getString("cat") : where, (int) ((w - 24) / 0.6f)), x + 12, ry + 11, 0.6f, Ui.sub(), false);
                CompoundTag p = pl;
                os.hit(x + 8, ry, w - 16, 18, () -> {
                    addrSel = new CompoundTag();
                    addrSel.putString("label", lab);
                    addrSel.putInt("x", p.getInt("x"));
                    addrSel.putInt("y", p.getInt("y"));
                    addrSel.putInt("z", p.getInt("z"));
                    addr.value = lab;
                    os.focused = null;
                });
                shown++;
            }
            sy += shown * 20;
            button(g, "⌖ Ma position actuelle", x + 8, sy, w - 16, 14, Ui.GRAY, () -> {
                var pl = net.minecraft.client.Minecraft.getInstance().player;
                if (pl == null) return;
                addrSel = new CompoundTag();
                String lab = addr.value.isBlank() ? "Domicile" : addr.value.trim();
                addrSel.putString("label", lab);
                addrSel.putInt("x", pl.getBlockX());
                addrSel.putInt("y", pl.getBlockY());
                addrSel.putInt("z", pl.getBlockZ());
                addr.value = lab;
            });
            sy += 18;
        }
        if (!ClientPhone.online()) Ui.centered(g, "Nécessite une SIM active", x + w / 2, sy + 4, Ui.RED);
    }

    private void saveContact() {
        if (num.value.length() != 10 || name.value.isBlank()) {
            ClientPhone.notify("phone", "Contacts", "Nom et numéro à 10 chiffres requis");
            return;
        }
        CompoundTag t = ClientPhone.action("contact_set");
        t.putString("num", num.value);
        t.putString("name", name.value.trim());
        if (addrSel != null) t.put("addr", addrSel.copy());
        Net.toServer(t);
        page = "";
        tab = "contacts";
        os.focused = null;
    }

    /** Choix de la photo du contact dans la galerie. */
    private void renderPic(GuiGraphics g) {
        boolean has = ClientPhone.contactPics.getLong(detail) > 0;
        navBar(g, "Photo du contact", "Retour", () -> page = "detail", has ? "Retirer" : null, () -> setPic(0));
        PhotosApp.grid(this, os, g, x, y + TOP + 22, w, h - TOP - 24, scroll, this::setPic);
        if (ClientPhone.gallery.length == 0) Ui.centered(g, "Galerie vide : prends une photo d'abord", x + w / 2, y + h / 2, Ui.sub());
    }

    private void setPic(long pid) {
        CompoundTag t = ClientPhone.action("contact_pic");
        t.putString("num", detail);
        t.putLong("pid", pid);
        Net.toServer(t);
        if (pid > 0) ClientPhone.contactPics.putLong(detail, pid);
        else ClientPhone.contactPics.remove(detail);
        page = "detail";
    }

    private void renderDetail(GuiGraphics g) {
        boolean known = ClientPhone.contacts.contains(detail);
        // Fiche façon iPhone : « Modifier » en haut à droite pour un contact connu.
        navBar(g, "", fromRecents ? "Récents" : "Contacts", () -> page = "", known ? "Modifier" : null, () -> {
            num.value = detail;
            name.value = ClientPhone.name(detail);
            loadAddr(detail);
            page = "add";
            os.focused = name;
        });
        String n = known ? ClientPhone.name(detail) : SimCardItem.format(detail);
        int cy = y + TOP + 30;
        MessagesApp.contactAvatar(g, detail, n, x + w / 2 - 22, cy, 44);
        if (known) {
            // Toucher la photo : en choisir une dans la galerie
            Ui.circle(g, x + w / 2 + 16, cy + 38, 7, Ui.BLUE);
            Ui.centered(g, "✎", x + w / 2 + 16, cy + 34, 0xFFFFFFFF);
            os.hit(x + w / 2 - 22, cy, 46, 46, () -> {
                scroll = 0;
                page = "pic";
            });
        }
        Ui.scaled(g, Ui.clip(font, n, (int) (w / 1.4f) - 10), x + w / 2f, cy + 50, 1.4f, Ui.fg(), true);
        Ui.centered(g, known ? SimCardItem.format(detail) : "Numéro inconnu", x + w / 2, cy + 66, Ui.sub());
        int by = cy + 82;
        if (known) {
            int bw = (w - 24) / 3;
            button(g, "Appel", x + 6, by, bw, 26, Ui.GREEN, () -> call(detail));
            button(g, "FaceTime", x + 12 + bw, by, bw, 26, Ui.GREEN, () -> call(detail, true));
            button(g, "Message", x + 18 + bw * 2, by, bw, 26, Ui.BLUE, () -> os.launch("messages", "conv:" + detail));
            String shareName = ClientPhone.name(detail);
            button(g, "Partager la fiche", x + 6, by + 32, w - 12, 18, Ui.BLUE, () -> os.launch("messages", "card:" + detail + "|" + shareName));
            // Adresse : la toucher lance le GPS vers elle
            CompoundTag ad = ClientPhone.contactAddr.getCompound(detail);
            if (ad.contains("label")) {
                int ay = by + 54;
                Ui.roundRect(g, x + 6, ay, w - 12, 24, 6, Ui.card());
                Ui.scaled(g, "adresse", x + 12, ay + 3, 0.65f, Ui.sub(), false);
                Ui.scaled(g, Ui.clip(font, ad.getString("label"), (int) ((w - 50) / 0.8f)), x + 12, ay + 12, 0.8f, Ui.BLUE, false);
                Ui.circle(g, x + w - 18, ay + 12, 8, Ui.BLUE);
                Ui.centered(g, "➤", x + w - 18, ay + 8, 0xFFFFFFFF);
                os.hit(x + 6, ay, w - 12, 24, () -> {
                    com.minephone.client.Gps.start(ad.getInt("x"), ad.getInt("y"), ad.getInt("z"), ClientPhone.name(detail) + " — " + ad.getString("label"));
                    os.launch("gps", "");
                });
                by += 28;
            }
            button(g, "Supprimer le contact", x + 6, by + 54, w - 12, 18, Ui.RED, () -> {
                CompoundTag t = ClientPhone.action("contact_del");
                t.putString("num", detail);
                Net.toServer(t);
                page = "";
            });
        } else {
            int hb = (w - 18) / 2;
            button(g, "Appeler", x + 6, by, hb, 18, Ui.GREEN, () -> call(detail));
            button(g, "FaceTime", x + 12 + hb, by, hb, 18, Ui.GREEN, () -> call(detail, true));
            button(g, "Envoyer un message", x + 6, by + 22, w - 12, 18, Ui.BLUE, () -> os.launch("messages", "conv:" + detail));
            button(g, "Ajouter aux contacts", x + 6, by + 44, w - 12, 18, Ui.GRAY, () -> {
                num.value = detail;
                name.value = "";
                loadAddr(""); page = "add";
                os.focused = name;
            });
            by += 4;
        }
        // Fiche entreprise (colonie, metier, grade...) fournie par un autre mod
        var card = ClientPhone.cards.getCompound(detail).getList("f", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (!card.isEmpty()) {
            int fy = by + (known ? 80 : 66);
            Ui.text(g, "Fiche entreprise", x + 8, fy, Ui.sub());
            fy += 11;
            Ui.roundRect(g, x + 6, fy, w - 12, card.size() * 13 + 6, 6, Ui.dark() ? 0xFF1C1C1E : 0xFFF2F2F2);
            for (int i = 0; i < card.size(); i++) {
                var f = card.getCompound(i);
                int ly = fy + 4 + i * 13;
                g.drawString(font, f.getString("k"), x + 12, ly, Ui.sub(), false);
                String v = Ui.clip(font, f.getString("v"), w - 24 - font.width(f.getString("k")) - 8);
                g.drawString(font, v, x + w - 12 - font.width(v), ly, Ui.fg(), false);
            }
        }
    }
}
