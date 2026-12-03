package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Apps;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

import java.util.*;

/** MineChats : snaps éphémères (vus une fois, minuteur), stories de 24 h, scores entre amis. */
public class MineChatsApp extends App {
    private String page = "chats";
    private long sendPid;
    private final Set<String> targets = new LinkedHashSet<>();
    private boolean story;
    private int secs = 5;
    private final TextField caption = new TextField("Ajouter une légende…").emoji();
    private final Deque<CompoundTag> queue = new ArrayDeque<>();
    private CompoundTag current;
    private long shownAt;
    private boolean viewingStory;
    private int scroll;
    private String chatWith = "";
    private final TextField chatInput = new TextField("Envoyer un chat").emoji();
    /** Story : 0 = non, 1 = privée (amis), 2 = publique. */
    private int storyMode;
    private final TextField userField = new TextField("nom_utilisateur");
    private final TextField addField = new TextField("Nom d'utilisateur de ton ami");

    // ---------- Compte et amis ----------

    private final AppLogin login = new AppLogin("snap");

    private void renderRegister(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, Ui.SNAP);
        int cx = x + w / 2, cy = y + TOP + 14;
        Apps.drawIcon(g, "minechats", cx - 18, cy, 36);
        cy += 44;
        login.render(os, g, font, x, cy, w, 0xFF0EADFF, 0xFF000000, 0xFF555555, 0xFFFFFFFF);
    }

    private void register() {
        String u = userField.value.trim().toLowerCase();
        if (!u.matches("[a-z0-9._]{3,16}")) {
            ClientPhone.notify("minechats", "MineChats", "Nom invalide : 3 à 16 caractères (a-z, 0-9, . _)");
            return;
        }
        CompoundTag t = ClientPhone.action("snap_register");
        t.putString("user", u);
        Net.toServer(t);
        os.focused = null;
    }

    private void friendAction(String a, String num) {
        CompoundTag t = ClientPhone.action(a);
        t.putString("num", num);
        Net.toServer(t);
    }

    private void addByName(String user) {
        if (user.isBlank()) return;
        CompoundTag t = ClientPhone.action("snap_add");
        t.putString("user", user.trim().toLowerCase());
        Net.toServer(t);
        addField.value = "";
    }

    private int smallBtn(GuiGraphics g, String label, int rx, int ry, int color, int text, Runnable r) {
        int bw = font.width(label) + 10;
        Ui.roundRect(g, rx - bw, ry, bw, 13, 6, color);
        g.drawString(font, label, rx - bw + 5, ry + 3, text, false);
        os.hit(rx - bw, ry, bw, 13, r);
        return bw;
    }

    private void personRow(GuiGraphics g, int ry, String num) {
        MessagesApp.avatar(g, ClientPhone.snapName(num), x + 8, ry + 2, 18);
        Ui.text(g, Ui.clip(font, ClientPhone.snapName(num), w - 110), x + 30, ry + 7, Ui.fg());
    }

    private void renderAdd(GuiGraphics g) {
        int bg = Ui.dark() ? 0xFF000000 : 0xFFFFFFFF;
        g.fill(x, y, x + w, y + h, bg);
        int top = y + TOP + 22;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int ry = top + 4 - scroll;
        Ui.roundRect(g, x + 8, ry, w - 16, 22, 8, Ui.SNAP);
        Ui.centered(g, "Mon nom : " + ClientPhone.snapMe, x + w / 2, ry + 7, 0xFF000000);
        ry += 28;
        addField.maxLen = 16;
        addField.onEnter = this::addByName;
        addField.render(os, g, x + 8, ry, w - 70, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        button(g, "Ajouter", x + w - 58, ry, 50, 16, 0xFF0EADFF, () -> addByName(addField.value));
        ry += 24;
        if (!ClientPhone.snapIn.isEmpty()) {
            Ui.text(g, "Demandes reçues", x + 8, ry, Ui.sub());
            ry += 12;
            for (String n : new ArrayList<>(ClientPhone.snapIn)) {
                personRow(g, ry, n);
                int bw = smallBtn(g, "Accepter", x + w - 8, ry + 5, 0xFF0EADFF, 0xFFFFFFFF, () -> friendAction("snap_accept", n));
                smallBtn(g, "✕", x + w - 12 - bw, ry + 5, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0, Ui.fg(), () -> friendAction("snap_decline", n));
                ry += 24;
            }
            ry += 4;
        }
        if (!ClientPhone.snapOut.isEmpty()) {
            Ui.text(g, "Demandes envoyées", x + 8, ry, Ui.sub());
            ry += 12;
            for (String n : new ArrayList<>(ClientPhone.snapOut)) {
                personRow(g, ry, n);
                smallBtn(g, "Annuler", x + w - 8, ry + 5, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0, Ui.fg(), () -> friendAction("snap_remove", n));
                ry += 24;
            }
            ry += 4;
        }
        Ui.text(g, "Mes amis (" + ClientPhone.snapFriends.size() + ")", x + 8, ry, Ui.sub());
        ry += 12;
        for (String n : new ArrayList<>(ClientPhone.snapFriends)) {
            personRow(g, ry, n);
            smallBtn(g, "Retirer", x + w - 8, ry + 5, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0, Ui.fg(), () -> friendAction("snap_remove", n));
            ry += 24;
        }
        if (ClientPhone.snapFriends.isEmpty()) {
            g.drawString(font, "Aucun ami pour l'instant", x + 10, ry, Ui.sub(), false);
            ry += 14;
        }
        ry += 4;
        // Suggestions : comptes MineChats du serveur pas encore amis
        boolean head = false;
        for (String n : ClientPhone.snapUsers.getAllKeys()) {
            if (n.equals(ClientPhone.snapKey) || ClientPhone.snapFriends.contains(n) || ClientPhone.snapOut.contains(n)
                    || ClientPhone.snapIn.contains(n)) continue;
            if (!head) {
                Ui.text(g, "Suggestions", x + 8, ry, Ui.sub());
                ry += 12;
                head = true;
            }
            personRow(g, ry, n);
            String u = ClientPhone.snapUsers.getString(n);
            smallBtn(g, "+ Ajouter", x + w - 8, ry + 5, Ui.SNAP, 0xFF000000, () -> addByName(u));
            ry += 24;
        }
        int content = ry + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
        g.fill(x, y, x + w, top, bg);
        navBar(g, "Ajouter des amis", "Retour", () -> {
            page = "chats";
            scroll = 0;
            os.focused = null;
        }, null, null);
    }

    private final com.minephone.client.Groups.Picker picker = new com.minephone.client.Groups.Picker();
    private final com.minephone.client.Groups.Manager manager = new com.minephone.client.Groups.Manager();
    private final AppLogin.Settings account = new AppLogin.Settings("snap");

    /** Le chat {@code sn} appartient à la discussion {@code f} (ami ou groupe) ; [reçu, envoyé]. */
    private static boolean[] side(CompoundTag sn, String f) {
        String me = ClientPhone.snapKey;
        if (com.minephone.client.Groups.is(f)) {
            boolean in = sn.getString("t").equals(f);
            return new boolean[]{in && !sn.getString("f").equals(me), in && sn.getString("f").equals(me)};
        }
        return new boolean[]{sn.getString("f").equals(f) && sn.getString("t").equals(me), sn.getString("t").equals(f) && sn.getString("f").equals(me)};
    }

    @Override
    public void open(String arg) {
        if (com.minephone.client.Groups.is(arg)) openChat(arg);
        caption.maxLen = 80;
        chatInput.maxLen = 300;
        chatInput.onEnter = v -> sendText();
        AppLogin.send("snap_sync", new CompoundTag());
        if (arg.startsWith("send:")) {
            String[] parts = arg.substring(5).split(":");
            sendPid = Long.parseLong(parts[0]);
            page = "send";
            targets.clear();
            if (parts.length > 1) targets.add(parts[1]);
            storyMode = 0;
            caption.value = "";
        }
    }

    @Override
    public boolean back() {
        if (page.equals("ginfo")) {
            page = "chat";
            os.focused = null;
            return true;
        }
        if (page.equals("view")) {
            endView();
            return true;
        }
        if (page.equals("send") || page.equals("chat") || page.equals("add") || page.equals("group") || page.equals("me")) {
            page = "chats";
            chatWith = "";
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
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private void takeSnap() {
        takeSnap(null);
    }

    private void takeSnap(String to) {
        if (!ClientPhone.internet()) {
            ClientPhone.notify("minechats", "MineChats", "Pas de connexion");
            return;
        }
        CompoundTag ctx = new CompoundTag();
        ctx.putString("kind", "snap");
        ctx.putBoolean("nogal", true);
        if (to != null) ctx.putString("to", to);
        CameraMode.enter(ctx);
    }

    @Override
    public void tick() {
        if (page.equals("chat") && os.focused == chatInput && !chatInput.value.isBlank()) ClientPhone.sendTyping("snap", chatWith);
        if (page.equals("view") && current != null) {
            long life = life(current);
            if (System.currentTimeMillis() - shownAt > life) next();
        }
    }

    /** Durée d'affichage : celle de la vidéo, sinon le minuteur du snap (5 s pour une story). */
    private long life(CompoundTag s) {
        long pid = s.getLong("p");
        if (com.minephone.client.VideoCache.isVideo(pid)) return (long) (com.minephone.client.VideoCache.seconds(pid) * 1000);
        return (viewingStory ? 5 : s.getInt("s")) * 1000L;
    }

    private void startView(List<CompoundTag> list, boolean stories) {
        queue.clear();
        queue.addAll(list);
        viewingStory = stories;
        page = "view";
        next();
    }

    private void next() {
        current = queue.pollFirst();
        if (current == null) {
            endView();
            return;
        }
        shownAt = System.currentTimeMillis();
        if (com.minephone.client.VideoCache.isVideo(current.getLong("p"))) com.minephone.client.VideoCache.play(current.getLong("p"));
        if (!viewingStory) {
            CompoundTag t = ClientPhone.action("snap_open");
            t.putLong("sid", current.getLong("id"));
            Net.toServer(t);
        }
    }

    private void endView() {
        current = null;
        queue.clear();
        page = viewingStory ? "stories" : chatWith.isEmpty() ? "chats" : "chat";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (ClientPhone.snapMe.isEmpty() && !page.equals("view")) {
            renderRegister(g);
            return;
        }
        switch (page) {
            case "add" -> renderAdd(g);
            case "view" -> renderView(g);
            case "send" -> renderSend(g);
            case "chat" -> renderChat(g);
            case "group" -> {
                g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                navBar(g, "Nouveau groupe", "Retour", this::back, null, null);
                picker.render(os, g, "snap", x, y + TOP + 20, w, h - TOP - 20, new ArrayList<>(ClientPhone.snapFriends),
                        ClientPhone::snapName, 0xFF0EADFF, () -> page = "chats");
            }
            case "me" -> {
                g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                navBar(g, "Mon compte", "Retour", () -> page = "chats", null, null);
                MessagesApp.avatar(g, ClientPhone.snapMe, x + w / 2 - 18, y + TOP + 24, 36);
                Ui.centered(g, "@" + ClientPhone.snapMe, x + w / 2, y + TOP + 64, Ui.fg());
                account.render(os, g, font, x, y + TOP + 80, w, 0xFF0EADFF, Ui.sub(), Ui.dark() ? 0xFF2C2C2E : 0xFFEFEFF4);
            }
            case "ginfo" -> {
                g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                navBar(g, "Infos du groupe", "Retour", this::back, null, null);
                manager.render(os, g, "snap", x, y + TOP + 20, w, h - TOP - 20, ClientPhone.snapKey,
                        new ArrayList<>(ClientPhone.snapFriends), ClientPhone::snapName, 0xFF0EADFF, () -> {
                            page = "chats";
                            chatWith = "";
                            ClientPhone.viewing = "";
                        });
            }
            default -> renderMain(g);
        }
    }

    @Override
    public void close() {
        ClientPhone.viewing = "";
    }

    private void openChat(String f) {
        chatWith = f;
        page = "chat";
        scroll = 0;
        os.focused = chatInput;
        if (!com.minephone.client.GpsShare.pending.isEmpty()) chatInput.value = com.minephone.client.GpsShare.take();
    }

    private void sendText() {
        String tx = chatInput.value.trim();
        if (tx.isEmpty() || chatWith.isEmpty()) return;
        if (!ClientPhone.internet()) {
            ClientPhone.notify("minechats", "MineChats", "Pas de connexion");
            return;
        }
        CompoundTag t = ClientPhone.action("snap_text");
        t.putString("to", chatWith);
        t.putString("tx", tx);
        Net.toServer(t);
        chatInput.value = "";
        scroll = 0;
    }

    private static boolean isText(CompoundTag s) {
        return s.getString("ty").equals("text");
    }

    private record Line(CompoundTag s, boolean head, List<String> lines, int hgt) {}

    /** Discussion avec un ami : messages texte et snaps mélangés. */
    private void renderChat(GuiGraphics g) {
        ClientPhone.viewing = "mc:" + chatWith;
        int bg = Ui.dark() ? 0xFF000000 : 0xFFFFFFFF;
        g.fill(x, y, x + w, y + h, bg);
        String fname = ClientPhone.snapName(chatWith);
        List<Line> items = new ArrayList<>();
        int total = 0;
        String lastAuthor = "";
        for (CompoundTag sn : ClientPhone.snaps) {
            boolean[] sd = side(sn, chatWith);
            boolean toMe = sd[0], fromMe = sd[1];
            if (!toMe && !fromMe) continue;
            // Les chats reçus sont « vus » dès qu'on ouvre la discussion.
            if (toMe && isText(sn) && !sn.getBoolean("o")) {
                sn.putBoolean("o", true);
                CompoundTag t = ClientPhone.action("snap_open");
                t.putLong("sid", sn.getLong("id"));
                Net.toServer(t);
            }
            boolean head = !sn.getString("f").equals(lastAuthor);
            lastAuthor = sn.getString("f");
            List<String> lines = isText(sn) ? new ArrayList<>(Ui.wrap(font, sn.getString("tx"), w - 22)) : List.of();
            if (isText(sn) && com.minephone.client.GpsShare.parse(sn.getString("tx")) != null) lines.add("§n▶ Y aller avec le GPS");
            int hh = (head ? 12 : 0) + (isText(sn) ? lines.size() * 10 : 14) + 3;
            items.add(new Line(sn, head, lines, hh));
            total += hh;
        }
        CompoundTag lastSn = items.isEmpty() ? null : items.get(items.size() - 1).s();
        boolean showStatus = lastSn != null && lastSn.getString("f").equals(ClientPhone.snapKey);
        boolean typing = ClientPhone.isTyping("snap", chatWith);
        if (showStatus) total += 10;
        if (typing) total += 14;
        int top = y + TOP + 22, bottom = y + h - 28;
        scroll = Math.max(0, Math.min(scroll, total - (bottom - top) + 6));
        os.pushClip(g, x, top, x + w, bottom);
        int cy = total + 6 <= bottom - top ? top + 4 : bottom - 4 - total + scroll;
        for (Line it : items) {
            CompoundTag sn = it.s();
            boolean mine = sn.getString("f").equals(ClientPhone.snapKey);
            int col = mine ? 0xFFF23C57 : 0xFF0EADFF;
            int ly = cy;
            if (it.head()) {
                Ui.scaled(g, mine ? "MOI" : ClientPhone.snapName(sn.getString("f")).toUpperCase(), x + 8, ly + 2, 0.75f, col, false);
                ly += 12;
            }
            g.fill(x + 6, ly, x + 7, cy + it.hgt() - 3, col);
            if (isText(sn)) {
                String stx = sn.getString("tx");
                if (com.minephone.client.GpsShare.parse(stx) != null) os.hit(x + 6, ly, w - 12, it.lines().size() * 10, () -> com.minephone.client.GpsShare.go(os, stx));
                for (String l : it.lines()) {
                    g.drawString(font, l, x + 11, ly, Ui.fg(), false);
                    ly += 10;
                }
            } else {
                boolean unread = !mine && !sn.getBoolean("o");
                String label = mine ? (sn.getBoolean("o") ? "▷ Snap ouvert" : "► Snap envoyé")
                        : unread ? "■ Nouveau snap — touche pour voir" : "□ Snap ouvert";
                Ui.roundRect(g, x + 10, ly, w - 20, 12, 4, Ui.dark() ? 0xFF1C1C1E : 0xFFF2F2F7);
                g.drawString(font, Ui.clip(font, label, w - 28), x + 14, ly + 2, unread ? Ui.RED : mine ? col : Ui.sub(), false);
                if (unread) os.hit(x + 10, ly, w - 20, 12, () -> startView(List.of(sn), false));
            }
            cy += it.hgt();
        }
        if (showStatus) {
            boolean seen = lastSn.getBoolean("o");
            String st = isText(lastSn) ? (seen ? "Vu" : "Envoyé") : (seen ? "Ouvert" : "Envoyé");
            Ui.scaled(g, st, x + 11, cy - 1, 0.7f, seen ? Ui.sub() : 0xFF0EADFF, false);
            cy += 10;
        }
        if (typing) {
            String dots = ".".repeat((int) (System.currentTimeMillis() / 400 % 3) + 1);
            Ui.scaled(g, fname + " est en train d'écrire" + dots, x + 11, cy + 2, 0.75f, 0xFF0EADFF, false);
            cy += 14;
        }
        if (items.isEmpty()) Ui.centered(g, "Dis bonjour à " + Ui.clip(font, fname, w - 80) + " !", x + w / 2, top + 30, Ui.sub());
        os.popClip(g);
        // En-tête
        g.fill(x, y, x + w, top, bg);
        g.fill(x, top - 1, x + w, top, Ui.sep());
        Ui.text(g, "‹", x + 6, y + TOP + 6, Ui.fg());
        os.hit(x, y + TOP, 18, 20, this::back);
        MessagesApp.avatar(g, fname, x + 18, y + TOP + 3, 14);
        Ui.text(g, Ui.clip(font, fname, w - 80), x + 36, y + TOP + 6, Ui.fg());
        if (com.minephone.client.Groups.is(chatWith)) {
            Ui.scaled(g, "ⓘ", x + w - 14, y + TOP + 4, 1.3f, Ui.fg(), true);
            os.hit(x + w - 24, y + TOP, 22, 20, () -> {
                manager.open("snap", chatWith);
                page = "ginfo";
            });
        } else {
            Ui.scaled(g, "◉", x + w - 14, y + TOP + 4, 1.3f, Ui.fg(), true);
            os.hit(x + w - 24, y + TOP, 22, 20, () -> takeSnap(chatWith));
        }
        // Saisie
        g.fill(x, bottom, x + w, y + h, bg);
        Ui.circle(g, x + 13, bottom + 12, 9, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        Ui.centered(g, "◉", x + 13, bottom + 8, Ui.fg());
        if (!com.minephone.client.Groups.is(chatWith)) os.hit(x + 4, bottom + 3, 18, 18, () -> takeSnap(chatWith));
        chatInput.render(os, g, x + 26, bottom + 4, w - 32, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
    }

    /** Amis MineChats, triés par dernière activité. */
    private List<String> friends() {
        Set<String> s = new LinkedHashSet<>();
        for (int i = ClientPhone.snaps.size() - 1; i >= 0; i--) {
            CompoundTag sn = ClientPhone.snaps.get(i);
            String o = sn.getString("f").equals(ClientPhone.snapKey) ? sn.getString("t") : sn.getString("f");
            if (com.minephone.client.Groups.is(sn.getString("t")) && com.minephone.client.Groups.get("snap", sn.getString("t")) != null) s.add(sn.getString("t"));
            else if (ClientPhone.snapFriends.contains(o)) s.add(o);
        }
        for (CompoundTag gr : com.minephone.client.Groups.of("snap")) s.add(gr.getString("id"));
        s.addAll(ClientPhone.snapFriends);
        s.remove(ClientPhone.snapKey);
        return new ArrayList<>(s);
    }

    private void renderMain(GuiGraphics g) {
        boolean stories = page.equals("stories");
        g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        int top = y + TOP + 26;
        os.pushClip(g, x, top, x + w, y + h - 52);
        int ry = top + 2 - scroll;
        if (!stories) {
            Ui.text(g, "👥 Nouveau groupe", x + 10, ry + 2, 0xFF0EADFF);
            os.hit(x, ry - 2, w, 14, () -> {
                picker.reset();
                page = "group";
                os.focused = picker.name;
            });
            ry += 16;
            for (String f : friends()) {
                List<CompoundTag> unread = new ArrayList<>();
                int unreadText = 0;
                CompoundTag lastSent = null, lastAny = null;
                for (CompoundTag sn : ClientPhone.snaps) {
                    boolean[] sd = side(sn, f);
                    boolean toMe = sd[0], fromMe = sd[1];
                    if (toMe && !sn.getBoolean("o")) {
                        if (isText(sn)) unreadText++;
                        else unread.add(sn);
                    }
                    if (fromMe) lastSent = sn;
                    if (toMe || fromMe) lastAny = sn;
                }
                MessagesApp.avatar(g, ClientPhone.snapName(f), x + 8, ry + 3, 22);
                Ui.text(g, Ui.clip(font, ClientPhone.snapName(f), w - 90), x + 36, ry + 4, Ui.fg());
                String status;
                int col;
                if (!unread.isEmpty()) {
                    status = "■ Nouveau snap" + (unread.size() > 1 ? " (" + unread.size() + ")" : "");
                    col = Ui.RED;
                } else if (unreadText > 0) {
                    status = "■ Nouveau chat" + (unreadText > 1 ? " (" + unreadText + ")" : "");
                    col = 0xFF0EADFF;
                } else if (lastAny != null && lastAny == lastSent) {
                    boolean txt = isText(lastSent);
                    status = lastSent.getBoolean("o") ? (txt ? "▷ Vu" : "▷ Ouvert") : "► Envoyé";
                    col = lastSent.getBoolean("o") ? Ui.sub() : (txt ? 0xFF0EADFF : 0xFFFF3B6A);
                } else if (lastAny != null) {
                    status = isText(lastAny) ? "□ Chat reçu" : "□ Reçu";
                    col = Ui.sub();
                } else {
                    status = "Touche pour discuter";
                    col = Ui.sub();
                }
                String when = lastAny == null ? "" : " · " + Ui.day(lastAny.getLong("ts"));
                g.drawString(font, Ui.clip(font, status + when, w - 80), x + 36, ry + 15, col, false);
                int sc = ClientPhone.scores.getInt(f);
                if (sc > 0) {
                    String sco = sc + " ✦";
                    g.drawString(font, sco, x + w - 26 - font.width(sco), ry + 9, 0xFFFF9500, false);
                }
                // Raccourci appareil photo pour snapper directement cet ami
                if (!com.minephone.client.Groups.is(f)) {
                    Ui.scaled(g, "◉", x + w - 12, ry + 8, 1.2f, Ui.sub(), true);
                    os.hit(x + w - 22, ry, 22, 28, () -> takeSnap(f));
                }
                g.fill(x + 36, ry + 28, x + w, ry + 29, Ui.sep());
                os.hit(x, ry, w - 22, 28, () -> {
                    if (!unread.isEmpty()) {
                        chatWith = "";
                        startView(unread, false);
                    } else openChat(f);
                });
                ry += 30;
            }
            if (friends().isEmpty()) {
                Ui.centered(g, "Ajoute des amis avec", x + w / 2, top + 30, Ui.sub());
                Ui.centered(g, "le bouton + en haut à droite !", x + w / 2, top + 42, Ui.sub());
            }
        } else {
            ClientPhone.stories.removeIf(s -> System.currentTimeMillis() - s.getLong("ts") > 24L * 3600 * 1000);
            Map<String, List<CompoundTag>> friendsBy = new LinkedHashMap<>(), publicBy = new LinkedHashMap<>();
            for (CompoundTag s : ClientPhone.stories) {
                String f = s.getString("f");
                boolean friend = f.equals(ClientPhone.snapKey) || ClientPhone.snapFriends.contains(f);
                if (friend) friendsBy.computeIfAbsent(f, k -> new ArrayList<>()).add(s);
                else if (s.getBoolean("pub")) publicBy.computeIfAbsent(f, k -> new ArrayList<>()).add(s);
            }
            Ui.text(g, "Amis", x + 8, ry, Ui.fg());
            ry += 12;
            ry = storyGrid(g, friendsBy, ry, false);
            if (friendsBy.isEmpty()) {
                g.drawString(font, "Aucune story d'amis", x + 10, ry, Ui.sub(), false);
                ry += 14;
            }
            ry += 6;
            Ui.text(g, "Découvrir · Suggestions publiques", x + 8, ry, Ui.fg());
            ry += 12;
            ry = storyGrid(g, publicBy, ry, true);
            if (publicBy.isEmpty()) {
                g.drawString(font, "Aucune story publique", x + 10, ry, Ui.sub(), false);
                ry += 14;
            }
        }
        int contentH = ry + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, contentH - (y + h - 52 - top)));
        mainChrome(g, stories, top);
    }

    /** Grille de stories (2 colonnes) ; {@code suggest} = comptes non amis avec bouton « + Ajouter ». */
    private int storyGrid(GuiGraphics g, Map<String, List<CompoundTag>> by, int ry, boolean suggest) {
        {
            int cols = 2, cw = (w - 24) / cols, ch = cw * 3 / 2;
            int i = 0;
            for (var e : by.entrySet()) {
                int sx = x + 8 + (i % cols) * (cw + 8), sy = ry + (i / cols) * (ch + 8);
                CompoundTag last = e.getValue().get(e.getValue().size() - 1);
                var p = com.minephone.client.PhotoCache.get(last.getLong("p"));
                if (p != null) {
                    int side = Math.min(p.w(), p.h() * 2 / 3);
                    g.blit(p.tex(), sx, sy, cw, ch, (p.w() - side) / 2f, 0, side, Math.min(p.h(), side * 3 / 2), p.w(), p.h());
                } else Ui.roundRect(g, sx, sy, cw, ch, 8, 0xFF3A3A3C);
                Ui.cornerMask(g, sx, sy, cw, ch, 8, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                String nm = e.getKey().equals(ClientPhone.snapKey) ? "Ma story" : ClientPhone.snapName(e.getKey());
                if (last.getBoolean("pub") && !suggest) {
                    Ui.roundRect(g, sx + 3, sy + 3, 34, 11, 5, 0xC0000000);
                    Ui.scaled(g, "Public", sx + 20, sy + 5, 0.7f, 0xFFFFFFFF, true);
                }
                g.fillGradient(sx, sy + ch - 18, sx + cw, sy + ch, 0x00000000, 0xC0000000);
                g.drawString(font, Ui.clip(font, nm, cw - 6), sx + 4, sy + ch - 11, 0xFFFFFFFF, false);
                int count = e.getValue().size();
                if (count > 1) {
                    String c = String.valueOf(count);
                    int bw = Math.max(12, font.width(c) + 6);
                    Ui.roundRect(g, sx + cw - bw - 3, sy + 3, bw, 12, 6, 0xE0000000);
                    g.drawString(font, c, sx + cw - 3 - bw / 2 - font.width(c) / 2, sy + 5, 0xFFFFFFFF, false);
                }
                List<CompoundTag> list = e.getValue();
                if (suggest) {
                    // Compte non ami : bouton d'ajout (ou « Demandé »)
                    String num = e.getKey();
                    boolean asked = ClientPhone.snapOut.contains(num);
                    int bw = 44, bx = sx + cw - bw - 3, byy = sy + ch - 32;
                    Ui.roundRect(g, bx, byy, bw, 12, 6, asked ? 0xC0000000 : Ui.SNAP);
                    Ui.scaled(g, asked ? "Demandé" : "+ Ajouter", bx + bw / 2f, byy + 3, 0.7f, asked ? 0xFFFFFFFF : 0xFF000000, true);
                    String u = ClientPhone.snapUsers.getString(num);
                    if (!asked) os.hit(bx, byy, bw, 12, () -> addByName(u));
                }
                os.hit(sx, sy, cw, ch, () -> startView(list, true));
                i++;
            }
            ry += ((i + 1) / 2) * (ch + 8);
        }
        return ry;
    }

    private void mainChrome(GuiGraphics g, boolean stories, int top) {
        // En-tête
        g.fill(x, y, x + w, top, Ui.SNAP);
        Ui.circle(g, x + 16, y + TOP + 12, 8, 0xFFFFFFFF);
        Ui.centered(g, "☺", x + 16, y + TOP + 8, 0xFF000000);
        os.hit(x + 4, y + TOP, 24, 24, () -> {
            account.open(ClientPhone.snapMe);
            page = "me";
        });
        Ui.scaled(g, stories ? "Stories" : "Discussions", x + w / 2f, y + TOP + 6, 1.3f, 0xFF000000, true);
        // Ajouter des amis (+ pastille si demandes reçues)
        Ui.circle(g, x + w - 16, y + TOP + 12, 8, 0xFFFFFFFF);
        Ui.centered(g, "+", x + w - 16, y + TOP + 8, 0xFF000000);
        if (!ClientPhone.snapIn.isEmpty()) {
            Ui.circle(g, x + w - 9, y + TOP + 5, 4, Ui.RED);
            Ui.scaled(g, String.valueOf(ClientPhone.snapIn.size()), x + w - 9, y + TOP + 3, 0.6f, 0xFFFFFFFF, true);
        }
        os.hit(x + w - 26, y + TOP, 24, 24, () -> {
            page = "add";
            scroll = 0;
        });
        // Barre du bas : chats, appareil photo, stories
        int by = y + h - 52;
        g.fill(x, by, x + w, y + h, 0xFF000000);
        Ui.scaled(g, "✉", x + w / 6f, by + 12, 1.4f, stories ? 0xFF8E8E93 : Ui.SNAP, true);
        os.hit(x, by, w / 3, 40, () -> {
            page = "chats";
            scroll = 0;
        });
        Ui.circle(g, x + w / 2, by + 20, 15, 0xFFFFFFFF);
        Ui.circle(g, x + w / 2, by + 20, 12, 0xFF000000);
        os.hit(x + w / 2 - 15, by + 5, 30, 30, this::takeSnap);
        Ui.scaled(g, "◎", x + w * 5 / 6f, by + 12, 1.4f, stories ? Ui.SNAP : 0xFF8E8E93, true);
        os.hit(x + w * 2 / 3, by, w / 3, 40, () -> {
            page = "stories";
            scroll = 0;
        });
    }

    private void renderView(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (current == null) return;
        PhotosApp.fit(g, current.getLong("p"), x, y, w, h);
        String cap = current.getString("cap");
        if (!cap.isEmpty()) {
            int cy = y + h * 2 / 3;
            g.fill(x, cy, x + w, cy + 14, 0x90000000);
            Ui.centered(g, Ui.clip(font, cap, w - 8), x + w / 2, cy + 3, 0xFFFFFFFF);
        }
        long life = life(current);
        float left = 1 - Math.min(1, (System.currentTimeMillis() - shownAt) / (float) life);
        String who = current.getString("f").equals(ClientPhone.snapKey) ? "Moi" : ClientPhone.snapName(current.getString("f"));
        g.drawString(font, Ui.clip(font, who, w - 50), x + 8, y + TOP + 4, 0xFFFFFFFF, true);
        g.drawString(font, Ui.day(current.getLong("ts")), x + 8, y + TOP + 14, 0xFFCCCCCC, true);
        // compte à rebours
        int cx = x + w - 16, cy = y + TOP + 10;
        Ui.circle(g, cx, cy, 7, 0x80FFFFFF);
        Ui.centered(g, String.valueOf((int) Math.ceil(left * life / 1000)), cx, cy - 4, 0xFFFFFFFF);
        g.fill(x, y + TOP - 2, x + w, y + TOP, 0x50FFFFFF);
        g.fill(x, y + TOP - 2, (int) (x + w * (1 - left)), y + TOP, 0xFFFFFFFF);
        os.hit(x, y, w, h, this::next);
    }

    private void renderSend(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        int ph = h / 3;
        PhotosApp.fit(g, sendPid, x + 8, y + TOP + 4, w - 16, ph);
        int cy = y + TOP + 8 + ph;
        caption.render(os, g, x + 8, cy, w - 16, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        cy += 20;
        g.drawString(font, "Durée :", x + 8, cy + 3, Ui.sub(), false);
        int[] opts = {3, 5, 10};
        for (int i = 0; i < 3; i++) {
            int bx = x + 50 + i * 30;
            int s = opts[i];
            Ui.roundRect(g, bx, cy, 26, 14, 7, secs == s ? Ui.SNAP : (Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0));
            Ui.centered(g, s + "s", bx + 13, cy + 3, secs == s ? 0xFF000000 : Ui.fg());
            os.hit(bx, cy, 26, 14, () -> secs = s);
        }
        cy += 20;
        int listBottom = y + h - 36;
        os.pushClip(g, x, cy, x + w, listBottom);
        int ry = cy - scroll;
        ry = check(g, ry, "Ma story · Privée (amis)", storyMode == 1, () -> storyMode = storyMode == 1 ? 0 : 1);
        ry = check(g, ry, "Story publique (tout le monde)", storyMode == 2, () -> storyMode = storyMode == 2 ? 0 : 2);
        for (String f : friends()) {
            boolean on = targets.contains(f);
            ry = check(g, ry, ClientPhone.snapName(f), on, () -> {
                if (!targets.remove(f)) targets.add(f);
            });
        }
        os.popClip(g);
        boolean ok = storyMode > 0 || !targets.isEmpty();
        Ui.roundRect(g, x + 8, y + h - 32, w - 16, 18, 9, ok ? 0xFF0EADFF : Ui.GRAY);
        Ui.centered(g, "Envoyer ►", x + w / 2, y + h - 27, 0xFFFFFFFF);
        os.hit(x + 8, y + h - 32, w - 16, 18, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action("snap_send");
            t.putLong("pid", sendPid);
            t.putString("cap", caption.value);
            t.putInt("secs", secs);
            t.putBoolean("story", storyMode > 0);
            t.putBoolean("pub", storyMode == 2);
            ListTag l = new ListTag();
            for (String f : targets) l.add(StringTag.valueOf(f));
            t.put("to", l);
            Net.toServer(t);
            page = "chats";
            ClientPhone.notify("minechats", "MineChats", "Snap envoyé !");
        });
    }

    private int check(GuiGraphics g, int ry, String label, boolean on, Runnable r) {
        Ui.text(g, Ui.clip(font, label, w - 40), x + 10, ry + 5, Ui.fg());
        Ui.circle(g, x + w - 16, ry + 9, 6, on ? 0xFF0EADFF : Ui.sep());
        if (on) Ui.centered(g, "✔", x + w - 16, ry + 5, 0xFFFFFFFF);
        g.fill(x + 10, ry + 19, x + w, ry + 20, Ui.sep());
        os.hit(x, ry, w, 20, r);
        return ry + 20;
    }

    @Override
    public boolean lightStatus() {
        return page.equals("view") || Ui.dark() && !page.equals("chats") && !page.equals("stories");
    }
}
