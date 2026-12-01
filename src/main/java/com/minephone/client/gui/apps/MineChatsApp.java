package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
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
    private final TextField caption = new TextField("Ajouter une légende…");
    private final Deque<CompoundTag> queue = new ArrayDeque<>();
    private CompoundTag current;
    private long shownAt;
    private boolean viewingStory;
    private int scroll;
    private String chatWith = "";
    private final TextField chatInput = new TextField("Envoyer un chat");

    @Override
    public void open(String arg) {
        caption.maxLen = 80;
        chatInput.maxLen = 300;
        chatInput.onEnter = v -> sendText();
        if (arg.startsWith("send:")) {
            String[] parts = arg.substring(5).split(":");
            sendPid = Long.parseLong(parts[0]);
            page = "send";
            targets.clear();
            if (parts.length > 1) targets.add(parts[1]);
            story = false;
            caption.value = "";
        }
    }

    @Override
    public boolean back() {
        if (page.equals("view")) {
            endView();
            return true;
        }
        if (page.equals("send") || page.equals("chat")) {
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
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private void takeSnap() {
        takeSnap(null);
    }

    private void takeSnap(String to) {
        if (!ClientPhone.online()) {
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
            long life = (viewingStory ? 5 : current.getInt("s")) * 1000L;
            if (System.currentTimeMillis() - shownAt > life) next();
        }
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
        switch (page) {
            case "view" -> renderView(g);
            case "send" -> renderSend(g);
            case "chat" -> renderChat(g);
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
    }

    private void sendText() {
        String tx = chatInput.value.trim();
        if (tx.isEmpty() || chatWith.isEmpty()) return;
        if (!ClientPhone.online()) {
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
        String fname = ClientPhone.name(chatWith);
        List<Line> items = new ArrayList<>();
        int total = 0;
        String lastAuthor = "";
        for (CompoundTag sn : ClientPhone.snaps) {
            boolean toMe = sn.getString("f").equals(chatWith) && sn.getString("t").equals(ClientPhone.number);
            boolean fromMe = sn.getString("t").equals(chatWith) && sn.getString("f").equals(ClientPhone.number);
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
            List<String> lines = isText(sn) ? Ui.wrap(font, sn.getString("tx"), w - 22) : List.of();
            int hh = (head ? 12 : 0) + (isText(sn) ? lines.size() * 10 : 14) + 3;
            items.add(new Line(sn, head, lines, hh));
            total += hh;
        }
        CompoundTag lastSn = items.isEmpty() ? null : items.get(items.size() - 1).s();
        boolean showStatus = lastSn != null && lastSn.getString("f").equals(ClientPhone.number);
        boolean typing = ClientPhone.isTyping("snap", chatWith);
        if (showStatus) total += 10;
        if (typing) total += 14;
        int top = y + TOP + 22, bottom = y + h - 28;
        scroll = Math.max(0, Math.min(scroll, total - (bottom - top) + 6));
        os.pushClip(g, x, top, x + w, bottom);
        int cy = total + 6 <= bottom - top ? top + 4 : bottom - 4 - total + scroll;
        for (Line it : items) {
            CompoundTag sn = it.s();
            boolean mine = sn.getString("f").equals(ClientPhone.number);
            int col = mine ? 0xFFF23C57 : 0xFF0EADFF;
            int ly = cy;
            if (it.head()) {
                Ui.scaled(g, mine ? "MOI" : fname.toUpperCase(), x + 8, ly + 2, 0.75f, col, false);
                ly += 12;
            }
            g.fill(x + 6, ly, x + 7, cy + it.hgt() - 3, col);
            if (isText(sn)) {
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
        Ui.scaled(g, "◉", x + w - 14, y + TOP + 4, 1.3f, Ui.fg(), true);
        os.hit(x + w - 24, y + TOP, 22, 20, () -> takeSnap(chatWith));
        // Saisie
        g.fill(x, bottom, x + w, y + h, bg);
        Ui.circle(g, x + 13, bottom + 12, 9, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        Ui.centered(g, "◉", x + 13, bottom + 8, Ui.fg());
        os.hit(x + 4, bottom + 3, 18, 18, () -> takeSnap(chatWith));
        chatInput.render(os, g, x + 26, bottom + 4, w - 32, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
    }

    private List<String> friends() {
        Set<String> s = new LinkedHashSet<>();
        for (int i = ClientPhone.snaps.size() - 1; i >= 0; i--) {
            CompoundTag sn = ClientPhone.snaps.get(i);
            s.add(sn.getString("f").equals(ClientPhone.number) ? sn.getString("t") : sn.getString("f"));
        }
        s.addAll(ClientPhone.contacts.getAllKeys());
        s.remove(ClientPhone.number);
        return new ArrayList<>(s);
    }

    private void renderMain(GuiGraphics g) {
        boolean stories = page.equals("stories");
        g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        int top = y + TOP + 26;
        os.pushClip(g, x, top, x + w, y + h - 52);
        int ry = top + 2 - scroll;
        if (!stories) {
            for (String f : friends()) {
                List<CompoundTag> unread = new ArrayList<>();
                int unreadText = 0;
                CompoundTag lastSent = null, lastAny = null;
                for (CompoundTag sn : ClientPhone.snaps) {
                    boolean toMe = sn.getString("f").equals(f) && sn.getString("t").equals(ClientPhone.number);
                    boolean fromMe = sn.getString("t").equals(f) && sn.getString("f").equals(ClientPhone.number);
                    if (toMe && !sn.getBoolean("o")) {
                        if (isText(sn)) unreadText++;
                        else unread.add(sn);
                    }
                    if (fromMe) lastSent = sn;
                    if (toMe || fromMe) lastAny = sn;
                }
                MessagesApp.avatar(g, ClientPhone.name(f), x + 8, ry + 3, 22);
                Ui.text(g, Ui.clip(font, ClientPhone.name(f), w - 90), x + 36, ry + 4, Ui.fg());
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
                Ui.scaled(g, "◉", x + w - 12, ry + 8, 1.2f, Ui.sub(), true);
                os.hit(x + w - 22, ry, 22, 28, () -> takeSnap(f));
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
                Ui.centered(g, "Ajoute des contacts dans", x + w / 2, top + 30, Ui.sub());
                Ui.centered(g, "Téléphone pour snapper !", x + w / 2, top + 42, Ui.sub());
            }
        } else {
            ClientPhone.stories.removeIf(s -> System.currentTimeMillis() - s.getLong("ts") > 24L * 3600 * 1000);
            Map<String, List<CompoundTag>> by = new LinkedHashMap<>();
            for (CompoundTag s : ClientPhone.stories) by.computeIfAbsent(s.getString("f"), k -> new ArrayList<>()).add(s);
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
                String nm = e.getKey().equals(ClientPhone.number) ? "Ma story" : ClientPhone.contacts.contains(e.getKey())
                        ? ClientPhone.name(e.getKey()) : last.getString("name");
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
                os.hit(sx, sy, cw, ch, () -> startView(list, true));
                i++;
            }
            ry += ((i + 1) / 2) * (ch + 8);
            if (by.isEmpty()) Ui.centered(g, "Aucune story pour l'instant", x + w / 2, top + 30, Ui.sub());
        }
        os.popClip(g);
        // En-tête
        g.fill(x, y, x + w, top, Ui.SNAP);
        Ui.circle(g, x + 16, y + TOP + 12, 8, 0xFFFFFFFF);
        Ui.centered(g, "☺", x + 16, y + TOP + 8, 0xFF000000);
        Ui.scaled(g, stories ? "Stories" : "Discussions", x + w / 2f, y + TOP + 6, 1.3f, 0xFF000000, true);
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
        long life = (viewingStory ? 5 : current.getInt("s")) * 1000L;
        float left = 1 - Math.min(1, (System.currentTimeMillis() - shownAt) / (float) life);
        String who = viewingStory ? current.getString("name") : ClientPhone.name(current.getString("f"));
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
        ry = check(g, ry, "Ma story", story, () -> story = !story);
        for (String f : friends()) {
            boolean on = targets.contains(f);
            ry = check(g, ry, ClientPhone.name(f), on, () -> {
                if (!targets.remove(f)) targets.add(f);
            });
        }
        os.popClip(g);
        boolean ok = story || !targets.isEmpty();
        Ui.roundRect(g, x + 8, y + h - 32, w - 16, 18, 9, ok ? 0xFF0EADFF : Ui.GRAY);
        Ui.centered(g, "Envoyer ►", x + w / 2, y + h - 27, 0xFFFFFFFF);
        os.hit(x + 8, y + h - 32, w - 16, 18, () -> {
            if (!ok) return;
            CompoundTag t = ClientPhone.action("snap_send");
            t.putLong("pid", sendPid);
            t.putString("cap", caption.value);
            t.putInt("secs", secs);
            t.putBoolean("story", story);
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
