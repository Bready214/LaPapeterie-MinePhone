package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.gui.App;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.*;

/** iMessage : conversations, bulles, photos et liens. */
public class MessagesApp extends App {
    private String page = "list";
    private long copyId = -1;
    private String conv = "";
    private long viewPid;
    private int scroll;
    private boolean menu;
    private final TextField input = new TextField("iMessage").emoji();
    private final TextField to = new TextField("Numéro ou nom").digits(10);

    public MessagesApp() {
        input.onEnter = v -> send();
        to.digits = false;
        to.maxLen = 32;
        to.onEnter = v -> {
            String n = resolve(v);
            if (n != null) openConv(n);
        };
    }

    private final com.minephone.client.Groups.Picker picker = new com.minephone.client.Groups.Picker();
    private final com.minephone.client.Groups.Manager manager = new com.minephone.client.Groups.Manager();

    @Override
    public void open(String arg) {
        if (arg.startsWith("card:")) {
            // Fiche contact à partager : on choisit la conversation, elle y est envoyée.
            pendingCard = arg.substring(5);
            page = "pickConv";
            scroll = 0;
            return;
        }
        if (arg.startsWith("conv:")) openConv(arg.substring(5));
        if (com.minephone.client.Groups.is(arg)) openConv(arg);
    }

    /** Fiche contact (numéro|nom) en attente d'envoi. */
    private String pendingCard;

    private void sendCard(String dest, String card) {
        CompoundTag t = ClientPhone.action("send_msg");
        t.putString("to", dest);
        t.putString("type", "contact");
        t.putString("text", card);
        Net.toServer(t);
    }

    private void openConv(String num) {
        conv = num;
        page = "conv";
        scroll = 0;
        menu = false;
        ClientPhone.viewing = num;
        os.focused = input;
        if (!com.minephone.client.GpsShare.pending.isEmpty()) input.value = com.minephone.client.GpsShare.take();
        if (pendingCard != null) {
            sendCard(num, pendingCard);
            pendingCard = null;
        }
        PhoneScreen.MessagesUnread.markSeen(num);
    }

    @Override
    public void tick() {
        if (page.equals("conv") && os.focused == input && !input.value.isBlank()) ClientPhone.sendTyping("msg", conv);
    }

    @Override
    public void close() {
        ClientPhone.viewing = "";
    }

    private static String resolve(String v) {
        String d = v.replaceAll("\\D", "");
        if (d.length() == 10) return d;
        for (String k : ClientPhone.contacts.getAllKeys())
            if (ClientPhone.contacts.getString(k).equalsIgnoreCase(v.trim())) return k;
        return null;
    }

    private void send() {
        String txt = input.value.trim();
        if (txt.isEmpty() || conv.isEmpty()) return;
        if (!ClientPhone.online()) {
            ClientPhone.notify("messages", "Messages", "Pas de réseau : message non envoyé");
            return;
        }
        CompoundTag t = ClientPhone.action("send_msg");
        t.putString("to", conv);
        boolean link = txt.matches("(?i)^(https?://|www\\.)\\S+$") || txt.matches("(?i)^\\S+\\.(com|fr|net|org|io|tv|be|gg)(/\\S*)?$");
        t.putString("type", link ? "link" : "text");
        t.putString("text", txt);
        Net.toServer(t);
        input.value = "";
        scroll = 0;
    }

    @Override
    public boolean back() {
        if (page.equals("ginfo")) {
            page = "conv";
            os.focused = null;
            return true;
        }
        if (page.equals("group")) {
            page = "new";
            os.focused = null;
            return true;
        }
        pendingCard = null;
        if (page.equals("photo") || page.equals("pick") || page.equals("pickContact")) {
            page = "conv";
            return true;
        }
        if (!page.equals("list")) {
            page = "list";
            ClientPhone.viewing = "";
            os.focused = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (page.equals("ginfo")) {
            manager.scroll(d);
            return true;
        }
        scroll = Math.max(0, scroll + (int) (d * 12 * (page.equals("conv") ? 1 : -1)));
        return true;
    }

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        if (!page.equals("conv") && !page.equals("list")) return false;
        scroll = Math.max(0, scroll + (int) Math.round(page.equals("conv") ? dy : -dy));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        mouseX = mx;
        mouseY = my;
        switch (page) {
            case "conv" -> renderConv(g);
            case "new" -> renderNew(g);
            case "group" -> {
                navBar(g, "Nouveau groupe", "Retour", () -> page = "new", null, null);
                picker.render(os, g, "msg", x, y + TOP + 20, w, h - TOP - 20, new ArrayList<>(ClientPhone.contacts.getAllKeys()),
                        ClientPhone::name, Ui.BLUE, () -> page = "list");
            }
            case "ginfo" -> {
                navBar(g, "Infos du groupe", "Retour", () -> page = "conv", null, null);
                manager.render(os, g, "msg", x, y + TOP + 20, w, h - TOP - 20, ClientPhone.number,
                        new ArrayList<>(ClientPhone.contacts.getAllKeys()), ClientPhone::name, Ui.BLUE, () -> page = "list");
            }
            case "pick" -> renderPick(g);
            case "pickContact" -> renderPickContact(g, false);
            case "pickConv" -> renderPickContact(g, true);
            case "photo" -> renderPhoto(g);
            default -> renderList(g);
        }
    }

    // ----- Liste -----

    private void renderList(GuiGraphics g) {
        Map<String, CompoundTag> last = new LinkedHashMap<>();
        for (CompoundTag m : ClientPhone.msgs) {
            String other = com.minephone.client.Groups.is(m.getString("t")) ? m.getString("t")
                    : m.getString("f").equals(ClientPhone.number) ? m.getString("t") : m.getString("f");
            last.remove(other);
            last.put(other, m);
        }
        List<Map.Entry<String, CompoundTag>> convs = new ArrayList<>(last.entrySet());
        convs.sort((a, b) -> Long.compare(b.getValue().getLong("id"), a.getValue().getLong("id")));
        int top = y + TOP + 34;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int ry = top - scroll;
        for (var e : convs) {
            String num = e.getKey();
            CompoundTag m = e.getValue();
            boolean unread = !m.getString("f").equals(ClientPhone.number)
                    && m.getLong("id") > PhoneScreen.MessagesUnread.seenOf(num, ClientPhone.settings().getLong("seenMsgs"));
            if (unread) Ui.circle(g, x + 5, ry + 14, 2, Ui.BLUE);
            contactAvatar(g, num, ClientPhone.name(num), x + 10, ry + 4, 20);
            Ui.text(g, Ui.clip(font, ClientPhone.name(num), w - 80), x + 36, ry + 4, Ui.fg());
            String time = Ui.day(m.getLong("ts"));
            g.drawString(font, time, x + w - 6 - font.width(time), ry + 4, Ui.sub(), false);
            g.drawString(font, Ui.clip(font, preview(m), w - 44), x + 36, ry + 15, Ui.sub(), false);
            g.fill(x + 36, ry + 27, x + w, ry + 28, Ui.sep());
            os.hit(x, ry, w, 28, () -> openConv(num));
            ry += 28;
        }
        if (convs.isEmpty()) Ui.centered(g, "Aucune conversation", x + w / 2, top + 40, Ui.sub());
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, convs.size() * 28 - (h - 60)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        largeTitle(g, "Messages", y + TOP + 14);
        Ui.scaled(g, "✎", x + w - 14, y + TOP + 2, 1.3f, Ui.BLUE, true);
        os.hit(x + w - 24, y + TOP, 22, 16, () -> {
            page = "new";
            to.value = "";
            os.focused = to;
        });
        if (!ClientPhone.online()) Ui.centered(g, ClientPhone.hasSim() ? "Hors réseau" : "Insère une carte SIM",
                x + w / 2, y + h - 22, Ui.RED);
    }

    static String preview(CompoundTag m) {
        String p = switch (m.getString("ty")) {
            case "photo" -> "Photo";
            case "contact" -> "Fiche contact : " + m.getString("tx").replaceFirst("^\\d+\\|", "");
            case "items" -> com.minephone.client.gui.ItemList.preview();
            case "link" -> m.getString("tx");
            default -> m.getString("tx");
        };
        return (m.getString("f").equals(ClientPhone.number) ? "Vous : " : "") + p;
    }

    /** Avatar d'un numéro : la photo choisie pour ce contact, sinon l'initiale. */
    static void contactAvatar(GuiGraphics g, String num, String name, int ax, int ay, int s) {
        contactAvatar(g, num, name, ax, ay, s, Ui.bg());
    }

    /** Avatar d'un contact, coins masqués avec la couleur du fond {@code mask}. */
    static void contactAvatar(GuiGraphics g, String num, String name, int ax, int ay, int s, int mask) {
        long pid = ClientPhone.contactPics.getLong(num);
        var ph = pid > 0 ? com.minephone.client.PhotoCache.get(pid) : null;
        if (ph == null) {
            avatar(g, name, ax, ay, s);
            return;
        }
        int side = Math.min(ph.w(), ph.h());
        g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
        Ui.cornerMask(g, ax, ay, s, s, s / 2, mask);
    }

    /** Avatar du propriétaire du téléphone : sa photo de profil (Réglages), sinon l'initiale. */
    static void ownerAvatar(GuiGraphics g, String name, int ax, int ay, int s, int mask) {
        long pid = ClientPhone.phoneTag().getLong("ownerPfp");
        var ph = pid > 0 ? com.minephone.client.PhotoCache.get(pid) : null;
        if (ph == null) {
            avatar(g, name, ax, ay, s);
            return;
        }
        int side = Math.min(ph.w(), ph.h());
        g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
        Ui.cornerMask(g, ax, ay, s, s, s / 2, mask);
    }

    static void avatar(GuiGraphics g, String name, int ax, int ay, int s) {
        int hash = Math.abs(name.hashCode());
        int[] cols = {0xFF8E8E93, 0xFF5E5CE6, 0xFF30B0C7, 0xFFFF9F0A, 0xFF34C759, 0xFFFF375F};
        Ui.roundRectV(g, ax, ay, s, s, s / 2, Ui.shade(cols[hash % cols.length], 1.2f), cols[hash % cols.length]);
        String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        if (Character.isDigit(ini.charAt(0))) ini = "#";
        g.drawString(Ui.font(), ini, ax + s / 2 - Ui.font().width(ini) / 2, ay + s / 2 - 4, 0xFFFFFFFF, false);
    }

    // ----- Nouveau -----

    private void renderNew(GuiGraphics g) {
        navBar(g, "Nouveau message", "Retour", () -> page = "list", null, null);
        int fy = y + TOP + 24;
        Ui.text(g, "À :", x + 6, fy + 4, Ui.sub());
        to.render(os, g, x + 24, fy, w - 30, 16, Ui.card());
        int ry = fy + 22;
        Ui.text(g, "👥 Nouveau groupe", x + 10, ry + 4, Ui.BLUE);
        os.hit(x, ry, w, 16, () -> {
            picker.reset();
            page = "group";
            os.focused = picker.name;
        });
        ry += 20;
        String q = to.value.toLowerCase();
        for (String k : ClientPhone.contacts.getAllKeys()) {
            String n = ClientPhone.contacts.getString(k);
            if (!q.isEmpty() && !n.toLowerCase().contains(q) && !k.contains(q)) continue;
            contactAvatar(g, k, n, x + 8, ry + 2, 16);
            Ui.text(g, Ui.clip(font, n, w - 40), x + 30, ry + 2, Ui.fg());
            g.drawString(font, com.minephone.item.SimCardItem.format(k), x + 30, ry + 12, Ui.sub(), false);
            os.hit(x, ry, w, 22, () -> openConv(k));
            ry += 24;
            if (ry > y + h - 30) break;
        }
        String n = resolve(to.value);
        if (n != null) button(g, "Écrire à " + ClientPhone.name(n), x + 10, y + h - 34, w - 20, 18, Ui.BLUE, () -> openConv(n));
    }

    // ----- Conversation -----

    private record Item(CompoundTag m, int hgt, List<String> lines, int bw, int bh, List<com.minephone.client.gui.ItemList.Group> groups) {}
    private int mouseX, mouseY;

    private void renderConv(GuiGraphics g) {
        ClientPhone.viewing = conv;
        int maxW = w * 7 / 10;
        List<Item> items = new ArrayList<>();
        int total = 0;
        for (CompoundTag m : ClientPhone.msgs) {
            boolean grpConv = com.minephone.client.Groups.is(conv);
            boolean mine = m.getString("f").equals(ClientPhone.number) && m.getString("t").equals(conv);
            boolean theirs = grpConv ? m.getString("t").equals(conv) && !mine
                    : m.getString("f").equals(conv) && m.getString("t").equals(ClientPhone.number);
            if (!mine && !theirs) continue;
            if (m.getString("ty").equals("photo")) {
                var p = PhotoCache.get(m.getLong("p"));
                int bw = maxW, bh = p == null ? maxW * 9 / 16 : Math.min(maxW * p.h() / Math.max(1, p.w()), maxW * 4 / 3);
                if (p != null && p.h() > p.w()) bw = bh * p.w() / p.h();
                items.add(new Item(m, bh + 6, null, bw, bh, null));
                total += bh + 6;
            } else if (m.getString("ty").equals("contact")) {
                items.add(new Item(m, 44, null, Math.min(maxW + 20, w - 16), 40, null));
                total += 44;
            } else if (m.getString("ty").equals("items")) {
                var groups = com.minephone.client.gui.ItemList.parse(m.getString("tx"));
                int bw = w - 16, bh = com.minephone.client.gui.ItemList.height(font, groups, bw - 12) + 8;
                items.add(new Item(m, bh + 4, null, bw, bh, groups));
                total += bh + 4;
            } else {
                List<String> lines = new ArrayList<>(Ui.wrap(font, m.getString("tx"), maxW - 12));
                if (theirs && grpConv) lines.add(0, "§l" + Ui.clip(font, ClientPhone.name(m.getString("f")), maxW - 12));
                if (com.minephone.client.GpsShare.parse(m.getString("tx")) != null) lines.add("§n▶ Y aller avec le GPS");
                int bw = 0;
                for (String l : lines) bw = Math.max(bw, font.width(l));
                int bh = lines.size() * 10 + 8;
                items.add(new Item(m, bh + 4, lines, bw + 14, bh, null));
                total += bh + 4;
            }
        }
        if (!items.isEmpty() && items.get(items.size() - 1).m().getLong("id") > 0) PhoneScreen.MessagesUnread.markSeen(conv);
        // « Envoyé » / « Lu » sous mon dernier message, et bulle « ••• » si l'autre écrit.
        CompoundTag lastMsg = items.isEmpty() ? null : items.get(items.size() - 1).m();
        boolean showStatus = lastMsg != null && lastMsg.getString("f").equals(ClientPhone.number);
        boolean typing = ClientPhone.isTyping("msg", conv);
        if (showStatus) total += 10;
        if (typing) total += 20;
        int top = y + TOP + 19, bottom = y + h - 30;
        int view = bottom - top;
        scroll = Math.max(0, Math.min(scroll, total - view + 10));
        com.minephone.client.gui.ItemList.Entry hovered = null;
        os.pushClip(g, x, top, x + w, bottom);
        // scroll = 0 : derniers messages en bas ; plus on remonte, plus on voit les anciens.
        int cy = total + 10 <= view ? top + 6 : bottom - 4 - total + scroll;
        for (Item it : items) {
            CompoundTag m = it.m();
            boolean mine = m.getString("f").equals(ClientPhone.number);
            int bx = mine ? x + w - it.bw() - 6 : x + 6;
            String ty = m.getString("ty");
            if (ty.equals("items")) {
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
                var h = com.minephone.client.gui.ItemList.render(g, font, it.groups(), bx + 6, cy + 5, it.bw() - 12,
                        mouseX, mouseY, Ui.BLUE, Ui.fg());
                if (h != null && mouseY >= top && mouseY < bottom) hovered = h;
            } else if (ty.equals("contact")) {
                String[] cd = m.getString("tx").split("\\|", 2);
                String cnum = cd[0], cname = cd.length > 1 ? cd[1] : cd[0];
                boolean known = ClientPhone.contacts.contains(cnum);
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
                avatar(g, cname, bx + 6, cy + 5, 18);
                g.drawString(font, "§l" + Ui.clip(font, cname, it.bw() - 34), bx + 28, cy + 5, Ui.fg(), false);
                g.drawString(font, com.minephone.item.SimCardItem.format(cnum), bx + 28, cy + 15, Ui.sub(), false);
                g.fill(bx, cy + 27, bx + it.bw(), cy + 28, Ui.sep());
                Ui.centered(g, known ? "Voir la fiche" : "Ajouter aux contacts", bx + it.bw() / 2, cy + 30, Ui.BLUE);
                String card = m.getString("tx");
                os.hit(bx, cy, it.bw(), it.bh(), () -> os.launch("phone", "card:" + card));
            } else if (ty.equals("photo")) {
                var p = PhotoCache.get(m.getLong("p"));
                if (p != null) g.blit(p.tex(), bx, cy, it.bw(), it.bh(), 0, 0, p.w(), p.h(), p.w(), p.h());
                else Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, 0xFF3A3A3C);
                Ui.cornerMask(g, bx, cy, it.bw(), it.bh(), 6, Ui.bg());
                long pid = m.getLong("p");
                os.hit(bx, cy, it.bw(), it.bh(), () -> {
                    viewPid = pid;
                    page = "photo";
                });
                os.rhit(bx, cy, it.bw(), it.bh(), () -> ClientPhone.keepPhotoMenu(os, pid));
            } else {
                int col = mine ? Ui.BLUE : (Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
                Ui.roundRect(g, bx, cy, it.bw(), it.bh(), 8, col);
                int tc = mine ? 0xFFFFFFFF : Ui.fg();
                int ly = cy + 4;
                for (String l : it.lines()) {
                    String s = ty.equals("link") ? "§n" + l : l;
                    g.drawString(font, s, bx + 7, ly, ty.equals("link") && !mine ? Ui.BLUE : tc, false);
                    ly += 10;
                }
                String txt = m.getString("tx");
                long mid = m.getLong("id");
                if (com.minephone.client.GpsShare.parse(txt) != null) {
                    os.hit(bx, cy, it.bw(), it.bh(), () -> com.minephone.client.GpsShare.go(os, txt));
                } else if (ty.equals("link")) {
                    os.hit(bx, cy, it.bw(), it.bh(), () -> os.launch("internet", txt));
                } else {
                    // Toucher une bulle : bouton « Copier » (presse-papiers).
                    os.hit(bx, cy, it.bw(), it.bh(), () -> copyId = copyId == mid ? -1 : mid);
                }
                if (copyId == mid) {
                    String lbl = "⧉ Copier";
                    int pw = font.width(lbl) + 10;
                    int px = mine ? bx - pw - 4 : bx + it.bw() + 4;
                    {
                        Ui.roundRect(g, px, cy + it.bh() / 2 - 7, pw, 14, 7, Ui.dark() ? 0xFF3A3A3C : 0xFFD1D1D6);
                        g.drawString(font, lbl, px + 5, cy + it.bh() / 2 - 4, Ui.fg(), false);
                        os.hit(px, cy + it.bh() / 2 - 7, pw, 14, () -> {
                            net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(txt);
                            ClientPhone.notify("messages", "iMessage", "Texte copié");
                            copyId = -1;
                        });
                    }
                }
            }
            cy += it.hgt();
        }
        if (showStatus) {
            CompoundTag rd = ClientPhone.reads.getCompound(conv);
            boolean read = rd.getLong("id") >= lastMsg.getLong("id");
            String st = read ? "Lu à " + Ui.time(rd.getLong("ts")) : "Envoyé";
            Ui.scaled(g, st, x + w - 8 - font.width(st) * 0.7f, cy - 1, 0.7f, Ui.sub(), false);
            cy += 10;
        }
        if (typing) {
            int bw = 30;
            Ui.roundRect(g, x + 6, cy, bw, 16, 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
            long t = System.currentTimeMillis() / 250;
            for (int i = 0; i < 3; i++) {
                int dy = (t % 3) == i ? -1 : 0;
                Ui.circle(g, x + 14 + i * 7, cy + 8 + dy, 2, Ui.GRAY);
            }
            cy += 20;
        }
        if (items.isEmpty()) Ui.centered(g, "Nouvelle conversation", x + w / 2, top + 30, Ui.sub());
        os.popClip(g);
        com.minephone.client.gui.ItemList.tooltip(g, font, hovered, mouseX, mouseY);
        // Barre de navigation
        g.fill(x, y, x + w, y + TOP, Ui.dark() ? 0xF0121212 : 0xF0F7F7F9);
        if (com.minephone.client.Groups.is(conv)) {
            navBar(g, ClientPhone.name(conv), "", this::back, "ⓘ", () -> {
                manager.open("msg", conv);
                page = "ginfo";
            });
            Ui.text(g, "☎", x + w - 30, y + TOP + 5, Ui.BLUE);
            os.hit(x + w - 34, y + TOP, 14, 18, () -> com.minephone.client.Groups.call("msg", conv));
        }
        else navBar(g, ClientPhone.name(conv), "", this::back, "☎", () -> {
            com.minephone.client.gui.apps.PhoneApp.call(conv);
        });
        // Saisie
        g.fill(x, bottom, x + w, y + h, Ui.bg());
        Ui.circle(g, x + 12, bottom + 11, 8, Ui.dark() ? 0xFF2C2C2E : 0xFFE5E5EA);
        Ui.centered(g, "+", x + 12, bottom + 7, Ui.sub());
        os.hit(x + 4, bottom + 3, 16, 16, () -> menu = !menu);
        input.render(os, g, x + 24, bottom + 3, w - 50, 16, Ui.card());
        Ui.circle(g, x + w - 14, bottom + 11, 8, input.value.isBlank() ? Ui.GRAY : Ui.BLUE);
        Ui.centered(g, "↑", x + w - 14, bottom + 7, 0xFFFFFFFF);
        os.hit(x + w - 22, bottom + 3, 16, 16, this::send);
        if (menu) {
            int my0 = bottom - 64;
            Ui.roundRect(g, x + 6, my0, 110, 60, 8, Ui.card());
            Ui.text(g, "Contact", x + 14, my0 + 46, Ui.fg());
            g.fill(x + 6, my0 + 40, x + 116, my0 + 41, Ui.sep());
            os.hit(x + 6, my0 + 40, 110, 20, () -> {
                menu = false;
                page = "pickContact";
                scroll = 0;
            });
            Ui.text(g, "Appareil photo", x + 14, my0 + 6, Ui.fg());
            Ui.text(g, "Photos", x + 14, my0 + 26, Ui.fg());
            g.fill(x + 6, my0 + 20, x + 116, my0 + 21, Ui.sep());
            os.hit(x + 6, my0, 110, 20, () -> {
                menu = false;
                CompoundTag ctx = new CompoundTag();
                ctx.putString("kind", "msg");
                ctx.putString("to", conv);
                CameraMode.enter(ctx);
            });
            os.hit(x + 6, my0 + 20, 110, 20, () -> {
                menu = false;
                page = "pick";
                scroll = 0;
            });
        }
    }

    // ----- Fiche contact : choisir le contact (à envoyer) ou la conversation (où l'envoyer) -----

    private void renderPickContact(GuiGraphics g, boolean conversation) {
        navBar(g, conversation ? "Envoyer la fiche à…" : "Partager un contact", "Annuler", () -> {
            page = conversation ? "list" : "conv";
            pendingCard = null;
        }, null, null);
        int top = y + TOP + 22;
        os.pushClip(g, x, top, x + w, y + h - 6);
        int ry = top - scroll;
        List<String> keys = new ArrayList<>(ClientPhone.contacts.getAllKeys());
        keys.sort((a, b) -> ClientPhone.contacts.getString(a).compareToIgnoreCase(ClientPhone.contacts.getString(b)));
        if (conversation && pendingCard != null) keys.removeIf(k -> pendingCard.startsWith(k + "|"));
        for (String k : keys) {
            String n = ClientPhone.contacts.getString(k);
            contactAvatar(g, k, n, x + 8, ry + 2, 16);
            Ui.text(g, Ui.clip(font, n, w - 40), x + 30, ry + 2, Ui.fg());
            g.drawString(font, com.minephone.item.SimCardItem.format(k), x + 30, ry + 12, Ui.sub(), false);
            g.fill(x + 30, ry + 22, x + w, ry + 23, Ui.sep());
            os.hit(x, ry, w, 22, () -> {
                if (conversation) openConv(k);
                else {
                    sendCard(conv, k + "|" + n);
                    page = "conv";
                }
            });
            ry += 24;
        }
        if (keys.isEmpty()) Ui.centered(g, "Aucun contact", x + w / 2, top + 20, Ui.sub());
        os.popClip(g);
    }

    // ----- Choisir une photo -----

    private void renderPick(GuiGraphics g) {
        navBar(g, "Choisir une photo", "Annuler", () -> page = "conv", null, null);
        PhotosApp.grid(this, os, g, x, y + TOP + 20, w, h - TOP - 30, scroll, pid -> {
            CompoundTag t = ClientPhone.action("send_msg");
            t.putString("to", conv);
            t.putString("type", "photo");
            t.putLong("pid", pid);
            Net.toServer(t);
            page = "conv";
            scroll = 0;
        });
    }

    private void renderPhoto(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        PhotosApp.fit(g, viewPid, x, y + TOP + 20, w, h - TOP - 40);
        long vp = viewPid;
        os.rhit(x, y + TOP + 20, w, h - TOP - 40, () -> ClientPhone.keepPhotoMenu(os, vp));
        Ui.centered(g, "Clic droit : enregistrer la photo", x + w / 2, y + h - 16, 0xFF8E8E93);
        Ui.text(g, "‹ Retour", x + 6, y + TOP + 4, Ui.BLUE);
        os.hit(x, y + TOP, 60, 16, () -> page = "conv");
    }

    @Override
    public boolean lightStatus() {
        return page.equals("photo") || Ui.dark();
    }
}
