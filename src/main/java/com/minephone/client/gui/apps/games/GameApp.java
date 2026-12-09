package com.minephone.client.gui.apps.games;

import com.minephone.client.ClientPhone;
import com.minephone.client.GameNet;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/**
 * Base des jeux à deux, au tour par tour : contre le téléphone, ou contre un contact qui a aussi le jeu
 * (invitation par le réseau, l'état complet de la partie est envoyé à chaque coup).
 * Joueur 0 = celui qui invite (il commence), joueur 1 = l'invité.
 */
public abstract class GameApp extends App {
    protected final String id, title;
    protected final int accent;
    /** "menu", "pick" (choix du contact), "wait" (invitation envoyée), "solo", "online". */
    protected String mode = "menu";
    protected String opp = "";
    /** Mon numéro de joueur (0 ou 1) et le joueur dont c'est le tour. */
    protected int me, turn;
    /** Gagnant : -1 en cours, 0/1, 2 = match nul. */
    protected int winner = -1;
    private int aiWait;
    private int score0, score1;

    protected GameApp(String id, String title, int accent) {
        this.id = id;
        this.title = title;
        this.accent = accent;
    }

    // ---------- à écrire par chaque jeu

    /** Nouvelle partie (le joueur 0 commence). */
    protected abstract void newGame();

    protected abstract CompoundTag save();

    protected abstract void load(CompoundTag t);

    /** Plateau, dans la zone donnée ; les coups du joueur se déclarent avec os.hit et appellent {@link #played()}. */
    protected abstract void board(GuiGraphics g, int bx, int by, int bw, int bh);

    /** Coup du téléphone (joueur 1 en solo). */
    protected abstract void ai();

    // ---------- partie

    protected boolean myTurn() {
        return winner < 0 && turn == me && (mode.equals("solo") || mode.equals("online"));
    }

    /** Après un coup valide du joueur (ou de l'IA) : le jeu a déjà changé turn / winner. */
    protected void played() {
        if (winner >= 0) {
            if (winner == me) score0++;
            else if (winner != 2) score1++;
        }
        if (mode.equals("online")) {
            CompoundTag d = save();
            d.putInt("_turn", turn);
            d.putInt("_win", winner);
            GameNet.send(id, opp, "state", d);
        }
        if (mode.equals("solo") && winner < 0 && turn != me) aiWait = 14;
    }

    private void startSolo() {
        mode = "solo";
        me = 0;
        opp = "";
        score0 = score1 = 0;
        restart();
    }

    private void restart() {
        winner = -1;
        turn = 0;
        newGame();
        if (mode.equals("online") && me == 0) played();
    }

    private void quit() {
        if (mode.equals("online") || mode.equals("wait")) GameNet.send(id, opp, "quit", null);
        mode = "menu";
        opp = "";
    }

    @Override
    public void tick() {
        if (mode.equals("solo") && aiWait > 0 && --aiWait == 0 && winner < 0 && turn != me) {
            ai();
            played();
        }
        if (opp.isEmpty()) return;
        CompoundTag m;
        while ((m = GameNet.poll(id, opp)) != null) {
            switch (m.getString("k")) {
                case "accept" -> {
                    if (!mode.equals("wait")) continue;
                    mode = "online";
                    me = 0;
                    score0 = score1 = 0;
                    restart();
                }
                case "decline" -> {
                    ClientPhone.notify(id, title, ClientPhone.name(opp) + " a refusé la partie");
                    mode = "menu";
                }
                case "state" -> {
                    if (!mode.equals("online")) continue;
                    CompoundTag d = m.getCompound("d");
                    int before = winner;
                    load(d);
                    turn = d.getInt("_turn");
                    winner = d.getInt("_win");
                    if (before < 0 && winner >= 0) {
                        if (winner == me) score0++;
                        else if (winner != 2) score1++;
                    }
                }
                case "quit" -> {
                    ClientPhone.notify(id, title, ClientPhone.name(opp) + " a quitté la partie");
                    mode = "menu";
                    opp = "";
                    return;
                }
                default -> {}
            }
        }
    }

    @Override
    public boolean back() {
        if (mode.equals("menu")) return false;
        quit();
        return true;
    }

    @Override
    public void close() {
        if (mode.equals("online") || mode.equals("wait")) quit();
    }

    // ---------- rendu

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(x, y, x + w, y + h, Ui.dark() ? 0xFF141418 : 0xFFF2F2F7, Ui.dark() ? 0xFF0A0A0C : 0xFFE4E4EA);
        switch (mode) {
            case "menu" -> menu(g);
            case "pick" -> pick(g);
            case "wait" -> {
                navBar(g, title, "Annuler", this::quit, null, null);
                Ui.centered(g, "Invitation envoyée à", x + w / 2, y + h / 2 - 16, Ui.sub());
                Ui.scaled(g, Ui.clip(font, ClientPhone.name(opp), (int) ((w - 10) / 1.3f)), x + w / 2f, y + h / 2f - 4, 1.3f, Ui.fg(), true);
                int dots = (int) (System.currentTimeMillis() / 400 % 4);
                Ui.centered(g, "En attente" + ".".repeat(dots), x + w / 2, y + h / 2 + 14, accent);
            }
            default -> game(g);
        }
    }

    private void game(GuiGraphics g) {
        boolean online = mode.equals("online");
        navBar(g, title, "Quitter", this::quit, null, null);
        int hy = y + TOP + 22;
        String you = "Toi", them = online ? ClientPhone.name(opp) : "Téléphone";
        // Tableau des scores
        Ui.roundRect(g, x + 6, hy, w - 12, 22, 8, Ui.card());
        int c0 = turn == me && winner < 0 ? accent : Ui.sub(), c1 = turn != me && winner < 0 ? accent : Ui.sub();
        Ui.fit(g, you + " " + score0, x + 12, hy + 7, w / 2 - 20, 1f, c0, false);
        String r = score1 + " " + Ui.clip(font, them, w / 2 - 34);
        Ui.text(g, r, x + w - 12 - font.width(r), hy + 7, c1);
        Ui.centered(g, "–", x + w / 2, hy + 7, Ui.sub());
        // Message d'état
        String status = winner < 0 ? (turn == me ? "À toi de jouer" : online ? "Au tour de " + them + "…" : "Le téléphone réfléchit…")
                : winner == 2 ? "Match nul" : winner == me ? "Gagné !" : "Perdu";
        int sc = winner < 0 ? Ui.fg() : winner == me ? Ui.GREEN : winner == 2 ? Ui.ORANGE : Ui.RED;
        Ui.scaled(g, status, x + w / 2f, hy + 28, 1.1f, sc, true);
        int bt = hy + 44, bb = y + h - (winner >= 0 ? 34 : 8);
        board(g, x + 4, bt, w - 8, bb - bt);
        if (winner >= 0 && (!online || me == 0))
            button(g, "Rejouer", x + 20, y + h - 28, w - 40, 20, accent, this::restart);
        else if (winner >= 0) Ui.centered(g, "En attente de la revanche…", x + w / 2, y + h - 22, Ui.sub());
    }

    private void menu(GuiGraphics g) {
        int cy = y + TOP + 14;
        Ui.scaled(g, title, x + w / 2f, cy, 2f, accent, true);
        cy += 26;
        Ui.centered(g, "Seul ou avec un ami", x + w / 2, cy, Ui.sub());
        cy += 18;
        button(g, "Contre le téléphone", x + 14, cy, w - 28, 22, accent, this::startSolo);
        cy += 28;
        button(g, "Défier un contact", x + 14, cy, w - 28, 22, Ui.BLUE, () -> mode = "pick");
        cy += 36;
        List<CompoundTag> inv = new ArrayList<>();
        for (CompoundTag i : GameNet.INVITES) if (i.getString("g").equals(id)) inv.add(i);
        if (inv.isEmpty()) {
            Ui.scaled(g, "Les deux joueurs doivent avoir l'appli.", x + w / 2f, cy, 0.75f, Ui.sub(), true);
            return;
        }
        Ui.scaled(g, "INVITATIONS", x + 10, cy, 0.7f, Ui.sub(), false);
        cy += 10;
        for (CompoundTag i : inv) {
            String from = i.getString("from");
            Ui.roundRect(g, x + 6, cy, w - 12, 24, 8, Ui.card());
            Ui.fit(g, ClientPhone.name(from), x + 12, cy + 8, w - 90, 1f, Ui.fg(), false);
            Ui.roundRect(g, x + w - 76, cy + 4, 32, 16, 8, Ui.GREEN);
            Ui.scaled(g, "Jouer", x + w - 60, cy + 8, 0.75f, 0xFFFFFFFF, true);
            os.hit(x + w - 76, cy + 4, 32, 16, () -> {
                GameNet.INVITES.remove(i);
                opp = from;
                me = 1;
                mode = "online";
                score0 = score1 = 0;
                winner = -1;
                turn = 0;
                newGame();
                GameNet.send(id, from, "accept", null);
            });
            Ui.roundRect(g, x + w - 40, cy + 4, 30, 16, 8, Ui.RED);
            Ui.scaled(g, "Non", x + w - 25, cy + 8, 0.75f, 0xFFFFFFFF, true);
            os.hit(x + w - 40, cy + 4, 30, 16, () -> {
                GameNet.INVITES.remove(i);
                GameNet.send(id, from, "decline", null);
            });
            cy += 28;
            if (cy > y + h - 30) break;
        }
    }

    private void pick(GuiGraphics g) {
        navBar(g, "Défier", "Retour", () -> mode = "menu", null, null);
        int cy = y + TOP + 24;
        var keys = new ArrayList<>(ClientPhone.contacts.getAllKeys());
        keys.sort((a, b) -> ClientPhone.name(a).compareToIgnoreCase(ClientPhone.name(b)));
        if (keys.isEmpty()) Ui.centered(g, "Aucun contact", x + w / 2, cy + 20, Ui.sub());
        for (String n : keys) {
            if (ClientPhone.contacts.getTagType(n) != Tag.TAG_STRING) continue;
            Ui.roundRect(g, x + 6, cy, w - 12, 22, 8, Ui.card());
            Ui.fit(g, ClientPhone.name(n), x + 12, cy + 7, w - 40, 1f, Ui.fg(), false);
            Ui.text(g, "›", x + w - 16, cy + 7, Ui.sub());
            os.hit(x + 6, cy, w - 12, 22, () -> {
                opp = n;
                mode = "wait";
                GameNet.send(id, n, "invite", null);
            });
            cy += 26;
            if (cy > y + h - 24) break;
        }
    }
}
