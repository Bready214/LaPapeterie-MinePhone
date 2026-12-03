package com.minephone.client.pc.sites;

import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** MineGram version ordinateur : fil (abonnements ou tout), j'aime, commentaires, suggestions. */
public class GramSite implements BrowserWin.Site {
    private boolean all, create;
    private final PcField lUser = new PcField("Identifiant").max(16), lMail = new PcField("adresse@minemail.fr").max(50),
            lPass = new PcField("Mot de passe").max(30);

    private void submit() {
        CompoundTag t = new CompoundTag();
        t.putString("app", "gram");
        t.putString("email", lMail.value.trim());
        t.putString("pass", lPass.value);
        t.putString("user", lUser.value.trim());
        act(create ? "app_register" : "app_login", t);
        lPass.value = "";
    }
    private long commentOn;
    private final PcField comment = new PcField("Ajouter un commentaire…").max(200);

    public String title() {
        return "MineGram";
    }

    @Override
    public String icon() {
        return "minegram";
    }

    @Override
    public void opened(BrowserWin b) {
        sync();
    }

    private static void sync() {
        CompoundTag t = new CompoundTag();
        t.putString("a", "pc_gram");
        Net.toServer(t);
    }

    private static void act(String a, CompoundTag t) {
        t.putString("a", a);
        Net.toServer(t);
    }

    private static boolean liked(CompoundTag p) {
        for (Tag t : p.getList("likes", Tag.TAG_STRING)) if (t.getAsString().equals(ClientPhone.gramKey)) return true;
        return false;
    }

    private static String name(String num) {
        String n = ClientPhone.gramNames.getString(num);
        return n.isEmpty() ? "?" : n;
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        g.fill(x, y, x + w, y + Math.max(viewH, 100), 0xFFFAFAFA);
        // Barre latérale
        boolean mob = Sites.mobile(os);
        int side = mob ? -12 : Math.min(110, w / 4);
        if (mob) {
            g.fill(x, y, x + w, y + 24, 0xFFFFFFFF);
            g.fill(x, y + 24, x + w, y + 25, Sites.LINE);
            Pc.scaled(g, "§o§lMineGram", x + 8, y + 7, 1.2f, Sites.TEXT);
            String[][] nav = {{"⌂", "home"}, {"⌕", "all"}, {"⟳", "sync"}};
            for (int i = 0; i < 3; i++) {
                int nx = x + w - 54 + i * 16;
                boolean sel = (nav[i][1].equals("all") && all) || (nav[i][1].equals("home") && !all);
                Pc.text(g, (sel ? "§l" : "") + nav[i][0], nx, y + 8, Sites.TEXT);
                String id = nav[i][1];
                os.hit(nx - 3, y + 3, 14, 18, () -> {
                    if (id.equals("sync")) sync();
                    else all = id.equals("all");
                });
            }
            y += 26;
        } else {
        g.fill(x + side, y, x + side + 1, y + Math.max(viewH, 2000), Sites.LINE);
        Pc.scaled(g, "§o§lMineGram", x + 10, y + 12, 1.3f, Sites.TEXT);
        }
        String[][] nav = {{"⌂", "Accueil", "home"}, {"⌕", "Explorer", "all"}, {"⟳", "Actualiser", "sync"}};
        for (int i = 0; i < nav.length && !mob; i++) {
            int ny = y + 40 + i * 20;
            boolean sel = (nav[i][2].equals("all") && all) || (nav[i][2].equals("home") && !all);
            Pc.text(g, nav[i][0] + "  " + (sel ? "§l" : "") + nav[i][1], x + 12, ny, Sites.TEXT);
            String id = nav[i][2];
            os.hit(x + 6, ny - 4, side - 12, 16, () -> {
                if (id.equals("sync")) sync();
                else all = id.equals("all");
            });
        }
        if (!ClientPhone.gramMe.isEmpty() && !mob) {
            com.minephone.client.gui.Ui.circle(g, x + 18, y + 120, 7, 0xFFC13584);
            Pc.centered(g, ClientPhone.gramMe.substring(0, 1).toUpperCase(), x + 18, y + 116, 0xFFFFFFFF);
            Pc.scaled(g, Pc.clip("@" + ClientPhone.gramMe, (int) ((side - 32) / 0.8f)), x + 29, y + 117, 0.8f, Sites.TEXT);
        }
        // Fil
        int fx = x + side + 12, fw = Math.min(240, w - side - 24);
        int y0 = mob ? y - 26 : y;
        int cy = y + 12;
        if (ClientPhone.gramMe.isEmpty()) {
            Sites.box(g, fx, cy, fw, create ? 120 : 86, 0xFFFFFFFF, Sites.LINE);
            int ly = cy + 8;
            Pc.scaled(g, create ? "§lCréer un compte MineGram" : "§lSe connecter à MineGram", fx + 8, ly, 1f, Sites.TEXT);
            ly += 14;
            lUser.render(os, g, fx + 8, ly, fw - 16, 14);
            ly += 18;
            if (create) {
                lMail.render(os, g, fx + 8, ly, fw - 16, 14);
                ly += 18;
            }
            lPass.secret = true;
            lPass.onEnter = v -> submit();
            lPass.render(os, g, fx + 8, ly, fw - 16, 14);
            ly += 18;
            Sites.btn(os, g, create ? "S'inscrire" : "Se connecter", fx + 8, ly, 80, 14, 0xFF0095F6, 0xFFFFFFFF, this::submit);
            Pc.scaled(g, "§n" + (create ? "J'ai un compte" : "Créer un compte"), fx + 96, ly + 4, 0.75f, 0xFF0095F6);
            os.hit(fx + 92, ly, 80, 14, () -> create = !create);
            if (!create) {
                Pc.scaled(g, "§nMot de passe oublié ?", fx + 8, ly + 20, 0.75f, 0xFF8E8E93);
                os.hit(fx + 4, ly + 16, 110, 12, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("app", "gram");
                    t.putString("user", lUser.value.trim());
                    if (!lUser.value.isBlank()) act("app_forgot", t);
                });
            }
            return cy - y + 140;
        }
        List<CompoundTag> feed = new ArrayList<>();
        for (int i = ClientPhone.gramPosts.size() - 1; i >= 0; i--) {
            CompoundTag p = ClientPhone.gramPosts.get(i);
            String f = p.getString("f");
            if (all || f.equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(f)) feed.add(p);
        }
        Pc.scaled(g, all ? "§lExplorer" : "§lAccueil", fx, cy, 1.1f, Sites.TEXT);
        cy += 16;
        if (feed.isEmpty()) cy = Sites.para(g, all ? "Aucune publication sur le réseau." : "Abonne-toi à des comptes (onglet Explorer) pour remplir ton fil.",
                fx, cy, fw, Sites.GRAY);
        for (CompoundTag p : feed) {
            if (cy > y + viewH + 400 + 2000) break;
            cy = post(os, g, p, fx, cy, fw) + 10;
        }
        // Suggestions (comptes non suivis)
        int sx = fx + fw + 16;
        if (sx + 80 < x + w) {
            int sy = y + 30;
            Pc.text(g, "Suggestions", sx, sy, Sites.GRAY);
            sy += 14;
            int n = 0;
            for (String num : ClientPhone.gramNames.getAllKeys()) {
                if (num.equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(num) || n >= 6) continue;
                n++;
                Pc.scaled(g, Pc.clip(name(num), (int) ((x + w - sx - 50) / 0.8f)), sx, sy + 2, 0.8f, Sites.TEXT);
                Pc.scaled(g, "Suivre", x + w - 40, sy + 2, 0.8f, 0xFF0095F6);
                os.hit(x + w - 42, sy, 34, 10, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("num", num);
                    act("pc_gram_follow", t);
                });
                sy += 14;
            }
        }
        return cy - y + 10;
    }

    private int post(ComputerScreen os, GuiGraphics g, CompoundTag p, int x, int y, int w) {
        int start = y;
        Sites.box(g, x, y, w, 0, 0, 0);
        g.fill(x, y, x + w, y + 20, 0xFFFFFFFF);
        com.minephone.client.gui.Ui.circle(g, x + 10, y + 10, 6, 0xFFE1306C);
        Pc.text(g, "§l" + Pc.clip(name(p.getString("f")), w - 40), x + 22, y + 6, Sites.TEXT);
        y += 20;
        var ph = PhotoCache.get(p.getLong("p"));
        int ih = ph == null ? w * 3 / 4 : Math.min(w * 5 / 4, w * ph.h() / Math.max(1, ph.w()));
        if (p.getLong("p") <= 0) ih = 40;
        if (ph != null) g.blit(ph.tex(), x, y, w, ih, 0, 0, ph.w(), ph.h(), ph.w(), ph.h());
        else {
            g.fill(x, y, x + w, y + ih, 0xFFEDEDED);
            String item = p.getString("item");
            if (!item.isEmpty()) {
                var it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(item));
                if (it != null) g.renderItem(new net.minecraft.world.item.ItemStack(it), x + w / 2 - 8, y + ih / 2 - 8);
            }
        }
        y += ih;
        g.fill(x, y, x + w, y + 46, 0xFFFFFFFF);
        boolean liked = liked(p);
        Pc.scaled(g, liked ? "❤" : "♡", x + 6, y + 4, 1.4f, liked ? 0xFFFF3040 : Sites.TEXT);
        long id = p.getLong("id");
        os.hit(x + 4, y + 2, 14, 14, () -> {
            CompoundTag t = new CompoundTag();
            t.putLong("post", id);
            act("pc_gram_like", t);
        });
        Pc.scaled(g, "✉", x + 24, y + 4, 1.3f, Sites.TEXT);
        os.hit(x + 22, y + 2, 14, 14, () -> {
            commentOn = commentOn == id ? 0 : id;
            os.focused = commentOn == id ? comment : null;
        });
        y += 18;
        Pc.text(g, "§l" + p.getList("likes", Tag.TAG_STRING).size() + " J'aime", x + 6, y, Sites.TEXT);
        y += 11;
        String cap = p.getString("cap");
        if (!cap.isEmpty()) y = Sites.para(g, "§l" + name(p.getString("f")) + "§r " + cap, x + 6, y, w - 12, Sites.TEXT);
        var com = p.getList("com", Tag.TAG_COMPOUND);
        for (int i = Math.max(0, com.size() - (commentOn == id ? 20 : 2)); i < com.size(); i++) {
            CompoundTag c = com.getCompound(i);
            int ny = Sites.para(g, "§l" + c.getString("name") + "§r " + c.getString("tx"), x + 6, y, w - 12, 0xFF333333);
            g.fill(x, y - 1, x + w, ny, 0x00000000);
            y = ny;
        }
        if (commentOn == id) {
            comment.onEnter = v -> {
                if (v.isBlank()) return;
                CompoundTag t = new CompoundTag();
                t.putLong("post", id);
                t.putString("tx", v);
                act("pc_gram_comment", t);
                comment.value = "";
            };
            comment.render(os, g, x + 4, y + 2, w - 8, 14);
            y += 18;
        }
        Sites.box(g, x, start, w, y - start + 4, 0, Sites.LINE);
        return y + 4;
    }
}
