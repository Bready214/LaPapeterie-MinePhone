package com.minephone.client.pc;

import com.minephone.client.Lumi;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/**
 * Lumi Studio : les admins ajoutent à Lumi des phrases (avec variantes), ses réponses et des actions
 * (ouvrir une appli, musique, GPS, appel, message, lampe, volume, question oui/non, commande serveur).
 */
public class LumiStudioWin extends Win {
    private final PcField name = new PcField("Nom (ex. Météo)").max(40),
            phrases = new PcField("Phrases : quelle météo | il fait quel temps | mets {x}").max(400),
            replies = new PcField("Réponses : Il fait beau ! | Grand soleil, {joueur}").max(400),
            actions = new PcField("Actions : question:Un diamant ? ; cmd:/give {joueur} diamond").max(400),
            search = new PcField("Rechercher").max(40);
    private long editId;
    private boolean off, synced, help;
    private int scroll;
    private String error = "";

    private static final String[] HELP = {
            "§lPhrases§r : variantes séparées par |. {x} capture un morceau de la phrase (« mets {x} »).",
            "§lRéponses§r : une est tirée au hasard. Variables : {x}, {heure}, {date}, {joueur}.",
            "§lActions§r : séparées par ; et exécutées dans l'ordre :",
            "  app:ytmusic · app:gps · app:messages … ouvre une appli",
            "  musique:{x} · gps:Mairie · appel:Paul · message:Paul:Salut !",
            "  lampe:on / lampe:off · volume:50 / volume:+20 · stop (musique)",
            "  dire:texte · question:Tu veux ? (la suite seulement si « oui »)",
            "  cmd:/give {joueur} diamond 1 (exécutée par le serveur, droits admin)"};

    public LumiStudioWin() {
        super("Lumi Studio", "lumi", 440, 300);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (!synced) {
            synced = true;
            CompoundTag t = new CompoundTag();
            t.putString("a", "lumi_sync");
            Net.toServer(t);
        }
        g.fill(x, y, x + w, y + h, os.winBg());
        int lw = Math.min(230, w * 11 / 20);
        int fx = x + 8, cy = y + 8, fw = lw - 16;
        Pc.scaled(g, "§l" + (editId > 0 ? "Modifier la commande" : "Nouvelle commande"), fx, cy, 1f, os.fg());
        Pc.text(g, help ? "§nFormulaire" : "§nAide", fx + fw - 50, cy, Pc.accent());
        os.hit(fx + fw - 52, cy - 2, 54, 12, () -> help = !help);
        cy += 14;
        if (help || !Lumi.admin) {
            if (!Lumi.admin) {
                for (String l : Pc.wrap("Seuls les administrateurs du serveur peuvent ajouter ou modifier ce que Lumi comprend.", fw)) {
                    Pc.text(g, l, fx, cy, os.sub());
                    cy += 10;
                }
                cy += 4;
            }
            for (String hl : HELP)
                for (String l : Pc.wrap(hl, (int) (fw / 0.75f))) {
                    Pc.scaled(g, l, fx, cy, 0.75f, os.fg());
                    cy += 8;
                }
        } else {
            name.render(os, g, fx, cy, fw, 14);
            cy += 18;
            Pc.scaled(g, "Phrases (variantes séparées par |)", fx, cy, 0.7f, os.sub());
            phrases.render(os, g, fx, cy + 8, fw, 14);
            cy += 26;
            Pc.scaled(g, "Réponses (une au hasard, séparées par |)", fx, cy, 0.7f, os.sub());
            replies.render(os, g, fx, cy + 8, fw, 14);
            cy += 26;
            Pc.scaled(g, "Actions (séparées par ;) : voir Aide", fx, cy, 0.7f, os.sub());
            actions.render(os, g, fx, cy + 8, fw, 14);
            cy += 28;
            Pc.text(g, "§n" + (off ? "☐ Désactivée" : "☑ Activée"), fx, cy, off ? os.sub() : Pc.accent());
            os.hit(fx, cy - 2, 70, 12, () -> off = !off);
            cy += 14;
            Pc.round(g, fx, cy, 80, 15, 4, Pc.accent());
            Pc.centered(g, editId > 0 ? "Mettre à jour" : "Enregistrer", fx + 40, cy + 4, 0xFFFFFFFF);
            os.hit(fx, cy, 80, 15, this::save);
            if (editId > 0) {
                Pc.text(g, "§nAnnuler", fx + 88, cy + 4, os.sub());
                os.hit(fx + 86, cy, 44, 15, this::clear);
            }
            cy += 20;
            if (!error.isEmpty()) Pc.text(g, error, fx, cy, 0xFFC42B1C);
        }
        g.fill(x + lw, y + 4, x + lw + 1, y + h - 4, os.sep());
        // ---- Liste
        int lx = x + lw + 8, lww = w - lw - 14;
        search.render(os, g, lx, y + 6, lww, 14);
        Pc.scaled(g, Lumi.CUSTOM.size() + " commande(s) personnalisée(s)", lx, y + 23, 0.7f, os.sub());
        int top = y + 32;
        os.pushClip(g, lx, top, x + w, y + h);
        int ry = top - scroll;
        String q = search.value.trim().toLowerCase();
        for (CompoundTag c : Lumi.CUSTOM) {
            String title = c.getString("name").isEmpty() ? c.getString("phrases").split("[|]")[0].trim() : c.getString("name");
            if (!q.isEmpty() && !(title + " " + c.getString("phrases")).toLowerCase().contains(q)) continue;
            boolean sel = c.getLong("id") == editId;
            Pc.round(g, lx, ry, lww, 24, 4, sel ? (os.dark() ? 0xFF203A5A : 0xFFDCEBFF) : os.dark() ? 0xFF2B2B2B : 0xFFF3F3F3);
            Pc.text(g, Pc.clip((c.getBoolean("off") ? "§7" : "") + title, lww - 36), lx + 5, ry + 3, os.fg());
            Pc.scaled(g, Pc.clip("« " + c.getString("phrases") + " »", (int) ((lww - 36) / 0.65f)), lx + 5, ry + 14, 0.65f, os.sub());
            if (Lumi.admin) {
                Pc.text(g, "✎", lx + lww - 28, ry + 7, Pc.accent());
                os.hit(lx + lww - 32, ry, 14, 24, () -> edit(c));
                Pc.text(g, "✕", lx + lww - 12, ry + 7, 0xFFC42B1C);
                os.hit(lx + lww - 16, ry, 14, 24, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "lumi_del");
                    t.putLong("id", c.getLong("id"));
                    Net.toServer(t);
                    if (editId == c.getLong("id")) clear();
                });
            }
            ry += 27;
        }
        if (Lumi.CUSTOM.isEmpty()) Pc.text(g, "Aucune commande pour l'instant", lx, ry + 4, os.sub());
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    private void edit(CompoundTag c) {
        help = false;
        editId = c.getLong("id");
        name.value = c.getString("name");
        phrases.value = c.getString("phrases");
        replies.value = c.getString("replies");
        actions.value = c.getString("actions");
        off = c.getBoolean("off");
        error = "";
    }

    private void clear() {
        editId = 0;
        name.value = phrases.value = replies.value = actions.value = "";
        off = false;
        error = "";
    }

    private void save() {
        if (phrases.value.isBlank()) {
            error = "Ajoute au moins une phrase";
            return;
        }
        if (replies.value.isBlank() && actions.value.isBlank()) {
            error = "Ajoute une réponse ou une action";
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putString("a", "lumi_save");
        t.putLong("id", editId);
        t.putString("name", name.value.trim());
        t.putString("phrases", phrases.value.trim());
        t.putString("replies", replies.value.trim());
        t.putString("actions", actions.value.trim());
        t.putBoolean("off", off);
        Net.toServer(t);
        clear();
    }

    @Override
    public void scroll(double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
    }
}
