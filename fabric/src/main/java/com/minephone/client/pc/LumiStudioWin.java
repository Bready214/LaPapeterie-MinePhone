package com.minephone.client.pc;

import com.minephone.client.Gps;
import com.minephone.client.Lumi;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/**
 * Lumi Studio : les admins apprennent de nouvelles demandes à Lumi. Phrases et réponses en listes,
 * actions choisies dans des menus (applis du téléphone, lieux du GPS, commandes du jeu…), texte libre partout.
 * Format enregistré : phrases « a | b », réponses « a | b », actions « type:valeur ; … ».
 */
public class LumiStudioWin extends Win {
    private final PcField name = new PcField("Nom de la commande (ex. Météo)").max(40),
            phraseIn = new PcField("Ajouter une phrase… (ex. mets {x} en boucle)").max(120),
            replyIn = new PcField("Ajouter une réponse… (ex. C'est parti, {joueur} !)").max(160),
            search = new PcField("Rechercher").max(40),
            vocWord = new PcField("Mot (ex. MineGram)").max(40), vocSay = new PcField("Se prononce (ex. mine gramme)").max(60),
            value = new PcField("").max(200), pickSearch = new PcField("Rechercher").max(40);
    private final List<String> phrases = new ArrayList<>(), replies = new ArrayList<>();
    private final List<String[]> actions = new ArrayList<>(); // {type, valeur}
    private long editId;
    private boolean off, synced, help;
    private int scroll, formScroll, pickScroll;
    private String error = "";
    /** Menu d'action ouvert : null = fermé, "" = choix du type, sinon type en cours de réglage. */
    private String picking;
    private int editIndex = -1;

    /** Types d'action : id, libellé, description. */
    private static final String[][] TYPES = {
            {"app", "Ouvrir une application", "Ouvre une appli du téléphone (proposée au téléchargement si absente)."},
            {"musique", "Lancer une musique", "Cherche et joue un titre sur YouTube Music."},
            {"gps", "Guidage GPS", "Lance l'itinéraire vers un lieu, une adresse ou un contact."},
            {"appel", "Appeler un contact", "Passe un appel au contact nommé."},
            {"message", "Envoyer un message", "Envoie un SMS à un contact."},
            {"lampe", "Lampe torche", "Allume ou éteint la lampe."},
            {"volume", "Volume", "Règle le volume des médias."},
            {"stop", "Arrêter la musique", "Coupe YouTube Music."},
            {"dire", "Dire une phrase", "Lumi prononce un texte (en plus de la réponse)."},
            {"question", "Poser une question oui/non", "Les actions suivantes ne s'exécutent que si le joueur répond oui."},
            {"cmd", "Commande du serveur", "Exécutée par le serveur avec les droits admin (ex. /give, /tp, /effect)."}};

    public LumiStudioWin() {
        super("Lumi Studio", "lumi", 560, 380);
        phraseIn.onEnter = v -> addTo(phrases, phraseIn);
        replyIn.onEnter = v -> addTo(replies, replyIn);
        value.onEnter = v -> confirmValue();
    }

    private static String label(String type) {
        for (String[] t : TYPES) if (t[0].equals(type)) return t[1];
        return type;
    }

    private static String valueLabel(String type, String v) {
        if (type.equals("app")) {
            var i = com.minephone.client.gui.Apps.ALL.get(v);
            return i == null ? v : i.name();
        }
        if (type.equals("lampe")) return v.equals("off") ? "éteindre" : "allumer";
        if (type.equals("message")) {
            int k = v.indexOf(':');
            return k < 0 ? v : v.substring(0, k) + " — « " + v.substring(k + 1) + " »";
        }
        return v;
    }

    private void addTo(List<String> l, PcField f) {
        String v = f.value.trim().replace("|", "/");
        if (!v.isEmpty() && !l.contains(v)) l.add(v);
        f.value = "";
    }

    private static final int HEAD = 34, PURPLE = 0xFF7B4DFF, CYAN = 0xFF2BB5E0, PINK = 0xFFE84393;

    /** Couleur et pictogramme de chaque type d'action. */
    private static int typeColor(String t) {
        return switch (t) {
            case "app" -> 0xFF3B82F6;
            case "musique" -> 0xFFE11D48;
            case "gps" -> 0xFF10B981;
            case "appel" -> 0xFF22C55E;
            case "message" -> 0xFF0EA5E9;
            case "lampe" -> 0xFFF59E0B;
            case "volume" -> 0xFF8B5CF6;
            case "stop" -> 0xFF64748B;
            case "dire" -> 0xFFEC4899;
            case "question" -> 0xFFF97316;
            case "cmd" -> 0xFF111827;
            default -> 0xFF6B7280;
        };
    }

    private static String typeGlyph(String t) {
        return switch (t) {
            case "app" -> "▣";
            case "musique" -> "♪";
            case "gps" -> "➤";
            case "appel" -> "☎";
            case "message" -> "✉";
            case "lampe" -> "☀";
            case "volume" -> "♫";
            case "stop" -> "■";
            case "dire" -> "❝";
            case "question" -> "?";
            case "cmd" -> "/";
            default -> "•";
        };
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t),
                bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }

    private void gradient(GuiGraphics g, int x, int y, int w, int h, int a, int b) {
        for (int i = 0; i < w; i += 2) g.fill(x + i, y, x + Math.min(w, i + 2), y + h, mix(a, b, i / (float) Math.max(1, w)));
    }

    private void badge(GuiGraphics g, String type, int x, int y, int s) {
        Pc.round(g, x, y, s, s, 4, typeColor(type));
        Pc.centered(g, typeGlyph(type), x + s / 2, y + (s - 8) / 2, 0xFFFFFFFF);
    }

    private void header(GuiGraphics g, int x, int y, int w) {
        gradient(g, x, y, w, HEAD, PURPLE, CYAN);
        // orbe de Lumi
        com.minephone.client.gui.Ui.circle(g, x + 18, y + HEAD / 2, 11, 0xFF2A1A5E);
        com.minephone.client.gui.Ui.circle(g, x + 18, y + HEAD / 2, 9, CYAN);
        com.minephone.client.gui.Ui.circle(g, x + 20, y + HEAD / 2 + 1, 5, PINK);
        com.minephone.client.gui.Ui.circle(g, x + 19, y + HEAD / 2, 2, 0xFFFFFFFF);
        Pc.scaled(g, "§lLumi Studio", x + 34, y + 7, 1.1f, 0xFFFFFFFF);
        Pc.scaled(g, "Apprends de nouvelles demandes à ton assistante", x + 34, y + 20, 0.7f, 0xFFE6E0FF);
        String role = Lumi.admin ? "● Administrateur" : "● Lecture seule";
        int rw = com.minephone.client.Hd.font().width(role) + 12;
        Pc.round(g, x + w - rw - 8, y + 10, rw, 14, 7, 0x40FFFFFF);
        Pc.text(g, role, x + w - rw - 2, y + 13, Lumi.admin ? 0xFFB8FFCF : 0xFFFFE0A0);
    }

    private int panel() {
        return os.dark() ? 0xFF2B2B2B : 0xFFF3F3F3;
    }

    // ------------------------------------------------------------ rendu

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (!synced) {
            synced = true;
            CompoundTag t = new CompoundTag();
            t.putString("a", "lumi_sync");
            Net.toServer(t);
        }
        g.fill(x, y, x + w, y + h, os.winBg());
        header(g, x, y, w);
        int hy = y + HEAD, hh = h - HEAD;
        int lw = Math.min(310, w * 3 / 5);
        renderForm(g, x, hy, lw, hh);
        g.fill(x + lw, hy, x + w, y + h, os.dark() ? 0xFF1B1B1F : 0xFFF7F5FC);
        g.fill(x + lw, hy, x + lw + 1, y + h, os.sep());
        renderList(g, x + lw + 8, hy, w - lw - 14, hh);
        if (picking != null) renderPicker(g, x, y, w, h);
    }

    private void section(GuiGraphics g, String title, String hint, int x, int y) {
        int col = title.startsWith("Phrases") ? CYAN : title.startsWith("Réponses") ? PINK : PURPLE;
        Pc.round(g, x - 2, y - 1, 3, 10, 1, col);
        x += 4;
        Pc.text(g, "§l" + title, x, y, col);
        if (hint != null) Pc.scaled(g, hint, x + com.minephone.client.Hd.font().width("§l" + title) + 6, y + 1, 0.65f, os.sub());
    }

    private void renderForm(GuiGraphics g, int x, int y, int lw, int h) {
        int fx = x + 8, fw = lw - 16;
        Pc.scaled(g, "§l" + (editId > 0 ? "Modifier la commande" : "Nouvelle commande"), fx, y + 6, 1f, os.fg());
        Pc.text(g, help ? "§nFormulaire" : "§n? Aide", fx + fw - 52, y + 6, Pc.accent());
        os.hit(fx + fw - 54, y + 4, 56, 12, () -> help = !help);
        int top = y + 20;
        if (!Lumi.admin || help) {
            int cy = top;
            String[] txt = {
                    !Lumi.admin ? "§cSeuls les administrateurs du serveur peuvent modifier ce que Lumi comprend." : "",
                    "§l1. Phrases§r : ce que le joueur dit après « Lumi ». Ajoute plusieurs variantes. {x} capture un morceau libre : « mets {x} en boucle ».",
                    "§l2. Réponses§r : Lumi en dit une au hasard. Variables : {x}, {heure}, {date}, {joueur}.",
                    "§l3. Actions§r : exécutées dans l'ordre. « Poser une question » bloque la suite tant que le joueur n'a pas dit oui.",
                    "Les commandes du serveur sont relues par le serveur : un joueur ne peut pas les modifier. Attention : tout joueur qui dit la phrase les déclenche."};
            for (String t : txt)
                for (String l : Pc.wrap(t, (int) (fw / 0.8f))) {
                    Pc.scaled(g, l, fx, cy, 0.8f, os.fg());
                    cy += 9;
                }
            return;
        }
        os.pushClip(g, x, top, x + lw, y + h - 26);
        int cy = top + 2 - formScroll;
        name.render(os, g, fx, cy, fw, 14);
        cy += 20;
        // ---- Phrases
        section(g, "Phrases", "ce que dit le joueur · {x} = morceau libre", fx, cy);
        cy += 12;
        cy = chips(g, phrases, fx, cy, fw, true);
        phraseIn.render(os, g, fx, cy, fw - 24, 14);
        plus(g, fx + fw - 20, cy, () -> addTo(phrases, phraseIn));
        cy += 22;
        // ---- Réponses
        section(g, "Réponses", "une au hasard · {x} {heure} {date} {joueur}", fx, cy);
        cy += 12;
        cy = chips(g, replies, fx, cy, fw, false);
        replyIn.render(os, g, fx, cy, fw - 24, 14);
        plus(g, fx + fw - 20, cy, () -> addTo(replies, replyIn));
        cy += 22;
        // ---- Actions
        section(g, "Actions", "dans l'ordre", fx, cy);
        cy += 12;
        for (int i = 0; i < actions.size(); i++) {
            String[] a = actions.get(i);
            int k = i;
            boolean q = a[0].equals("question");
            Pc.round(g, fx, cy, fw, 16, 4, q ? (os.dark() ? 0xFF3A3220 : 0xFFFFF3D6) : panel());
            g.fill(fx, cy + 2, fx + 2, cy + 14, typeColor(a[0]));
            badge(g, a[0], fx + 5, cy + 2, 12);
            Pc.scaled(g, Pc.clip("§l" + label(a[0]) + "§r" + (a[1].isEmpty() ? "" : " : " + valueLabel(a[0], a[1])), (int) ((fw - 70) / 0.75f)),
                    fx + 21, cy + 5, 0.75f, os.fg());
            os.hit(fx, cy, fw - 50, 16, () -> openEdit(k));
            if (i > 0) {
                Pc.text(g, "↑", fx + fw - 44, cy + 4, os.sub());
                os.hit(fx + fw - 46, cy, 11, 16, () -> java.util.Collections.swap(actions, k, k - 1));
            }
            if (i < actions.size() - 1) {
                Pc.text(g, "↓", fx + fw - 32, cy + 4, os.sub());
                os.hit(fx + fw - 34, cy, 11, 16, () -> java.util.Collections.swap(actions, k, k + 1));
            }
            Pc.text(g, "✕", fx + fw - 14, cy + 4, 0xFFC42B1C);
            os.hit(fx + fw - 18, cy, 16, 16, () -> actions.remove(k));
            cy += 18;
        }
        gradient(g, fx, cy, fw, 16, PURPLE, CYAN);
        Pc.centered(g, "§l+ Ajouter une action", fx + fw / 2, cy + 4, 0xFFFFFFFF);
        os.hit(fx, cy, fw, 16, () -> {
            picking = "";
            editIndex = -1;
            pickScroll = 0;
        });
        cy += 22;
        int content = cy + formScroll - top;
        os.popClip(g);
        formScroll = Math.max(0, Math.min(formScroll, content - (h - 46)));
        // ---- Barre du bas
        int by = y + h - 22;
        g.fill(x + 4, by - 4, x + lw - 4, by - 3, os.sep());
        Pc.text(g, "§n" + (off ? "☐ Désactivée" : "☑ Activée"), fx, by + 4, off ? os.sub() : Pc.accent());
        os.hit(fx, by, 70, 16, () -> off = !off);
        int bw = 86;
        if (editId > 0 || !phrases.isEmpty()) {
            Pc.text(g, "§nAnnuler", fx + fw - bw - 50, by + 4, os.sub());
            os.hit(fx + fw - bw - 52, by, 46, 16, this::clear);
        }
        Pc.round(g, fx + fw - bw, by, bw, 16, 4, PURPLE);
        Pc.centered(g, editId > 0 ? "Mettre à jour" : "Enregistrer", fx + fw - bw / 2, by + 4, 0xFFFFFFFF);
        os.hit(fx + fw - bw, by, bw, 16, this::save);
        if (!error.isEmpty()) Pc.scaled(g, error, fx + 74, by + 5, 0.7f, 0xFFC42B1C);
    }

    private void plus(GuiGraphics g, int x, int y, Runnable r) {
        Pc.round(g, x, y, 20, 14, 4, PURPLE);
        Pc.centered(g, "§l+", x + 10, y + 3, 0xFFFFFFFF);
        os.hit(x, y, 20, 14, r);
    }

    /** Liste d'étiquettes supprimables (phrases, réponses). */
    private int chips(GuiGraphics g, List<String> l, int x, int y, int w, boolean quote) {
        var font = com.minephone.client.Hd.font();
        int cx = x;
        for (int i = 0; i < l.size(); i++) {
            String t = quote ? "« " + l.get(i) + " »" : l.get(i);
            int tw = (int) (Math.min(font.width(t), (w - 20) / 0.75f) * 0.75f) + 18;
            if (cx + tw > x + w && cx > x) {
                cx = x;
                y += 15;
            }
            Pc.round(g, cx, y, tw, 13, 6, os.dark() ? 0xFF203A5A : 0xFFDCEBFF);
            Pc.scaled(g, Pc.clip(t, (int) ((w - 20) / 0.75f)), cx + 4, y + 3, 0.75f, os.fg());
            Pc.scaled(g, "✕", cx + tw - 9, y + 3, 0.75f, 0xFFC42B1C);
            int k = i;
            os.hit(cx + tw - 12, y, 12, 13, () -> l.remove(k));
            cx += tw + 3;
        }
        return l.isEmpty() ? y : y + 16;
    }

    private boolean vocabView;

    /** Vocabulaire de Lumi : mots qu'elle doit reconnaître (noms d'applis, de joueurs, de lieux…). */
    private void renderVocab(GuiGraphics g, int lx, int y, int lww, int h) {
        var voc = Lumi.vocab();
        Pc.text(g, "§lVocabulaire de Lumi", lx, y + 6, os.fg());
        Pc.text(g, "§n‹ Commandes", lx + lww - 64, y + 6, Pc.accent());
        os.hit(lx + lww - 66, y + 4, 66, 12, () -> vocabView = false);
        int ty = y + 18;
        for (String l : Pc.wrap("Ajoute les mots qu'elle comprend mal (partagés avec le Lumi de tous les joueurs). Indique comment tu les dis s'ils ne s'écrivent pas comme ils se prononcent : elle les reconnaîtra à l'oreille. Les noms de tes commandes sont aussi appris automatiquement.", (int) (lww / 0.65f))) {
            Pc.scaled(g, l, lx, ty, 0.65f, os.sub());
            ty += 7;
        }
        ty += 3;
        int fw = (lww - 52) / 2;
        vocWord.render(os, g, lx, ty, fw, 14);
        vocSay.render(os, g, lx + fw + 4, ty, fw, 14);
        os.button(g, "Ajouter", lx + lww - 44, ty, 44, 14, true, () -> {
            String wd = vocWord.value.trim();
            if (wd.isEmpty() || !Lumi.admin) return;
            voc.removeIf(v -> v[0].equalsIgnoreCase(wd));
            voc.add(new String[]{wd, vocSay.value.trim()});
            Lumi.saveVocab();
            vocWord.value = "";
            vocSay.value = "";
        });
        int top = ty + 20;
        os.pushClip(g, lx, top, lx + lww + 6, y + h);
        int ry = top - scroll;
        for (int i = 0; i < voc.size(); i++) {
            String[] v = voc.get(i);
            Pc.round(g, lx, ry, lww, 18, 5, os.dark() ? 0xFF26262C : 0xFFFFFFFF);
            Pc.text(g, Pc.clip("§l" + v[0], lww / 2), lx + 6, ry + 5, os.fg());
            if (!v[1].isEmpty()) Pc.scaled(g, Pc.clip("se dit « " + v[1] + " »", (int) ((lww / 2 - 20) / 0.7f)), lx + lww / 2, ry + 6, 0.7f, os.sub());
            Pc.text(g, "✕", lx + lww - 12, ry + 5, 0xFFC42B1C);
            int k = i;
            if (Lumi.admin) os.hit(lx + lww - 16, ry, 16, 18, () -> {
                voc.remove(k);
                Lumi.saveVocab();
            });
            ry += 21;
        }
        if (voc.isEmpty()) Pc.scaled(g, "Aucun mot ajouté.", lx, ry + 4, 0.75f, os.sub());
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    private void renderList(GuiGraphics g, int lx, int y, int lww, int h) {
        if (vocabView) {
            renderVocab(g, lx, y, lww, h);
            return;
        }
        search.render(os, g, lx, y + 6, lww - 74, 14);
        os.button(g, "Vocabulaire (" + Lumi.vocab().size() + ")", lx + lww - 70, y + 6, 70, 14, false, () -> {
            vocabView = true;
            scroll = 0;
        });
        Pc.scaled(g, Lumi.CUSTOM.size() + " commande(s) apprise(s) à Lumi", lx, y + 23, 0.7f, os.sub());
        int top = y + 32;
        os.pushClip(g, lx, top, lx + lww + 6, y + h);
        int ry = top - scroll;
        String q = search.value.trim().toLowerCase();
        for (CompoundTag c : Lumi.CUSTOM) {
            String title = c.getString("name").isEmpty() ? c.getString("phrases").split("[|]")[0].trim() : c.getString("name");
            if (!q.isEmpty() && !(title + " " + c.getString("phrases")).toLowerCase().contains(q)) continue;
            boolean sel = c.getLong("id") == editId;
            int n = c.getString("actions").isBlank() ? 0 : c.getString("actions").split(";").length;
            Pc.round(g, lx, ry, lww, 34, 5, sel ? (os.dark() ? 0xFF2E2350 : 0xFFE9E1FF) : (os.dark() ? 0xFF26262C : 0xFFFFFFFF));
            g.fill(lx, ry + 3, lx + 3, ry + 31, c.getBoolean("off") ? 0xFF6B7280 : mix(PURPLE, CYAN, (ry % 97) / 97f));
            String[] firstAct = c.getString("actions").split(";")[0].trim().split(":");
            if (n > 0) badge(g, firstAct[0].trim().toLowerCase(), lx + lww - 34, ry + 11, 12);
            Pc.text(g, Pc.clip((c.getBoolean("off") ? "§7" : "§l") + title, lww - 40), lx + 5, ry + 3, os.fg());
            Pc.scaled(g, Pc.clip("« " + c.getString("phrases").replace(" | ", " » « ") + " »", (int) ((lww - 40) / 0.65f)), lx + 5, ry + 14, 0.65f, os.sub());
            Pc.scaled(g, (c.getBoolean("off") ? "Désactivée · " : "") + n + " action(s)", lx + 5, ry + 23, 0.65f, os.sub());
            if (Lumi.admin) {
                os.hit(lx, ry, lww - 18, 34, () -> edit(c));
                Pc.text(g, "✕", lx + lww - 12, ry + 12, 0xFFC42B1C);
                os.hit(lx + lww - 16, ry, 14, 34, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "lumi_del");
                    t.putLong("id", c.getLong("id"));
                    Net.toServer(t);
                    if (editId == c.getLong("id")) clear();
                });
            }
            ry += 37;
        }
        if (Lumi.CUSTOM.isEmpty()) {
            for (String l : Pc.wrap("Aucune commande pour l'instant. Remplis le formulaire à gauche pour apprendre une nouvelle demande à Lumi.", lww))
                Pc.scaled(g, l, lx, (ry += 10), 0.75f, os.sub());
        }
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    // ------------------------------------------------------------ menus d'action

    private void openEdit(int i) {
        editIndex = i;
        String[] a = actions.get(i);
        picking = a[0];
        value.value = a[1];
        pickSearch.value = "";
        pickScroll = 0;
        if (a[0].equals("cmd")) {
            cmdRoot = a[1].replaceFirst("^/", "").split(" ")[0];
        }
    }

    private String cmdRoot = "";

    private void choose(String type) {
        picking = type;
        value.value = "";
        pickSearch.value = "";
        pickScroll = 0;
        cmdRoot = "";
        if (type.equals("stop")) commit("stop", "");
    }

    private void commit(String type, String v) {
        String[] a = {type, v.trim().replace(";", ",")};
        if (editIndex >= 0 && editIndex < actions.size()) actions.set(editIndex, a);
        else actions.add(a);
        picking = null;
        editIndex = -1;
        os.focused = null;
    }

    private void confirmValue() {
        if (picking == null || picking.isEmpty()) return;
        String v = value.value.trim();
        if (v.isEmpty() && !picking.equals("stop")) return;
        if (picking.equals("cmd") && !v.startsWith("/")) v = "/" + v;
        commit(picking, v);
    }

    private void renderPicker(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xA0000000);
        os.hit(x, y, w, h, () -> {});
        int pw = Math.min(w - 40, 360), ph = h - 30, px = x + (w - pw) / 2, py = y + 15;
        Pc.round(g, px, py, pw, ph, 8, os.winBg());
        Pc.outline(g, px, py, pw, ph, os.sep());
        String title = picking.isEmpty() ? "Ajouter une action" : label(picking);
        if (picking.isEmpty()) gradient(g, px + 1, py + 1, pw - 2, 20, PURPLE, CYAN);
        else gradient(g, px + 1, py + 1, pw - 2, 20, typeColor(picking), mix(typeColor(picking), 0xFFFFFFFF, 0.35f));
        Pc.text(g, "§l" + title, px + 10, py + 7, 0xFFFFFFFF);
        Pc.text(g, "✕", px + pw - 16, py + 7, 0xFFFFFFFF);
        os.hit(px + pw - 20, py + 4, 18, 16, () -> {
            picking = null;
            os.focused = null;
        });
        if (!picking.isEmpty() && editIndex < 0) {
            Pc.text(g, "§n‹ Retour", px + pw - 80, py + 7, 0xFFFFFFFF);
            os.hit(px + pw - 82, py + 4, 50, 14, () -> picking = "");
        }
        int ix = px + 10, iw = pw - 20, top = py + 24;
        switch (picking) {
            case "" -> {
                os.pushClip(g, px, top, px + pw, py + ph - 4);
                int ry = top - pickScroll;
                for (String[] t : TYPES) {
                    Pc.round(g, ix, ry, iw, 24, 5, panel());
                    badge(g, t[0], ix + 4, ry + 4, 16);
                    Pc.text(g, "§l" + t[1], ix + 26, ry + 3, os.fg());
                    Pc.scaled(g, Pc.clip(t[2], (int) ((iw - 32) / 0.65f)), ix + 26, ry + 14, 0.65f, os.sub());
                    os.hit(ix, ry, iw, 24, () -> choose(t[0]));
                    ry += 26;
                }
                os.popClip(g);
                clampPick(ry, top, py + ph - 4);
            }
            case "app" -> {
                pickSearch.render(os, g, ix, top, iw, 14);
                String q = pickSearch.value.trim().toLowerCase();
                os.pushClip(g, px, top + 18, px + pw, py + ph - 4);
                int cols = Math.max(3, iw / 70), cw = iw / cols, n = 0;
                int ry = top + 20 - pickScroll;
                for (var a : com.minephone.client.gui.Apps.ALL.values()) {
                    if (!q.isEmpty() && !(a.name() + " " + a.id() + " " + a.category()).toLowerCase().contains(q)) continue;
                    int cx = ix + (n % cols) * cw, cy = ry + (n / cols) * 44;
                    boolean sel = a.id().equals(value.value);
                    if (sel) Pc.round(g, cx + 2, cy, cw - 4, 42, 6, os.dark() ? 0xFF203A5A : 0xFFDCEBFF);
                    com.minephone.client.gui.Apps.drawIcon(g, a.id(), cx + cw / 2 - 11, cy + 3, 22);
                    String nm = Pc.clip(a.name(), (int) ((cw - 4) / 0.65f));
                    Pc.scaled(g, nm, cx + cw / 2f - com.minephone.client.Hd.font().width(nm) * 0.65f / 2, cy + 29, 0.65f, os.fg());
                    String id = a.id();
                    os.hit(cx + 2, cy, cw - 4, 42, () -> commit("app", id));
                    n++;
                }
                int end = ry + ((n + cols - 1) / cols) * 44;
                os.popClip(g);
                clampPick(end, top + 20, py + ph - 4);
            }
            case "gps" -> {
                hint(g, "Écris un lieu, une adresse, un contact ou {x}, ou choisis une adresse du GPS :", ix, top, iw);
                value.render(os, g, ix, top + 20, iw - 54, 14);
                ok(g, ix + iw - 50, top + 20);
                os.pushClip(g, px, top + 40, px + pw, py + ph - 4);
                int ry = top + 40 - pickScroll;
                for (CompoundTag p : Gps.PLACES) {
                    Pc.round(g, ix, ry, iw, 16, 4, panel());
                    Pc.scaled(g, Pc.clip(p.getString("name") + (p.getString("cat").isEmpty() ? "" : " · " + p.getString("cat")), (int) ((iw - 10) / 0.8f)),
                            ix + 5, ry + 5, 0.8f, os.fg());
                    String nm = p.getString("name");
                    os.hit(ix, ry, iw, 16, () -> commit("gps", nm));
                    ry += 18;
                }
                if (Gps.PLACES.isEmpty()) Pc.scaled(g, "Aucune adresse dans Gestion GPS.", ix, ry + 4, 0.75f, os.sub());
                os.popClip(g);
                clampPick(ry, top + 40, py + ph - 4);
            }
            case "appel", "message" -> {
                boolean msg = picking.equals("message");
                hint(g, msg ? "Nom du contact, deux-points, puis le texte. Ex. : Paul:J'arrive dans 5 minutes"
                        : "Nom du contact tel qu'il est enregistré dans le téléphone du joueur, ou {x}.", ix, top, iw);
                value.render(os, g, ix, top + 30, iw - 54, 14);
                ok(g, ix + iw - 50, top + 30);
            }
            case "lampe" -> {
                int bw = (iw - 10) / 2;
                bigChoice(g, "Allumer", ix, top + 6, bw, () -> commit("lampe", "on"));
                bigChoice(g, "Éteindre", ix + bw + 10, top + 6, bw, () -> commit("lampe", "off"));
            }
            case "volume" -> {
                hint(g, "Choisis un niveau, ou écris un nombre (50) ou une variation (+20, -20) :", ix, top, iw);
                String[] vs = {"0", "25", "50", "75", "100", "+20", "-20"};
                int bw = (iw - 6 * 4) / 7;
                for (int i = 0; i < vs.length; i++) {
                    String v = vs[i];
                    bigChoice(g, v.startsWith("+") || v.startsWith("-") ? v : v + " %", ix + i * (bw + 4), top + 22, bw, () -> commit("volume", v));
                }
                value.render(os, g, ix, top + 50, iw - 54, 14);
                ok(g, ix + iw - 50, top + 50);
            }
            case "cmd" -> renderCmd(g, px, py, pw, ph, ix, iw, top);
            default -> { // musique, dire, question : texte libre
                String hn = switch (picking) {
                    case "musique" -> "Titre ou artiste à jouer. {x} reprend le morceau dit par le joueur.";
                    case "question" -> "Question posée au joueur. Si sa réponse n'est pas « oui », les actions suivantes sont annulées.";
                    default -> "Texte prononcé par Lumi. Variables : {x}, {heure}, {date}, {joueur}.";
                };
                hint(g, hn, ix, top, iw);
                value.render(os, g, ix, top + 30, iw - 54, 14);
                ok(g, ix + iw - 50, top + 30);
            }
        }
    }

    private void renderCmd(GuiGraphics g, int px, int py, int pw, int ph, int ix, int iw, int top) {
        if (cmdRoot.isEmpty()) {
            hint(g, "Choisis une commande du jeu (ou des mods), puis complète-la :", ix, top, iw);
            pickSearch.render(os, g, ix, top + 12, iw, 14);
            String q = pickSearch.value.trim().toLowerCase().replaceFirst("^/", "");
            List<String> cmds = new ArrayList<>();
            var con = Minecraft.getInstance().getConnection();
            if (con != null) for (var n : con.getCommands().getRoot().getChildren()) cmds.add(n.getName());
            cmds.sort(String::compareTo);
            os.pushClip(g, px, top + 30, px + pw, py + ph - 4);
            int cols = 3, cw = iw / cols, n = 0, ry = top + 30 - pickScroll;
            for (String c : cmds) {
                if (!q.isEmpty() && !c.contains(q)) continue;
                int cx = ix + (n % cols) * cw, cy = ry + (n / cols) * 15;
                Pc.round(g, cx + 1, cy, cw - 2, 13, 3, panel());
                Pc.scaled(g, Pc.clip("/" + c, (int) ((cw - 8) / 0.75f)), cx + 4, cy + 3, 0.75f, os.fg());
                os.hit(cx + 1, cy, cw - 2, 13, () -> {
                    cmdRoot = c;
                    value.value = "/" + c + " ";
                    os.focused = value;
                });
                n++;
            }
            if (cmds.isEmpty()) Pc.scaled(g, "Liste indisponible : écris la commande à la main ci-dessous.", ix, ry + 4, 0.75f, os.sub());
            int end = ry + ((n + cols - 1) / cols) * 15;
            os.popClip(g);
            clampPick(end, top + 30, py + ph - 24);
            g.fill(px + 4, py + ph - 24, px + pw - 4, py + ph - 23, os.sep());
            value.render(os, g, ix, py + ph - 19, iw - 54, 14);
            ok(g, ix + iw - 50, py + ph - 19);
            return;
        }
        Pc.text(g, "§l/" + cmdRoot, ix, top, 0xFFE0A030);
        Pc.text(g, "§nAutre commande", ix + iw - 84, top, Pc.accent());
        os.hit(ix + iw - 86, top - 2, 88, 12, () -> cmdRoot = "");
        hint(g, "Complète la commande. {joueur} = celui qui parle à Lumi, {x} = morceau libre de la phrase.", ix, top + 14, iw);
        value.render(os, g, ix, top + 38, iw - 54, 14);
        ok(g, ix + iw - 50, top + 38);
        // aide : arguments possibles proposés par le jeu
        var con = Minecraft.getInstance().getConnection();
        if (con != null) {
            var node = con.getCommands().getRoot().getChild(cmdRoot);
            if (node != null) {
                String[] usage = con.getCommands().getSmartUsage(node, null).values().toArray(new String[0]);
                int cy = top + 60;
                Pc.scaled(g, "Utilisations possibles :", ix, cy, 0.7f, os.sub());
                cy += 9;
                for (int i = 0; i < usage.length && cy < py + ph - 16; i++) {
                    String u = "/" + cmdRoot + " " + usage[i];
                    Pc.scaled(g, Pc.clip(u, (int) (iw / 0.7f)), ix, cy, 0.7f, os.fg());
                    os.hit(ix, cy - 1, iw, 9, () -> {
                        value.value = u.replaceAll("<[^>]*targets?[^>]*>", "{joueur}").replaceAll("[\\[<][^\\]>]*[\\]>]", "").replaceAll("\\s+", " ").trim() + " ";
                        os.focused = value;
                    });
                    cy += 10;
                }
            }
        }
    }

    private void hint(GuiGraphics g, String t, int x, int y, int w) {
        for (String l : Pc.wrap(t, (int) (w / 0.75f))) {
            Pc.scaled(g, l, x, y, 0.75f, os.sub());
            y += 9;
        }
    }

    private void ok(GuiGraphics g, int x, int y) {
        Pc.round(g, x, y, 50, 14, 4, PURPLE);
        Pc.centered(g, "Valider", x + 25, y + 3, 0xFFFFFFFF);
        os.hit(x, y, 50, 14, this::confirmValue);
    }

    private void bigChoice(GuiGraphics g, String t, int x, int y, int w, Runnable r) {
        Pc.round(g, x, y, w, 20, 5, panel());
        Pc.outline(g, x, y, w, 20, PURPLE);
        Pc.centered(g, t, x + w / 2, y + 6, os.fg());
        os.hit(x, y, w, 20, r);
    }

    private void clampPick(int end, int top, int bottom) {
        int content = end + pickScroll - top;
        pickScroll = Math.max(0, Math.min(pickScroll, content - (bottom - top)));
    }

    // ------------------------------------------------------------ données

    private void edit(CompoundTag c) {
        help = false;
        picking = null;
        editId = c.getLong("id");
        name.value = c.getString("name");
        phrases.clear();
        replies.clear();
        actions.clear();
        for (String p : c.getString("phrases").split("[|\n]")) if (!p.isBlank()) phrases.add(p.trim());
        for (String p : c.getString("replies").split("[|\n]")) if (!p.isBlank()) replies.add(p.trim());
        for (String a : c.getString("actions").split(";")) {
            a = a.trim();
            if (a.isEmpty()) continue;
            int k = a.indexOf(':');
            actions.add(new String[]{(k < 0 ? a : a.substring(0, k)).trim().toLowerCase(), k < 0 ? "" : a.substring(k + 1).trim()});
        }
        off = c.getBoolean("off");
        error = "";
        formScroll = 0;
    }

    private void clear() {
        editId = 0;
        name.value = phraseIn.value = replyIn.value = "";
        phrases.clear();
        replies.clear();
        actions.clear();
        off = false;
        error = "";
        formScroll = 0;
    }

    private void save() {
        if (!phraseIn.value.isBlank()) addTo(phrases, phraseIn);
        if (!replyIn.value.isBlank()) addTo(replies, replyIn);
        if (phrases.isEmpty()) {
            error = "Ajoute au moins une phrase";
            return;
        }
        if (replies.isEmpty() && actions.isEmpty()) {
            error = "Ajoute une réponse ou une action";
            return;
        }
        StringBuilder acts = new StringBuilder();
        for (String[] a : actions) acts.append(acts.length() > 0 ? " ; " : "").append(a[0]).append(a[1].isEmpty() ? "" : ":" + a[1]);
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_save");
        t.putLong("id", editId);
        t.putString("name", name.value.trim());
        t.putString("phrases", String.join(" | ", phrases));
        t.putString("replies", String.join(" | ", replies));
        t.putString("actions", acts.toString());
        t.putBoolean("off", off);
        Net.toServer(t);
        clear();
    }

    @Override
    public void scroll(double d) {
        int s = (int) (d * 14);
        if (picking != null) pickScroll = Math.max(0, pickScroll - s);
        else {
            var mc = Minecraft.getInstance();
            double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
            if (mx < x + Math.min(310, w * 3 / 5)) formScroll = Math.max(0, formScroll - s);
            else scroll = Math.max(0, scroll - s);
        }
    }
}
