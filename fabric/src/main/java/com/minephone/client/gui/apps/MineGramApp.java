package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Apps;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** MineGram : fil d'actualité, explorer, publier, activité, profils, j'aime et commentaires. */
public class MineGramApp extends App {
    private static final int PINK = 0xFFFF3040;
    private String tab = "feed";      // feed, explore, new, activity, profile
    private String page = "";         // "", compose, post, comments, bio
    private String profile = "";
    private long postId, composePid, lastClickPost, lastClickAt;
    private long heartPost, heartAt;
    private int scroll;
    private final TextField caption = new TextField("Écris une légende…").emoji();
    private final TextField comment = new TextField("Ajouter un commentaire…").emoji();
    private final TextField search = new TextField("Rechercher un joueur");
    private final TextField bio = new TextField("Ta bio").emoji();

    private final com.minephone.client.Groups.Picker picker = new com.minephone.client.Groups.Picker();
    private final com.minephone.client.Groups.Manager manager = new com.minephone.client.Groups.Manager();
    private final AppLogin.Settings account = new AppLogin.Settings("gram");
    /** Publication en cours de partage (page « share »). */
    private long shareId;
    private String shareReturn = "";

    @Override
    public void open(String arg) {
        if (!com.minephone.client.GpsShare.pending.isEmpty()) openInbox();
        if (com.minephone.client.Groups.is(arg)) openDm(arg);
        caption.maxLen = 300;
        comment.maxLen = 200;
        bio.maxLen = 120;
        comment.onEnter = v -> sendComment();
        if (ClientPhone.internet()) ClientPhone.send("gram_sync");
        if (arg.startsWith("post:")) {
            composePid = Long.parseLong(arg.substring(5));
            page = "compose";
            caption.value = "";
        } else if (arg.startsWith("story:")) {
            composePid = Long.parseLong(arg.substring(6));
            page = "storycompose";
            caption.value = "";
            storyPub = false;
        }
    }

    // ---------- Compte (nom d'utilisateur) ----------

    private final TextField userField = new TextField("nom_utilisateur");

    private final AppLogin login = new AppLogin("gram");

    private void renderRegister(GuiGraphics g) {
        int cx = x + w / 2, cy = y + TOP + 16;
        Ui.scaled(g, "§o§lMineGram", cx, cy, 1.6f, Ui.fg(), true);
        cy += 22;
        login.render(os, g, font, x, cy, w, 0xFF0095F6, Ui.fg(), Ui.sub(), Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
    }

    private void registerUser() {
        String u = userField.value.trim().toLowerCase();
        if (!u.matches("[a-z0-9._]{3,16}")) {
            ClientPhone.notify("minegram", "MineGram", "Nom invalide : 3 à 16 caractères (a-z, 0-9, . _)");
            return;
        }
        CompoundTag t = ClientPhone.action("gram_register");
        t.putString("user", u);
        Net.toServer(t);
        os.focused = null;
    }

    // ---------- Stories ----------

    private boolean storyMode, storyPub;
    private final java.util.ArrayDeque<CompoundTag> storyQueue = new java.util.ArrayDeque<>();
    private CompoundTag storyCur;
    private long storyAt;
    private int storyTotal;
    private String storyReturn = "";
    private static final java.util.Set<Long> SEEN = new java.util.HashSet<>();

    private static List<CompoundTag> storiesOf(String num) {
        List<CompoundTag> l = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (CompoundTag s : ClientPhone.gramStories)
            if (s.getString("f").equals(num) && now - s.getLong("ts") < 24L * 3600 * 1000) l.add(s);
        return l;
    }

    private static boolean unseen(List<CompoundTag> l) {
        for (CompoundTag s : l) if (!SEEN.contains(s.getLong("id"))) return true;
        return false;
    }

    private void openStories(List<CompoundTag> l) {
        storyQueue.clear();
        storyQueue.addAll(l);
        storyTotal = l.size();
        storyReturn = page;
        page = "story";
        nextStory();
    }

    private void nextStory() {
        storyCur = storyQueue.pollFirst();
        if (storyCur == null) {
            page = storyReturn.equals("story") ? "" : storyReturn;
            return;
        }
        SEEN.add(storyCur.getLong("id"));
        storyAt = System.currentTimeMillis();
    }

    @Override
    public void tick() {
        if (page.equals("story") && storyCur != null && System.currentTimeMillis() - storyAt > 5000) nextStory();
    }

    /** Rond de story : dégradé si non vue, gris si vue, rien si pas de story. */
    private void storyRing(GuiGraphics g, int cx, int cy, int r, List<CompoundTag> l) {
        if (l.isEmpty()) return;
        Ui.circle(g, cx, cy, r, unseen(l) ? 0xFFE1306C : Ui.GRAY);
        Ui.circle(g, cx, cy, r - 1, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
    }

    private void renderStory(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (storyCur == null) {
            page = "";
            return;
        }
        PhotosApp.fit(g, storyCur.getLong("p"), x, y, w, h);
        // Barres de progression (une par story)
        int done = storyTotal - storyQueue.size() - 1;
        float prog = Math.min(1, (System.currentTimeMillis() - storyAt) / 5000f);
        int seg = (w - 8 - (storyTotal - 1) * 2) / Math.max(1, storyTotal);
        for (int i = 0; i < storyTotal; i++) {
            int sx = x + 4 + i * (seg + 2);
            g.fill(sx, y + TOP, sx + seg, y + TOP + 2, 0x60FFFFFF);
            int fw = i < done ? seg : i == done ? (int) (seg * prog) : 0;
            g.fill(sx, y + TOP, sx + fw, y + TOP + 2, 0xFFFFFFFF);
        }
        String f = storyCur.getString("f");
        avatar(g, f, null, x + 6, y + TOP + 6, 14);
        g.drawString(font, Ui.clip(font, f.equals(ClientPhone.gramKey) ? "Ta story" : name(f), w - 90), x + 24, y + TOP + 9, 0xFFFFFFFF, true);
        String info = ago(storyCur.getLong("ts")) + (storyCur.getBoolean("pub") ? " · Public" : " · Abonnés");
        Ui.scaled(g, info, x + 24, y + TOP + 19, 0.6f, 0xFFDDDDDD, false);
        String cap = storyCur.getString("cap");
        if (!cap.isEmpty()) {
            int cy = y + h * 2 / 3;
            var cl = Ui.wrap(font, cap, w - 8);
            g.fill(x, cy, x + w, cy + 4 + cl.size() * 10, 0x90000000);
            for (int i = 0; i < cl.size(); i++) Ui.centered(g, cl.get(i), x + w / 2, cy + 3 + i * 10, 0xFFFFFFFF);
        }
        Ui.text(g, "✕", x + w - 14, y + TOP + 8, 0xFFFFFFFF);
        os.hit(x, y, w, h, this::nextStory);
        os.hit(x + w - 20, y + TOP + 4, 18, 16, () -> {
            storyQueue.clear();
            nextStory();
        });
        if (f.equals(ClientPhone.gramKey)) {
            long id = storyCur.getLong("id");
            button(g, "Supprimer", x + w / 2 - 34, y + h - 34, 68, 16, 0xC0303035, () -> {
                CompoundTag t = ClientPhone.action("gram_story_del");
                t.putLong("id", id);
                Net.toServer(t);
                ClientPhone.gramStories.removeIf(s -> s.getLong("id") == id);
                nextStory();
            });
        }
    }

    private void renderStoryCompose(GuiGraphics g) {
        navBar(g, "Nouvelle story", "", () -> {
            page = "";
            tab = "new";
        }, null, null);
        int ih = h / 2 - 10;
        PhotosApp.fit(g, composePid, x + 8, y + TOP + 22, w - 16, ih);
        int cy = y + TOP + 28 + ih;
        int capH = caption.height(w - 12, 4);
        caption.render(os, g, x + 6, cy, w - 12, capH, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
        cy += capH + 6;
        int half = (w - 18) / 2;
        for (int i = 0; i < 2; i++) {
            boolean pub = i == 1, sel = storyPub == pub;
            int bx = x + 6 + i * (half + 6);
            Ui.roundRect(g, bx, cy, half, 30, 8, sel ? 0xFF0095F6 : (Ui.dark() ? 0xFF262626 : 0xFFEFEFEF));
            Ui.centered(g, pub ? "Publique" : "Privée", bx + half / 2, cy + 5, sel ? 0xFFFFFFFF : Ui.fg());
            Ui.scaled(g, pub ? "visible par tous" : "tes abonnés", bx + half / 2f, cy + 17, 0.65f, sel ? 0xFFE0F0FF : Ui.sub(), true);
            os.hit(bx, cy, half, 30, () -> storyPub = pub);
        }
        cy += 36;
        button(g, "Partager la story", x + 6, cy, w - 12, 18, 0xFF0095F6, () -> {
            CompoundTag t = ClientPhone.action("gram_story");
            t.putLong("pid", composePid);
            t.putString("cap", caption.value.trim());
            t.putBoolean("pub", storyPub);
            Net.toServer(t);
            page = "";
            tab = "feed";
            os.focused = null;
            ClientPhone.notify("minegram", "MineGram", storyPub ? "Story publique partagée !" : "Story partagée à tes abonnés !");
        });
        tagSuggest(g, caption, x + 6, y + TOP + 28 + ih, w - 12, true);
    }

    @Override
    public boolean back() {
        os.focused = null;
        if (page.equals("ginfo")) {
            page = "dm";
            return true;
        }
        if (page.equals("pfp")) {
            page = "bio";
            return true;
        }
        if (page.equals("share")) {
            page = shareReturn;
            return true;
        }
        if (page.equals("comments")) {
            page = "post";
            return true;
        }
        if (page.equals("dm") || page.equals("group")) {
            ClientPhone.viewing = "";
            page = "inbox";
            return true;
        }
        if (!page.isEmpty()) {
            page = "";
            scroll = 0;
            return true;
        }
        if (!tab.equals("feed")) {
            tab = "feed";
            scroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (page.equals("dm")) {
            dmScroll = Math.max(0, dmScroll + (int) (d * 16));
            return true;
        }
        if (page.equals("ginfo")) {
            manager.scroll(d);
            return true;
        }
        scroll = Math.max(0, scroll - (int) (d * 16));
        return true;
    }

    private static String name(String num) {
        if (com.minephone.client.Groups.is(num)) return com.minephone.client.Groups.name("gram", num);
        if (GramStars.isStar(num)) {
            var s = GramStars.star(num);
            return s == null ? "?" : s.name();
        }
        if (ClientPhone.contacts.contains(num)) return ClientPhone.contacts.getString(num);
        String n = ClientPhone.gramNames.getString(num);
        return n.isEmpty() ? ClientPhone.name(num) : n;
    }

    /** Avatar : image de la star, photo de profil choisie, ou initiale colorée. */
    private static void avatar(GuiGraphics g, String num, String fallback, int ax, int ay, int s) {
        if (GramStars.isStar(num) && GramStars.star(num) != null) {
            g.blit(GramStars.star(num).avatar(), ax, ay, s, s, 0, 0, 32, 32, 32, 32);
            Ui.cornerMask(g, ax, ay, s, s, s / 2, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
            return;
        }
        if (com.minephone.client.Groups.is(num) && com.minephone.client.Groups.drawPic(g, "gram", num, ax, ay, s)) return;
        long pid = ClientPhone.gramPfp.getLong(num);
        var ph = pid > 0 ? PhotoCache.get(pid) : null;
        if (ph != null) {
            int side = Math.min(ph.w(), ph.h());
            g.blit(ph.tex(), ax, ay, s, s, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
            Ui.cornerMask(g, ax, ay, s, s, s / 2, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        } else MessagesApp.avatar(g, fallback == null ? name(num) : fallback, ax, ay, s);
    }

    private static final java.util.regex.Pattern TYPING_TAG = java.util.regex.Pattern.compile("(?:^|\\s)@([A-Za-z0-9._]{1,16})$");

    /**
     * Identification : dès qu'on écrit « @ » suivi d'une lettre, les comptes correspondants (identifiant ou nom)
     * s'affichent au-dessus ou en dessous du champ ; toucher un compte complète « @identifiant ».
     */
    private void tagSuggest(GuiGraphics g, TextField f, int fx, int fy, int fw, boolean above) {
        if (os.focused != f) return;
        var m = TYPING_TAG.matcher(f.value);
        if (!m.find()) return;
        String q = m.group(1).toLowerCase();
        List<String[]> hits = new ArrayList<>();
        for (String k : ClientPhone.gramUsers.getAllKeys()) {
            String u = ClientPhone.gramUsers.getString(k);
            if (u.isEmpty() || k.equals(ClientPhone.gramKey)) continue;
            String n = name(k);
            boolean starts = u.startsWith(q) || n.toLowerCase().startsWith(q);
            if (!starts && !u.contains(q) && !n.toLowerCase().contains(q)) continue;
            // Tri : début de mot d'abord, puis les comptes suivis, puis l'ordre alphabétique
            int rank = (starts ? 0 : 2) + (ClientPhone.gramFollowing.contains(k) ? 0 : 1);
            hits.add(new String[]{k, u, n, String.valueOf(rank)});
        }
        if (hits.isEmpty()) return;
        hits.sort((a, b) -> a[3].equals(b[3]) ? a[1].compareTo(b[1]) : a[3].compareTo(b[3]));
        int rows = Math.min(4, hits.size()), rh = 20, bh = rows * rh + 4;
        int by = above ? fy - bh - 2 : fy;
        int bg = Ui.dark() ? 0xFF1C1C1E : 0xFFFFFFFF;
        Ui.roundRect(g, fx - 1, by - 1, fw + 2, bh + 2, 7, Ui.sep());
        Ui.roundRect(g, fx, by, fw, bh, 6, bg);
        int start = m.start(1) - 1;
        for (int i = 0; i < rows; i++) {
            String[] h = hits.get(i);
            int ry = by + 2 + i * rh;
            avatar(g, h[0], h[2], fx + 4, ry + 2, 16);
            g.drawString(font, "§l" + Ui.clip(font, h[1], fw - 30), fx + 24, ry + 1, Ui.fg(), false);
            Ui.scaled(g, Ui.clip(font, h[2], (int) ((fw - 30) / 0.75f)), fx + 24, ry + 11, 0.75f, Ui.sub(), false);
            String handle = h[1];
            os.hit(fx, ry, fw, rh, () -> {
                f.value = f.value.substring(0, start) + "@" + handle + " ";
                os.focused = f;
            });
        }
    }

    /** Met en bleu les identifications « @pseudo » d'un texte (base = code couleur à reprendre après). */
    private static String mentions(String text, String base) {
        return text.replaceAll("(?i)(@[a-z0-9._]{3,16})", "§9$1§r" + base);
    }

    private void openShare(long id) {
        shareId = id;
        shareReturn = page;
        page = "share";
        scroll = 0;
    }

    /** Envoie la publication dans une conversation (personne ou groupe). */
    private void share(String to) {
        CompoundTag t = ClientPhone.action("gram_dm");
        t.putString("to", to);
        t.putString("tx", "📷 Publication partagée");
        t.putLong("post", shareId);
        Net.toServer(t);
        ClientPhone.notify("minegram", "MineGram", "Publication envoyée à " + name(to));
        page = shareReturn;
    }

    private void renderShare(GuiGraphics g) {
        navBar(g, "Partager", "Annuler", this::back, null, null);
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, y + h);
        int py = top + 4 - scroll;
        java.util.LinkedHashSet<String> who = new java.util.LinkedHashSet<>();
        String me = ClientPhone.gramKey;
        for (CompoundTag m : threads())
            who.add(com.minephone.client.Groups.is(m.getString("t")) || m.getString("f").equals(me) ? m.getString("t") : m.getString("f"));
        for (CompoundTag gr : com.minephone.client.Groups.of("gram")) who.add(gr.getString("id"));
        who.addAll(ClientPhone.gramFollowing);
        who.removeIf(k -> GramStars.isStar(k) || k.equals(me));
        for (String k : who) {
            avatar(g, k, null, x + 8, py + 2, 22);
            Ui.text(g, Ui.clip(font, name(k), w - 90), x + 36, py + 9, Ui.fg());
            Ui.roundRect(g, x + w - 52, py + 5, 46, 14, 7, 0xFF0095F6);
            Ui.centered(g, "Envoyer", x + w - 29, py + 8, 0xFFFFFFFF);
            os.hit(x, py, w, 26, () -> share(k));
            py += 28;
        }
        if (who.isEmpty()) Ui.centered(g, "Abonne-toi à quelqu'un pour partager", x + w / 2, py + 20, Ui.sub());
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    /** Badge « compte certifié » bleu après le nom. */
    private void verified(GuiGraphics g, String num, int bx, int by) {
        if (!GramStars.isStar(num)) return;
        Ui.circle(g, bx + 4, by + 4, 4, 0xFF0095F6);
        Ui.scaled(g, "✔", bx + 4, by + 1.5f, 0.6f, 0xFFFFFFFF, true);
    }

    private static long followers(String num) {
        if (GramStars.isStar(num)) {
            var s = GramStars.star(num);
            return (s == null ? 0 : s.followers()) + (GramStars.following(num) ? 1 : 0);
        }
        return ClientPhone.gramFollowers.getInt(num);
    }

    private static boolean follows(String num) {
        return GramStars.isStar(num) ? GramStars.following(num) : ClientPhone.gramFollowing.contains(num);
    }

    private static CompoundTag find(long id) {
        for (CompoundTag p : ClientPhone.gramPosts) if (p.getLong("id") == id) return p;
        for (CompoundTag p : GramStars.posts()) if (p.getLong("id") == id) return p;
        return null;
    }

    private static boolean liked(CompoundTag p) {
        if (p.getBoolean("star")) return GramStars.liked(p.getLong("id"));
        for (Tag t : p.getList("likes", Tag.TAG_STRING)) if (t.getAsString().equals(ClientPhone.gramKey)) return true;
        return false;
    }

    private static long likeCount(CompoundTag p) {
        if (p.getBoolean("star")) return p.getLong("fakeLikes") + (liked(p) ? 1 : 0);
        return p.getList("likes", Tag.TAG_STRING).size();
    }

    private void like(CompoundTag p, boolean onlyAdd) {
        if (p.getBoolean("star")) {
            GramStars.toggleLike(p.getLong("id"), onlyAdd);
            return;
        }
        if (onlyAdd && liked(p)) return;
        CompoundTag t = ClientPhone.action("gram_like");
        t.putLong("post", p.getLong("id"));
        Net.toServer(t);
    }

    private void sendComment() {
        if (comment.value.isBlank()) return;
        if (postId < 0) {
            GramStars.comment(postId, comment.value.trim());
            comment.value = "";
            return;
        }
        CompoundTag t = ClientPhone.action("gram_comment");
        t.putLong("post", postId);
        t.putString("tx", comment.value);
        if (replyTs > 0) {
            t.putLong("rts", replyTs);
            t.putString("rf", replyF);
        }
        Net.toServer(t);
        comment.value = "";
        replyTs = 0;
    }

    /** Commentaire auquel on répond (0 = nouveau commentaire). */
    private long replyTs;
    private String replyF = "", replyName = "";

    /** Publication d'un compte virtuel (PNJ) : fond degrade + grande icone d'objet. */
    private static void itemCard(GuiGraphics g, CompoundTag p, int cx, int cy, int cw, int ch) {
        int[][] grads = {{0xFF833AB4, 0xFFFCAF45}, {0xFF2193B0, 0xFF6DD5ED}, {0xFF11998E, 0xFF38EF7D}, {0xFFEE0979, 0xFFFF6A00}, {0xFF434343, 0xFF8E9EAB}};
        int[] gr = grads[(int) Math.floorMod(p.getLong("id"), (long) grads.length)];
        g.fillGradient(cx, cy, cx + cw, cy + ch, gr[0], gr[1]);
        net.minecraft.world.item.Item it = null;
        try {
            it = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(p.getString("item")));
        } catch (Exception ignored) {}
        if (it == null || it == net.minecraft.world.item.Items.AIR) it = net.minecraft.world.item.Items.PAPER;
        float sc = Math.min(cw, ch) * 0.55f / 16f;
        g.pose().pushPose();
        g.pose().translate(cx + cw / 2f - 8 * sc, cy + ch / 2f - 8 * sc, 50);
        g.pose().scale(sc, sc, 1);
        g.renderItem(new net.minecraft.world.item.ItemStack(it), 0, 0);
        g.pose().popPose();
    }

    private void openProfile(String num) {
        profile = num;
        tab = "profile";
        page = "";
        scroll = 0;
    }

    private void openPost(long id) {
        postId = id;
        page = "post";
        scroll = 0;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        if (!ClientPhone.internet() && !ClientPhone.gramMe.isEmpty()) {
            logo(g);
            Ui.centered(g, "Connexion impossible", x + w / 2, y + h / 2 - 6, Ui.sub());
            Ui.centered(g, "Insère une SIM active", x + w / 2, y + h / 2 + 6, Ui.sub());
            return;
        }
        if (ClientPhone.gramMe.isEmpty()) {
            renderRegister(g);
            return;
        }
        switch (page) {
            case "story" -> renderStory(g);
            case "storycompose" -> renderStoryCompose(g);
            case "compose" -> renderCompose(g);
            case "post" -> renderSingle(g);
            case "comments" -> renderComments(g);
            case "bio" -> renderBio(g);
            case "inbox" -> renderInbox(g);
            case "group" -> {
                g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                navBar(g, "Nouveau groupe", "‹", this::back, null, null);
                picker.render(os, g, "gram", x, y + TOP + 20, w, h - TOP - 20, new ArrayList<>(ClientPhone.gramFollowing),
                        MineGramApp::name, 0xFF0095F6, () -> page = "inbox");
            }
            case "dm" -> renderDm(g);
            case "share" -> renderShare(g);
            case "pfp" -> renderPfp(g);
            case "ginfo" -> {
                g.fill(x, y, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
                navBar(g, "Infos du groupe", "‹", this::back, null, null);
                manager.render(os, g, "gram", x, y + TOP + 20, w, h - TOP - 20, ClientPhone.gramKey,
                        new ArrayList<>(ClientPhone.gramFollowing), MineGramApp::name, 0xFF0095F6, () -> {
                            ClientPhone.viewing = "";
                            page = "inbox";
                        });
            }
            default -> {
                switch (tab) {
                    case "explore" -> renderExplore(g);
                    case "new" -> renderNew(g);
                    case "activity" -> renderActivity(g);
                    case "profile" -> renderProfile(g);
                    case "suggest" -> renderSuggest(g);
                    default -> renderFeed(g);
                }
                tabBar(g);
            }
        }
    }

    private void logo(GuiGraphics g) {
        Ui.scaled(g, "§o§lMineGram", x + 8, y + TOP + 4, 1.4f, Ui.fg(), false);
    }

    private int bottom() {
        return y + h - 34;
    }

    private void tabBar(GuiGraphics g) {
        int ty = bottom();
        g.fill(x, ty, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        g.fill(x, ty, x + w, ty + 1, Ui.sep());
        String[][] tabs = {{"feed", "⌂"}, {"explore", "⌕"}, {"new", "⊞"}, {"activity", "♡"}, {"profile", "☺"}};
        for (int i = 0; i < tabs.length; i++) {
            String id = tabs[i][0];
            int cx = x + w * (2 * i + 1) / 10;
            boolean sel = tab.equals(id) && (!id.equals("profile") || profile.equals(ClientPhone.gramKey));
            Ui.scaled(g, tabs[i][1], cx, ty + 6, 1.5f, sel ? Ui.fg() : Ui.GRAY, true);
            os.hit(cx - w / 10, ty, w / 5, 24, () -> {
                if (id.equals("profile")) openProfile(ClientPhone.gramKey);
                else {
                    tab = id;
                    scroll = 0;
                }
                if (id.equals("activity") || id.equals("feed")) ClientPhone.send("gram_sync");
            });
        }
    }

    // ---------- Publication ----------

    /** Dessine une publication, renvoie sa hauteur. */
    private int drawPost(GuiGraphics g, CompoundTag p, int py, boolean draw) {
        int start = py;
        String author = p.getString("f");
        if (draw) {
            Ui.circle(g, x + 14, py + 10, 8, 0xFFE1306C);
            Ui.circle(g, x + 14, py + 10, 7, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
            avatar(g, author, null, x + 8, py + 4, 12);
            String an = Ui.clip(font, name(author), w - 60);
            Ui.text(g, an, x + 26, py + 6, Ui.fg());
            verified(g, author, x + 28 + font.width(an), py + 6);
            os.hit(x, py, w - 30, 20, () -> openProfile(author));
            if (author.equals(ClientPhone.gramKey)) {
                g.drawString(font, "•••", x + w - 20, py + 6, Ui.fg(), false);
                long id = p.getLong("id");
                os.hit(x + w - 24, py, 24, 20, () -> {
                    CompoundTag t = ClientPhone.action("gram_del");
                    t.putLong("post", id);
                    Net.toServer(t);
                    page = "";
                });
            }
        }
        py += 20;
        boolean fake = p.contains("img");
        var ph = fake ? null : PhotoCache.get(p.getLong("p"));
        int ih = fake ? w * 5 / 4 : ph == null ? w * 3 / 4 : Math.min(w * 5 / 4, w * ph.h() / Math.max(1, ph.w()));
        if (draw && py + ih > y && py < y + h) {
            if (fake) GramStars.photo(g, p.getString("img"), x, py, w, ih);
            else if (p.contains("item")) itemCard(g, p, x, py, w, ih);
            else if (ph != null) g.blit(ph.tex(), x, py, w, ih, 0, 0, ph.w(), ph.h(), ph.w(), ph.h());
            else g.fill(x, py, x + w, py + ih, 0xFF2C2C2E);
            long id = p.getLong("id");
            if (heartPost == id && System.currentTimeMillis() - heartAt < 800) {
                float a = 1 - (System.currentTimeMillis() - heartAt) / 800f;
                Ui.scaled(g, "❤", x + w / 2f, py + ih / 2f - 14, 3.5f, ((int) (a * 255) << 24) | 0xFFFFFF, true);
            }
            os.hit(x, py, w, ih, () -> {
                long now = System.currentTimeMillis();
                if (lastClickPost == id && now - lastClickAt < 400) {
                    like(p, true);
                    heartPost = id;
                    heartAt = now;
                    lastClickAt = 0;
                } else {
                    lastClickPost = id;
                    lastClickAt = now;
                }
            });
        }
        py += ih + 3;
        boolean liked = liked(p);
        if (draw) {
            Ui.scaled(g, liked ? "❤" : "♡", x + 12, py, 1.4f, liked ? PINK : Ui.fg(), true);
            os.hit(x + 2, py - 2, 18, 16, () -> like(p, false));
            Ui.scaled(g, "✉", x + 32, py, 1.3f, Ui.fg(), true);
            long id = p.getLong("id");
            os.hit(x + 22, py - 2, 20, 16, () -> {
                postId = id;
                page = "comments";
                scroll = 0;
                os.focused = comment;
            });
            Ui.scaled(g, "➤", x + 52, py, 1.2f, Ui.fg(), true);
            if (p.getBoolean("star")) os.hit(x + 44, py - 2, 18, 16, () -> openInbox());
            else os.hit(x + 44, py - 2, 18, 16, () -> openShare(id));
        }
        py += 15;
        if (draw) Ui.text(g, GramStars.count(likeCount(p)) + " J'aime", x + 8, py, Ui.fg());
        py += 11;
        String cap = p.getString("cap");
        if (!cap.isEmpty()) {
            List<String> lines = Ui.wrap(font, "§l" + name(author) + "§r " + mentions(cap, ""), w - 16);
            for (String l : lines) {
                if (draw) g.drawString(font, l, x + 8, py, Ui.fg(), false);
                py += 10;
            }
        }
        int ncom = p.getList("com", Tag.TAG_COMPOUND).size() + p.getInt("fakeCom");
        if (ncom > 0) {
            if (draw) {
                g.drawString(font, "Voir les " + GramStars.count(ncom) + " commentaire" + (ncom > 1 ? "s" : ""), x + 8, py, Ui.sub(), false);
                long id = p.getLong("id");
                os.hit(x, py - 1, w, 10, () -> {
                    postId = id;
                    page = "comments";
                    scroll = 0;
                });
            }
            py += 10;
        }
        if (draw) g.drawString(font, ago(p.getLong("ts")), x + 8, py, Ui.sub(), false);
        py += 16;
        return py - start;
    }

    private static String ago(long ts) {
        long s = (System.currentTimeMillis() - ts) / 1000;
        if (s < 60) return "À l'instant";
        if (s < 3600) return "Il y a " + s / 60 + " min";
        if (s < 86400) return "Il y a " + s / 3600 + " h";
        return "Il y a " + s / 86400 + " j";
    }

    // ---------- Pages ----------

    private void renderFeed(GuiGraphics g) {
        int top = y + TOP + 18;
        os.pushClip(g, x, top, x + w, bottom());
        int py = top - scroll;
        // Bandeau des comptes suivis
        List<String> people = new ArrayList<>(ClientPhone.gramFollowing);
        for (var st : GramStars.STARS) if (GramStars.following(st.num())) people.add(st.num());
        people.add(0, ClientPhone.gramKey);
        // Comptes suivis qui ont une story en premier
        people.sort((a, b) -> Boolean.compare(!storiesOf(a).isEmpty() || a.equals(ClientPhone.gramKey),
                !storiesOf(b).isEmpty() || b.equals(ClientPhone.gramKey)) * -1);
        for (int i = 0; i < people.size() && i < 6; i++) {
            String n = people.get(i);
            int cx = x + 8 + i * 30;
            List<CompoundTag> st = storiesOf(n);
            storyRing(g, cx + 11, py + 13, 12, st);
            avatar(g, n, null, cx + 2, py + 4, 18);
            Ui.scaled(g, Ui.clip(font, i == 0 ? "Ta story" : name(n), 36), cx + 11, py + 28, 0.6f, Ui.fg(), true);
            if (i == 0) {
                // « + » pour publier une story
                Ui.circle(g, cx + 18, py + 20, 4, 0xFF0095F6);
                Ui.scaled(g, "+", cx + 18, py + 17, 0.7f, 0xFFFFFFFF, true);
            }
            if (!st.isEmpty()) os.hit(cx, py, 24, 34, () -> openStories(st));
            else if (i == 0) os.hit(cx, py, 24, 34, () -> {
                tab = "new";
                storyMode = true;
                scroll = 0;
            });
            else os.hit(cx, py, 24, 34, () -> openProfile(n));
        }
        py += 38;
        g.fill(x, py, x + w, py + 1, Ui.sep());
        py += 4;
        List<CompoundTag> feed = new ArrayList<>();
        for (CompoundTag p : ClientPhone.gramPosts) {
            String f = p.getString("f");
            if (f.equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(f)) feed.add(p);
        }
        for (CompoundTag p : GramStars.posts()) if (GramStars.following(p.getString("f"))) feed.add(p);
        feed.sort((a, b) -> Long.compare(b.getLong("ts"), a.getLong("ts")));
        int count = 0;
        for (CompoundTag p : feed) {
            boolean visible = py < bottom() + 10 && py > top - 900;
            py += drawPost(g, p, py, visible);
            count++;
            if (count % 4 == 0) {
                var ad = GramStars.ADS.get((count / 4 - 1) % GramStars.ADS.size());
                py += drawAd(g, ad, py, py < bottom() + 10 && py > top - 900);
            }
            if (count == 2) py += suggestStrip(g, py);
        }
        if (count < 2) py += suggestStrip(g, py);
        if (count == 0) py += drawAd(g, GramStars.ADS.get(0), py, true);
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
        g.fill(x, y + TOP, x + w, top, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        logo(g);
        Ui.scaled(g, "☆", x + w - 52, y + TOP + 2, 1.3f, Ui.fg(), true);
        os.hit(x + w - 62, y + TOP, 18, 16, () -> {
            tab = "suggest";
            scroll = 0;
        });
        Ui.scaled(g, "♡", x + w - 32, y + TOP + 2, 1.3f, Ui.fg(), true);
        os.hit(x + w - 42, y + TOP, 18, 16, () -> tab = "activity");
        Ui.scaled(g, "✉", x + w - 12, y + TOP + 2, 1.3f, Ui.fg(), true);
        int ur = unreadDms();
        if (ur > 0) {
            Ui.circle(g, x + w - 6, y + TOP + 3, 4, PINK);
            Ui.scaled(g, String.valueOf(Math.min(9, ur)), x + w - 6, y + TOP, 0.6f, 0xFFFFFFFF, true);
        }
        os.hit(x + w - 22, y + TOP, 18, 16, () -> openInbox());
    }

    private void renderExplore(GuiGraphics g) {
        int top = y + TOP + 24;
        search.render(os, g, x + 6, y + TOP + 3, w - 12, 16, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
        os.pushClip(g, x, top, x + w, bottom());
        int py = top - scroll;
        String q = search.value.trim().toLowerCase();
        if (!q.isEmpty()) {
            List<String> nums = new ArrayList<>();
            for (var st : GramStars.STARS) nums.add(st.num());
            nums.addAll(ClientPhone.gramNames.getAllKeys());
            for (String num : nums) {
                String n = name(num);
                if (!n.toLowerCase().contains(q) || num.equals(ClientPhone.gramKey)) continue;
                avatar(g, num, n, x + 8, py + 3, 20);
                String cn = Ui.clip(font, n, w - 110);
                Ui.text(g, cn, x + 34, py + 4, Ui.fg());
                verified(g, num, x + 36 + font.width(cn), py + 4);
                g.drawString(font, GramStars.count(followers(num)) + " abonnés", x + 34, py + 14, Ui.sub(), false);
                followButton(g, num, x + w - 62, py + 6, 56);
                os.hit(x, py, w - 66, 26, () -> openProfile(num));
                py += 28;
            }
        } else {
            Ui.roundRect(g, x + 6, py + 2, w - 12, 16, 6, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
            Ui.centered(g, "☆ Suggestions de comptes", x + w / 2, py + 6, Ui.fg());
            os.hit(x + 6, py + 2, w - 12, 16, () -> {
                tab = "suggest";
                scroll = 0;
            });
            py += 22;
            List<CompoundTag> all = new ArrayList<>(ClientPhone.gramPosts);
            all.addAll(GramStars.posts());
            all.sort((a, b) -> Long.compare(b.getLong("ts"), a.getLong("ts")));
            py = grid(g, all, py);
            if (all.isEmpty()) Ui.centered(g, "Aucune publication pour l'instant", x + w / 2, py + 20, Ui.sub());
        }
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
    }

    private int grid(GuiGraphics g, List<CompoundTag> posts, int py) {
        int cell = (w - 2) / 3;
        for (int i = 0; i < posts.size(); i++) {
            CompoundTag p = posts.get(i);
            int cx = x + (i % 3) * (cell + 1), cy = py + (i / 3) * (cell + 1);
            if (cy + cell > y && cy < y + h) {
                if (p.contains("img")) {
                    GramStars.photo(g, p.getString("img"), cx, cy, cell, cell);
                } else if (p.contains("item")) {
                    itemCard(g, p, cx, cy, cell, cell);
                } else {
                    var ph = PhotoCache.get(p.getLong("p"));
                    if (ph != null) {
                        int side = Math.min(ph.w(), ph.h());
                        g.blit(ph.tex(), cx, cy, cell, cell, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
                    } else g.fill(cx, cy, cx + cell, cy + cell, 0xFF2C2C2E);
                }
                long id = p.getLong("id");
                os.hit(cx, cy, cell, cell, () -> openPost(id));
            }
        }
        return py + ((posts.size() + 2) / 3) * (cell + 1);
    }

    private void followButton(GuiGraphics g, String num, int bx, int by, int bw) {
        boolean f = follows(num);
        Ui.roundRect(g, bx, by, bw, 14, 4, f ? (Ui.dark() ? 0xFF363636 : 0xFFEFEFEF) : 0xFF0095F6);
        Ui.centered(g, f ? "Abonné(e)" : "Suivre", bx + bw / 2, by + 3, f ? Ui.fg() : 0xFFFFFFFF);
        os.hit(bx, by, bw, 14, () -> {
            if (GramStars.isStar(num)) {
                GramStars.toggleFollow(num);
                return;
            }
            CompoundTag t = ClientPhone.action("gram_follow");
            t.putString("num", num);
            Net.toServer(t);
            if (f) ClientPhone.gramFollowing.remove(num);
            else ClientPhone.gramFollowing.add(num);
        });
    }

    private void renderNew(GuiGraphics g) {
        // Publication ou story
        int half = (w - 16) / 2;
        for (int i = 0; i < 2; i++) {
            boolean st = i == 1, sel = storyMode == st;
            int bx = x + 8 + i * half;
            Ui.roundRect(g, bx, y + TOP + 2, half, 14, 7, sel ? Ui.fg() : (Ui.dark() ? 0xFF262626 : 0xFFEFEFEF));
            Ui.centered(g, st ? "Story" : "Publication", bx + half / 2, y + TOP + 5, sel ? (Ui.dark() ? 0xFF000000 : 0xFFFFFFFF) : Ui.fg());
            os.hit(bx, y + TOP + 2, half, 14, () -> storyMode = st);
        }
        button(g, "Prendre une photo", x + 8, y + TOP + 20, w - 16, 18, 0xFF0095F6, () -> {
            CompoundTag ctx = new CompoundTag();
            ctx.putString("kind", storyMode ? "gramstory" : "gram");
            CameraMode.enter(ctx);
        });
        g.drawString(font, "Ou choisis dans ta galerie :", x + 8, y + TOP + 44, Ui.sub(), false);
        PhotosApp.grid(this, os, g, x, y + TOP + 56, w, bottom() - y - TOP - 58, scroll, pid -> {
            composePid = pid;
            caption.value = "";
            page = storyMode ? "storycompose" : "compose";
            storyPub = false;
            os.focused = caption;
        });
        if (ClientPhone.gallery.length == 0) Ui.centered(g, "Galerie vide", x + w / 2, y + h / 2, Ui.sub());
    }

    private void renderCompose(GuiGraphics g) {
        navBar(g, "Nouvelle publication", "", () -> {
            page = "";
            tab = "new";
        }, "Partager", this::publish);
        int ih = w * 3 / 4;
        PhotosApp.fit(g, composePid, x, y + TOP + 20, w, ih);
        caption.render(os, g, x + 6, y + TOP + 24 + ih, w - 12, 18, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
        caption.onEnter = v -> publish();
        button(g, "Partager", x + 8, y + TOP + 48 + ih, w - 16, 18, 0xFF0095F6, this::publish);
        tagSuggest(g, caption, x + 6, y + TOP + 24 + ih, w - 12, true);
    }

    private void publish() {
        CompoundTag t = ClientPhone.action("gram_post");
        t.putLong("pid", composePid);
        t.putString("cap", caption.value.trim());
        Net.toServer(t);
        page = "";
        tab = "feed";
        scroll = 0;
        os.focused = null;
        ClientPhone.notify("minegram", "MineGram", "Publication partagée !");
    }

    private void renderSingle(GuiGraphics g) {
        CompoundTag p = find(postId);
        navBar(g, "Publication", "", this::back, null, null);
        if (p == null) {
            Ui.centered(g, "Publication supprimée", x + w / 2, y + h / 2, Ui.sub());
            return;
        }
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int hh = drawPost(g, p, top + 2 - scroll, true);
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, hh - (y + h - 10 - top)));
    }

    private void renderComments(GuiGraphics g) {
        CompoundTag p = find(postId);
        navBar(g, "Commentaires", "", this::back, null, null);
        if (p == null) return;
        int top = y + TOP + 20, bot = y + h - 30;
        os.pushClip(g, x, top, x + w, bot);
        int py = top + 4 - scroll;
        String cap = p.getString("cap");
        if (!cap.isEmpty()) py = comment(g, p.getString("f"), p.getString("name"), cap, p.getLong("ts"), py, null, 0, 0);
        g.fill(x, py, x + w, py + 1, Ui.sep());
        py += 4;
        var list = p.getList("com", Tag.TAG_COMPOUND);
        boolean star = p.getBoolean("star");
        // Commentaires principaux, chacun suivi de ses réponses (en retrait).
        List<CompoundTag> all = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) all.add(list.getCompound(i));
        java.util.Set<String> roots = new java.util.HashSet<>();
        for (CompoundTag c : all) if (!c.contains("rts")) roots.add(c.getLong("ts") + "|" + c.getString("f"));
        for (CompoundTag c : all) {
            // Réponse dont le commentaire principal existe encore : affichée sous lui.
            if (c.contains("rts") && roots.contains(c.getLong("rts") + "|" + c.getString("rf"))) continue;
            py = comment(g, c.getString("f"), c.getString("name"), c.getString("tx"), c.getLong("ts"), py, star ? null : c, p.getLong("id"), 0);
            if (c.contains("rts")) continue;
            String key = c.getLong("ts") + "|" + c.getString("f");
            for (CompoundTag r : all)
                if (r.contains("rts") && (r.getLong("rts") + "|" + r.getString("rf")).equals(key))
                    py = comment(g, r.getString("f"), r.getString("name"), r.getString("tx"), r.getLong("ts"), py, star ? null : r, p.getLong("id"), 22);
        }
        if (list.isEmpty()) Ui.centered(g, "Aucun commentaire. Lance la discussion !", x + w / 2, py + 10, Ui.sub());
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bot - top)));
        g.fill(x, bot, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        g.fill(x, bot, x + w, bot + 1, Ui.sep());
        if (replyTs > 0) {
            // Bandeau « Réponse à @… » au-dessus de la saisie
            g.fill(x, bot - 13, x + w, bot, Ui.dark() ? 0xFF1C1C1E : 0xFFF2F2F2);
            Ui.scaled(g, "Réponse à " + replyName, x + 8, bot - 9, 0.75f, Ui.sub(), false);
            Ui.text(g, "✕", x + w - 12, bot - 11, Ui.sub());
            os.hit(x + w - 18, bot - 13, 18, 13, () -> {
                replyTs = 0;
                comment.value = "";
            });
        }
        comment.render(os, g, x + 6, bot + 4, w - 46, 16, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
        Ui.text(g, "Publier", x + w - 38, bot + 8, comment.value.isBlank() ? 0xFF7FC8F8 : 0xFF0095F6);
        os.hit(x + w - 40, bot + 4, 38, 16, this::sendComment);
        tagSuggest(g, comment, x + 6, bot - (replyTs > 0 ? 13 : 0), w - 12, true);
    }

    /**
     * Commentaire : nom d'utilisateur, puis le message en dessous, puis « il y a… · J'aime · Répondre ».
     * {@code c} non nul = commentaire d'un joueur (cœur et réponse possibles) ; {@code indent} = réponse en retrait.
     */
    private int comment(GuiGraphics g, String num, String fallback, String text, long ts, int py, CompoundTag c, long post, int indent) {
        String n = num.isEmpty() ? fallback : name(num);
        if (n.isEmpty()) n = fallback;
        // Commentaire d'une star : on retrouve son compte par son nom.
        String who = num;
        if (num.isEmpty()) for (var st : GramStars.STARS) if (st.name().equals(fallback)) who = st.num();
        int ax = x + 6 + indent, tx = ax + (indent > 0 ? 16 : 20), tw = x + w - tx - (c == null ? 6 : 20);
        avatar(g, who, n, ax, py, indent > 0 ? 12 : 14);
        if (!who.equals(num)) num = who;
        g.drawString(font, "§l" + Ui.clip(font, n, tw), tx, py + 1, Ui.fg(), false);
        int ly = py + 11;
        for (String l : Ui.wrap(font, mentions(text, ""), tw)) {
            g.drawString(font, l, tx, ly, Ui.fg(), false);
            ly += 10;
        }
        int infoX = tx;
        g.drawString(font, ago(ts), infoX, ly + 1, Ui.sub(), false);
        infoX += font.width(ago(ts)) + 8;
        if (c != null) {
            var likes = c.getList("likes", Tag.TAG_STRING);
            boolean mine = false;
            for (Tag t : likes) if (t.getAsString().equals(ClientPhone.gramKey)) mine = true;
            if (!likes.isEmpty()) {
                String lk = likes.size() + " J'aime";
                g.drawString(font, lk, infoX, ly + 1, Ui.sub(), false);
                infoX += font.width(lk) + 8;
            }
            Ui.scaled(g, mine ? "❤" : "♡", x + w - 12, py + 6, 0.9f, mine ? PINK : Ui.sub(), true);
            String f = c.getString("f");
            os.hit(x + w - 20, py + 2, 18, 14, () -> {
                CompoundTag t = ClientPhone.action("gram_com_like");
                t.putLong("post", post);
                t.putLong("ts", ts);
                t.putString("f", f);
                Net.toServer(t);
            });
            // Répondre : la saisie se remplit avec @pseudo
            g.drawString(font, "Répondre", infoX, ly + 1, Ui.sub(), false);
            String handle = n;
            os.hit(infoX - 2, ly - 1, font.width("Répondre") + 4, 11, () -> {
                replyTs = ts;
                replyF = f;
                replyName = "@" + handle;
                comment.value = "@" + handle + " ";
                os.focused = comment;
            });
        }
        String target = num;
        if (!target.isEmpty()) os.hit(ax, py, tx - ax + font.width(n), 10, () -> openProfile(target));
        return ly + 16;
    }

    // ---------- Pubs et suggestions ----------

    private int drawAd(GuiGraphics g, GramStars.Ad ad, int py, boolean draw) {
        int start = py;
        if (draw) {
            Ui.roundRectV(g, x + 8, py + 4, 12, 12, 6, 0xFF833AB4, 0xFFFCAF45);
            Ui.text(g, Ui.clip(font, ad.brand(), w - 50), x + 26, py + 3, Ui.fg());
            Ui.scaled(g, "Sponsorisé", x + 26, py + 12, 0.7f, Ui.sub(), false);
        }
        py += 22;
        int ih = w * 5 / 4;
        if (draw) GramStars.photo(g, ad.img(), x, py, w, ih);
        py += ih;
        if (draw) {
            g.fill(x, py, x + w, py + 16, 0xFF0095F6);
            Ui.text(g, ad.cta(), x + 8, py + 4, 0xFFFFFFFF);
            Ui.text(g, "›", x + w - 12, py + 4, 0xFFFFFFFF);
            os.hit(x, py - ih, w, ih + 16, () -> os.launch("internet", ad.url()));
        }
        py += 20;
        for (String l : Ui.wrap(font, "§l" + ad.brand() + "§r " + ad.text(), w - 16)) {
            if (draw) g.drawString(font, l, x + 8, py, Ui.fg(), false);
            py += 10;
        }
        return py + 10 - start;
    }

    /** Bandeau horizontal « Suggestions pour toi » dans le fil. */
    private int suggestStrip(GuiGraphics g, int py) {
        List<GramStars.Star> list = new ArrayList<>();
        for (var st : GramStars.STARS) if (!GramStars.following(st.num())) list.add(st);
        if (list.isEmpty()) return 0;
        Ui.text(g, "Suggestions pour toi", x + 8, py + 4, Ui.fg());
        Ui.text(g, "Voir tout", x + w - 8 - font.width("Voir tout"), py + 4, 0xFF0095F6);
        os.hit(x + w - 60, py, 60, 14, () -> {
            tab = "suggest";
            scroll = 0;
        });
        int cw = 64, cy = py + 16;
        for (int i = 0; i < list.size() && i < 3; i++) {
            var st = list.get(i);
            int cx = x + 6 + i * (cw + 4);
            if (cx + cw > x + w) break;
            Ui.roundRect(g, cx, cy, cw, 74, 6, Ui.dark() ? 0xFF1C1C1E : 0xFFF2F2F2);
            avatar(g, st.num(), null, cx + cw / 2 - 14, cy + 6, 28);
            Ui.centered(g, Ui.clip(font, st.name(), cw - 4), cx + cw / 2, cy + 38, Ui.fg());
            Ui.scaled(g, GramStars.count(st.followers()) + " abonnés", cx + cw / 2f, cy + 48, 0.6f, Ui.sub(), true);
            followButton(g, st.num(), cx + 4, cy + 56, cw - 8);
            os.hit(cx, cy, cw, 54, () -> openProfile(st.num()));
        }
        return 98;
    }

    private void renderSuggest(GuiGraphics g) {
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, bottom());
        int py = top + 2 - scroll;
        // Stories publiques des comptes que tu ne suis pas
        java.util.Map<String, List<CompoundTag>> pub = new java.util.LinkedHashMap<>();
        for (CompoundTag s : ClientPhone.gramStories) {
            String f = s.getString("f");
            if (s.getBoolean("pub") && !f.equals(ClientPhone.gramKey) && !ClientPhone.gramFollowing.contains(f))
                pub.computeIfAbsent(f, k -> new ArrayList<>()).add(s);
        }
        if (!pub.isEmpty()) {
            Ui.text(g, "Stories publiques", x + 8, py, Ui.sub());
            py += 12;
            int i = 0;
            for (var e : pub.entrySet()) {
                int cx = x + 8 + (i % 5) * 32, cy = py + (i / 5) * 40;
                storyRing(g, cx + 13, cy + 13, 13, e.getValue());
                avatar(g, e.getKey(), null, cx + 3, cy + 3, 20);
                Ui.scaled(g, Ui.clip(font, name(e.getKey()), 40), cx + 13, cy + 29, 0.6f, Ui.fg(), true);
                List<CompoundTag> l = e.getValue();
                os.hit(cx, cy, 28, 36, () -> openStories(l));
                i++;
            }
            py += ((i + 4) / 5) * 40 + 4;
        }
        Ui.text(g, "Comptes populaires", x + 8, py, Ui.sub());
        py += 12;
        for (var st : GramStars.STARS) {
            avatar(g, st.num(), null, x + 8, py + 2, 26);
            String cn = Ui.clip(font, st.name(), w - 110);
            Ui.text(g, cn, x + 40, py + 4, Ui.fg());
            verified(g, st.num(), x + 42 + font.width(cn), py + 4);
            g.drawString(font, Ui.clip(font, GramStars.count(followers(st.num())) + " abonnés", w - 110), x + 40, py + 16, Ui.sub(), false);
            followButton(g, st.num(), x + w - 62, py + 8, 56);
            os.hit(x, py, w - 66, 30, () -> openProfile(st.num()));
            py += 32;
        }
        // Joueurs du serveur que tu ne suis pas encore
        boolean header = false;
        for (String num : ClientPhone.gramNames.getAllKeys()) {
            if (num.equals(ClientPhone.gramKey) || ClientPhone.gramFollowing.contains(num)) continue;
            if (!header) {
                py += 4;
                Ui.text(g, "Joueurs du serveur", x + 8, py, Ui.sub());
                py += 12;
                header = true;
            }
            avatar(g, num, null, x + 8, py + 2, 26);
            Ui.text(g, Ui.clip(font, name(num), w - 110), x + 40, py + 4, Ui.fg());
            g.drawString(font, GramStars.count(followers(num)) + " abonnés", x + 40, py + 16, Ui.sub(), false);
            followButton(g, num, x + w - 62, py + 8, 56);
            os.hit(x, py, w - 66, 30, () -> openProfile(num));
            py += 32;
        }
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
        g.fill(x, y + TOP, x + w, top, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        Ui.text(g, "‹", x + 6, y + TOP + 5, Ui.fg());
        os.hit(x, y + TOP, 16, 18, () -> {
            tab = "feed";
            scroll = 0;
        });
        Ui.centered(g, "§lSuggestions", x + w / 2, y + TOP + 5, Ui.fg());
    }

    private void renderActivity(GuiGraphics g) {
        Ui.scaled(g, "Notifications", x + 8, y + TOP + 4, 1.3f, Ui.fg(), false);
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, bottom());
        int py = top + 2 - scroll;
        for (int i = ClientPhone.gramActivity.size() - 1; i >= 0; i--) {
            CompoundTag a = ClientPhone.gramActivity.get(i);
            String who = a.getString("name");
            String ty = a.getString("ty");
            // Compte qui a agi (anciennes notifications : retrouvé par son nom)
            String fk = a.getString("f");
            if (fk.isEmpty()) for (String k : ClientPhone.gramNames.getAllKeys()) if (ClientPhone.gramNames.getString(k).equals(who)) fk = k;
            if (!fk.isEmpty()) who = name(fk);
            String txt = switch (ty) {
                case "like" -> "a aimé ta publication.";
                case "comment" -> "a commenté : " + a.getString("tx");
                case "comlike" -> "a aimé ton commentaire : " + a.getString("tx");
                case "reply" -> "a répondu à ton commentaire : " + a.getString("tx");
                case "tag" -> "t'a identifié(e) " + a.getString("tx");
                default -> "a commencé à te suivre.";
            };
            String acct = fk;
            avatar(g, fk, who, x + 6, py + 2, 18);
            if (!fk.isEmpty()) os.hit(x, py, 26, 22, () -> openProfile(acct));
            boolean followNotif = ty.equals("follow") && !fk.isEmpty() && !fk.equals(ClientPhone.gramKey);
            List<String> lines = Ui.wrap(font, "§l" + who + "§r " + txt, w - (followNotif ? 90 : 60));
            int ly = py + 2;
            for (String l : lines) {
                g.drawString(font, l, x + 28, ly, Ui.fg(), false);
                ly += 10;
            }
            g.drawString(font, ago(a.getLong("ts")), x + 28, ly, Ui.sub(), false);
            CompoundTag post = find(a.getLong("post"));
            if (post != null) {
                var ph = PhotoCache.get(post.getLong("p"));
                if (ph != null) {
                    int side = Math.min(ph.w(), ph.h());
                    g.blit(ph.tex(), x + w - 26, py + 2, 20, 20, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
                }
                long id = post.getLong("id");
                os.hit(x + 26, py, w - 26, ly + 10 - py, () -> openPost(id));
            }
            if (followNotif) {
                // Abonné que je ne suis pas : « Suivre en retour » ; déjà suivi : « Message ».
                int bx = x + w - 62, by = py + 4;
                if (ClientPhone.gramFollowing.contains(acct)) {
                    Ui.roundRect(g, bx, by, 56, 14, 4, Ui.dark() ? 0xFF363636 : 0xFFEFEFEF);
                    Ui.centered(g, "Message", bx + 28, by + 3, Ui.fg());
                    os.hit(bx, by, 56, 14, () -> openDm(acct));
                } else {
                    Ui.roundRect(g, bx, by, 56, 14, 4, 0xFF0095F6);
                    Ui.scaled(g, "Suivre en retour", bx + 28, by + 4, 0.65f, 0xFFFFFFFF, true);
                    os.hit(bx, by, 56, 14, () -> {
                        CompoundTag t = ClientPhone.action("gram_follow");
                        t.putString("num", acct);
                        Net.toServer(t);
                        ClientPhone.gramFollowing.add(acct);
                    });
                }
            }
            py = Math.max(ly + 14, py + 26);
        }
        if (ClientPhone.gramActivity.isEmpty()) Ui.centered(g, "Aucune activité pour l'instant", x + w / 2, top + 30, Ui.sub());
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
    }

    private void renderProfile(GuiGraphics g) {
        String num = profile.isEmpty() ? ClientPhone.gramKey : profile;
        boolean me = num.equals(ClientPhone.gramKey);
        int top = y + TOP + 18;
        boolean star = GramStars.isStar(num);
        var st = star ? GramStars.star(num) : null;
        List<CompoundTag> mine = new ArrayList<>();
        if (star) {
            for (CompoundTag p : GramStars.posts()) if (p.getString("f").equals(num)) mine.add(p);
        } else {
            for (int i = ClientPhone.gramPosts.size() - 1; i >= 0; i--)
                if (ClientPhone.gramPosts.get(i).getString("f").equals(num)) mine.add(ClientPhone.gramPosts.get(i));
        }
        os.pushClip(g, x, top, x + w, bottom());
        int py = top + 4 - scroll;
        // Nom affiché : l'identifiant (@) MineGram choisi, jamais le pseudo Minecraft.
        String n = me ? ClientPhone.gramMe : name(num);
        avatar(g, num, n, x + 8, py, 40);
        String[][] stats = {{String.valueOf(mine.size()), "publications"}, {GramStars.count(followers(num)), "abonnés"},
                {String.valueOf(star && st != null ? st.following() : ClientPhone.gramFollowingCount.getInt(num)), "abonnements"}};
        for (int i = 0; i < 3; i++) {
            int cx = x + 56 + (w - 60) * (2 * i + 1) / 6;
            Ui.centered(g, stats[i][0], cx, py + 10, Ui.fg());
            Ui.scaled(g, stats[i][1], cx, py + 22, 0.6f, Ui.fg(), true);
        }
        py += 44;
        String pn = Ui.clip(font, n, w - 30);
        Ui.text(g, pn, x + 8, py, Ui.fg());
        verified(g, num, x + 10 + font.width(pn), py);
        py += 11;
        String b = star && st != null ? st.bio() : ClientPhone.gramBios.getString(num);
        if (!b.isEmpty()) {
            for (String l : Ui.wrap(font, b, w - 16)) {
                g.drawString(font, l, x + 8, py, Ui.fg(), false);
                py += 10;
            }
        }
        py += 4;
        if (me) {
            Ui.roundRect(g, x + 8, py, w - 16, 14, 4, Ui.dark() ? 0xFF363636 : 0xFFEFEFEF);
            Ui.centered(g, "Modifier le profil", x + w / 2, py + 3, Ui.fg());
            os.hit(x + 8, py, w - 16, 14, () -> {
                bio.value = ClientPhone.gramBios.getString(ClientPhone.gramKey);
                account.open(ClientPhone.gramMe);
                page = "bio";
                scroll = 0;
            });
        } else if (star) {
            followButton(g, num, x + 8, py, w - 16);
        } else {
            followButton(g, num, x + 8, py, (w - 20) / 2);
            Ui.roundRect(g, x + 12 + (w - 20) / 2, py, (w - 20) / 2, 14, 4, Ui.dark() ? 0xFF363636 : 0xFFEFEFEF);
            Ui.centered(g, "Message", x + 12 + (w - 20) * 3 / 4, py + 3, Ui.fg());
            os.hit(x + 12 + (w - 20) / 2, py, (w - 20) / 2, 14, () -> openDm(num));
        }
        py += 20;
        g.fill(x, py, x + w, py + 1, Ui.sep());
        py += 2;
        py = grid(g, mine, py);
        if (mine.isEmpty()) Ui.centered(g, "Aucune publication", x + w / 2, py + 16, Ui.sub());
        int content = py + scroll - top + 30;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
        g.fill(x, y + TOP, x + w, top, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        if (!me) {
            Ui.text(g, "‹", x + 6, y + TOP + 4, Ui.fg());
            os.hit(x, y + TOP, 16, 16, () -> {
                tab = "feed";
                scroll = 0;
            });
        }
        Ui.centered(g, "§l" + Ui.clip(font, n, w - 40), x + w / 2, y + TOP + 4, Ui.fg());
    }

    // ---------- Messages privés (Direct) ----------

    private String dmWith = "";
    private int dmScroll;
    private final TextField dmInput = new TextField("Votre message…").emoji();

    private void openInbox() {
        page = "inbox";
        scroll = 0;
    }

    private void openDm(String who) {
        dmWith = who;
        page = "dm";
        dmScroll = 0;
        dmInput.maxLen = 300;
        dmInput.onEnter = v -> sendDm();
        os.focused = dmInput;
        if (!com.minephone.client.GpsShare.pending.isEmpty()) dmInput.value = com.minephone.client.GpsShare.take();
        CompoundTag t = ClientPhone.action("gram_dm_read");
        t.putString("with", who);
        Net.toServer(t);
    }

    private void sendDm() {
        String tx = dmInput.value.trim();
        if (tx.isEmpty()) return;
        CompoundTag t = ClientPhone.action("gram_dm");
        t.putString("to", dmWith);
        t.putString("tx", tx);
        Net.toServer(t);
        dmInput.value = "";
    }

    /** Dernier message de chaque conversation, le plus récent en haut. */
    private static List<CompoundTag> threads() {
        java.util.LinkedHashMap<String, CompoundTag> last = new java.util.LinkedHashMap<>();
        String me = ClientPhone.gramKey;
        for (CompoundTag m : ClientPhone.gramDms) {
            String o = com.minephone.client.Groups.is(m.getString("t")) || m.getString("f").equals(me) ? m.getString("t") : m.getString("f");
            last.remove(o);
            last.put(o, m);
        }
        List<CompoundTag> l = new ArrayList<>(last.values());
        java.util.Collections.reverse(l);
        return l;
    }

    public static int unreadDms() {
        int n = 0;
        for (CompoundTag m : ClientPhone.gramDms) if (m.getString("t").equals(ClientPhone.gramKey) && !m.getBoolean("r")) n++;
        return n;
    }

    private void renderInbox(GuiGraphics g) {
        navBar(g, ClientPhone.gramMe, "‹", this::back, null, null);
        int top = y + TOP + 20;
        os.pushClip(g, x, top, x + w, y + h);
        int py = top + 4 - scroll;
        Ui.text(g, "§lMessages", x + 8, py, Ui.fg());
        String ng = "👥 Nouveau groupe";
        Ui.scaled(g, ng, x + w - 8 - font.width(ng) * 0.75f, py + 1, 0.75f, 0xFF0095F6, false);
        os.hit(x + w / 2, py - 2, w / 2, 12, () -> {
            picker.reset();
            page = "group";
            os.focused = picker.name;
        });
        py += 14;
        // Raccourcis : comptes suivis pour démarrer une conversation
        List<String> people = new ArrayList<>(ClientPhone.gramFollowing);
        for (int i = 0; i < people.size() && i < 6; i++) {
            String n = people.get(i);
            int cx = x + 8 + i * 30;
            avatar(g, n, null, cx + 2, py, 22);
            Ui.scaled(g, Ui.clip(font, name(n), 40), cx + 13, py + 25, 0.55f, Ui.sub(), true);
            os.hit(cx, py, 26, 32, () -> openDm(n));
        }
        if (!people.isEmpty()) py += 36;
        String me = ClientPhone.gramKey;
        List<CompoundTag> th = threads();
        for (CompoundTag m : th) {
            String o = com.minephone.client.Groups.is(m.getString("t")) || m.getString("f").equals(me) ? m.getString("t") : m.getString("f");
            boolean unread = m.getString("t").equals(me) && !m.getBoolean("r");
            avatar(g, o, null, x + 8, py + 2, 26);
            Ui.text(g, (unread ? "§l" : "") + Ui.clip(font, name(o), w - 70), x + 40, py + 4, Ui.fg());
            String prev = (m.getString("f").equals(me) ? "Vous : " : "") + m.getString("tx");
            Ui.scaled(g, Ui.clip(font, prev, (int) ((w - 70) / 0.75f)) + " · " + ago(m.getLong("ts")), x + 40, py + 16, 0.75f,
                    unread ? Ui.fg() : Ui.sub(), false);
            if (unread) Ui.circle(g, x + w - 12, py + 15, 3, 0xFF0095F6);
            os.hit(x, py, w, 30, () -> openDm(o));
            py += 32;
        }
        if (th.isEmpty()) {
            Ui.centered(g, "Aucun message", x + w / 2, py + 20, Ui.sub());
            Ui.centered(g, "Ouvre un profil puis « Message »", x + w / 2, py + 32, Ui.sub());
            py += 48;
        }
        int content = py + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    private void renderDm(GuiGraphics g) {
        ClientPhone.viewing = "mg:" + dmWith;
        String me = ClientPhone.gramKey;
        int bot = y + h - 26, top = y + TOP + 24;
        // En-tête : avatar + nom
        g.fill(x, y + TOP, x + w, top, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        Ui.text(g, "‹", x + 6, y + TOP + 6, Ui.fg());
        os.hit(x, y + TOP, 16, 20, this::back);
        avatar(g, dmWith, null, x + 18, y + TOP + 3, 16);
        Ui.text(g, Ui.clip(font, name(dmWith), w - 50), x + 38, y + TOP + 7, Ui.fg());
        if (com.minephone.client.Groups.is(dmWith)) {
            Ui.scaled(g, "ⓘ", x + w - 12, y + TOP + 5, 1.3f, Ui.fg(), true);
            os.hit(x + w - 22, y + TOP, 22, 20, () -> {
                manager.open("gram", dmWith);
                page = "ginfo";
            });
            Ui.scaled(g, "☎", x + w - 32, y + TOP + 5, 1.3f, Ui.fg(), true);
            os.hit(x + w - 42, y + TOP, 20, 20, () -> com.minephone.client.Groups.call("gram", dmWith));
        } else os.hit(x + 18, y + TOP, w - 40, 20, () -> openProfile(dmWith));
        g.fill(x, top - 1, x + w, top, Ui.sep());
        List<CompoundTag> conv = new ArrayList<>();
        for (CompoundTag m : ClientPhone.gramDms)
            if ((m.getString("f").equals(me) && m.getString("t").equals(dmWith)) || (m.getString("f").equals(dmWith) && m.getString("t").equals(me))
                    || (com.minephone.client.Groups.is(dmWith) && m.getString("t").equals(dmWith)))
                conv.add(m);
        // On empile depuis le bas.
        os.pushClip(g, x, top, x + w, bot);
        int py = bot - 4 + dmScroll;
        boolean markRead = false;
        for (int i = conv.size() - 1; i >= 0; i--) {
            CompoundTag m = conv.get(i);
            boolean mine = m.getString("f").equals(me);
            if (!mine && !m.getBoolean("r") && !com.minephone.client.Groups.is(dmWith)) markRead = true;
            String mtx = m.getString("tx");
            List<String> lines = new ArrayList<>(Ui.wrap(font, mtx, w * 2 / 3));
            boolean gpsMsg = com.minephone.client.GpsShare.parse(mtx) != null;
            if (!mine && com.minephone.client.Groups.is(dmWith)) lines.add(0, "§l" + Ui.clip(font, name(m.getString("f")), w * 2 / 3));
            if (gpsMsg) lines.add("§n▶ Y aller avec le GPS");
            // Publication partagée : vignette + auteur, cliquable.
            CompoundTag shared = m.getLong("post") != 0 ? find(m.getLong("post")) : null;
            if (m.getLong("post") != 0) {
                lines.clear();
                if (!mine && com.minephone.client.Groups.is(dmWith)) lines.add("§l" + Ui.clip(font, name(m.getString("f")), w * 2 / 3));
                lines.add(shared == null ? "§oPublication supprimée" : "§l" + Ui.clip(font, name(shared.getString("f")), w / 2 - 10));
            }
            int thumb = shared != null ? w / 2 : 0;
            int bw = 0;
            for (String l : lines) bw = Math.max(bw, font.width(l));
            bw = Math.max(bw, thumb) + 12;
            int bh = lines.size() * 10 + 6 + (thumb > 0 ? thumb + 4 : 0);
            py -= bh + 3;
            int bx = mine ? x + w - 6 - bw : x + 22;
            if (!mine && (i == conv.size() - 1 || conv.get(i + 1).getString("f").equals(me))) avatar(g, dmWith, null, x + 4, py + bh - 14, 14);
            if (mine) Ui.roundRectV(g, bx, py, bw, bh, 8, 0xFF7B4DFF, 0xFF3797F0);
            else Ui.roundRect(g, bx, py, bw, bh, 8, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
            int ly = py + 3;
            if (gpsMsg) os.hit(bx, py, bw, bh, () -> com.minephone.client.GpsShare.go(os, mtx));
            for (String l : lines) {
                g.drawString(font, l, bx + 6, ly + 1, mine ? 0xFFFFFFFF : Ui.fg(), false);
                ly += 10;
            }
            if (shared != null) {
                int tx0 = bx + 6, ty0 = ly + 1;
                var ph = shared.contains("img") ? null : PhotoCache.get(shared.getLong("p"));
                if (shared.contains("img")) GramStars.photo(g, shared.getString("img"), tx0, ty0, thumb, thumb);
                else if (shared.contains("item")) itemCard(g, shared, tx0, ty0, thumb, thumb);
                else if (ph != null) {
                    int side = Math.min(ph.w(), ph.h());
                    g.blit(ph.tex(), tx0, ty0, thumb, thumb, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
                } else g.fill(tx0, ty0, tx0 + thumb, ty0 + thumb, 0xFF2C2C2E);
                long sid = shared.getLong("id");
                os.hit(bx, py, bw, bh, () -> openPost(sid));
                long spid = shared.contains("img") || shared.contains("item") ? 0 : shared.getLong("p");
                if (spid > 0) os.rhit(bx, py, bw, bh, () -> ClientPhone.keepPhotoMenu(os, spid));
            }
            if (i == conv.size() - 1 && mine)
                Ui.scaled(g, m.getBoolean("r") ? "Vu" : "Envoyé", x + w - 8, py + bh + 1, 0.6f, Ui.sub(), false);
        }
        if (conv.isEmpty()) {
            avatar(g, dmWith, null, x + w / 2 - 20, top + 20, 40);
            Ui.centered(g, name(dmWith), x + w / 2, top + 66, Ui.fg());
            Ui.centered(g, "Dites bonjour 👋", x + w / 2, top + 80, Ui.sub());
        }
        int contentTop = py - dmScroll;
        os.popClip(g);
        dmScroll = Math.max(0, Math.min(dmScroll, Math.max(0, top - contentTop + 4)));
        if (markRead) {
            CompoundTag t = ClientPhone.action("gram_dm_read");
            t.putString("with", dmWith);
            Net.toServer(t);
            for (CompoundTag m : conv) if (!m.getString("f").equals(me)) m.putBoolean("r", true);
        }
        g.fill(x, bot, x + w, y + h, Ui.dark() ? 0xFF000000 : 0xFFFFFFFF);
        dmInput.render(os, g, x + 6, bot + 4, w - 46, 16, Ui.dark() ? 0xFF262626 : 0xFFEFEFEF);
        Ui.text(g, "Envoyer", x + w - 40, bot + 8, dmInput.value.isBlank() ? 0xFF7FC8F8 : 0xFF0095F6);
        os.hit(x + w - 42, bot + 4, 40, 16, this::sendDm);
    }

    private void renderBio(GuiGraphics g) {
        navBar(g, "Modifier le profil", "Annuler", () -> page = "", "OK", this::saveBio);
        int field = Ui.dark() ? 0xFF262626 : 0xFFEFEFEF;
        int cy = y + TOP + 24;
        // Photo de profil
        avatar(g, ClientPhone.gramKey, ClientPhone.gramMe, x + w / 2 - 18, cy, 36);
        cy += 40;
        Ui.centered(g, "Modifier la photo", x + w / 2, cy, 0xFF0095F6);
        os.hit(x + 8, cy - 2, w - 16, 12, () -> {
            page = "pfp";
            scroll = 0;
        });
        cy += 14;
        Ui.scaled(g, "BIO", x + 10, cy, 0.7f, Ui.sub(), false);
        cy += 9;
        bio.render(os, g, x + 6, cy, w - 12, 16, field);
        bio.onEnter = v -> saveBio();
        cy += 22;
        account.render(os, g, font, x, cy, w, 0xFF0095F6, Ui.sub(), field);
    }

    /** Choix de la photo de profil dans la galerie. */
    private void renderPfp(GuiGraphics g) {
        navBar(g, "Photo de profil", "‹", this::back, ClientPhone.gramPfp.getLong(ClientPhone.gramKey) > 0 ? "Retirer" : null, () -> setPfp(0));
        PhotosApp.grid(this, os, g, x, y + TOP + 22, w, h - TOP - 24, scroll, this::setPfp);
        if (ClientPhone.gallery.length == 0) Ui.centered(g, "Galerie vide : prends une photo d'abord", x + w / 2, y + h / 2, Ui.sub());
    }

    private void setPfp(long pid) {
        CompoundTag t = ClientPhone.action("gram_pfp");
        t.putLong("pid", pid);
        Net.toServer(t);
        if (pid > 0) ClientPhone.gramPfp.putLong(ClientPhone.gramKey, pid);
        else ClientPhone.gramPfp.remove(ClientPhone.gramKey);
        page = "bio";
    }

    private void saveBio() {
        CompoundTag t = ClientPhone.action("gram_bio");
        t.putString("bio", bio.value.trim());
        Net.toServer(t);
        page = "";
        os.focused = null;
    }

    @Override
    public boolean lightStatus() {
        return Ui.dark();
    }
}
