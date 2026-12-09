package com.minephone.client.gui.apps.games;

import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Ultimo : jeu de cartes de couleurs. Pose une carte de même couleur ou de même valeur ; +2, Passe, Joker
 * et +4 pimentent la partie. Le premier qui n'a plus de cartes gagne.
 * Carte = couleur * 16 + valeur ; couleurs 0..3, 4 = noire ; valeurs 0..9, 10 = +2, 11 = Passe, 13 = Joker, 14 = +4.
 */
public class UltimoApp extends GameApp {
    private static final int[] COLORS = {0xFFE8343C, 0xFFF5C518, 0xFF2EAA4F, 0xFF1F74D6};
    private static final String[] CNAME = {"Rouge", "Jaune", "Vert", "Bleu"};
    private List<Integer> deck = new ArrayList<>(), h0 = new ArrayList<>(), h1 = new ArrayList<>();
    private int top, color;
    private boolean drew;
    /** Carte noire posée par le joueur : choix de la couleur en attente. */
    private boolean picking;
    private final Random rnd = new Random();

    public UltimoApp() {
        super("ultimo", "Ultimo", 0xFFE8343C);
    }

    private static int col(int c) {
        return c >> 4;
    }

    private static int val(int c) {
        return c & 15;
    }

    @Override
    protected void newGame() {
        deck = new ArrayList<>();
        for (int c = 0; c < 4; c++) {
            deck.add(c * 16);
            for (int v = 1; v <= 11; v++) {
                deck.add(c * 16 + v);
                deck.add(c * 16 + v);
            }
        }
        for (int i = 0; i < 4; i++) {
            deck.add(4 * 16 + 13);
            deck.add(4 * 16 + 14);
        }
        Collections.shuffle(deck, rnd);
        h0 = new ArrayList<>();
        h1 = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            h0.add(deck.remove(deck.size() - 1));
            h1.add(deck.remove(deck.size() - 1));
        }
        // Première carte : un chiffre
        int i = 0;
        while (val(deck.get(i)) > 9) i++;
        top = deck.remove(i);
        color = col(top);
        drew = false;
        picking = false;
    }

    @Override
    protected CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("d", deck.stream().mapToInt(Integer::intValue).toArray());
        t.putIntArray("a", h0.stream().mapToInt(Integer::intValue).toArray());
        t.putIntArray("b", h1.stream().mapToInt(Integer::intValue).toArray());
        t.putInt("t", top);
        t.putInt("c", color);
        t.putBoolean("dr", drew);
        return t;
    }

    @Override
    protected void load(CompoundTag t) {
        deck = list(t.getIntArray("d"));
        h0 = list(t.getIntArray("a"));
        h1 = list(t.getIntArray("b"));
        top = t.getInt("t");
        color = t.getInt("c");
        drew = t.getBoolean("dr");
        picking = false;
    }

    private static List<Integer> list(int[] a) {
        List<Integer> l = new ArrayList<>();
        for (int v : a) l.add(v);
        return l;
    }

    private List<Integer> hand(int p) {
        return p == 0 ? h0 : h1;
    }

    private boolean ok(int c) {
        return col(c) == 4 || col(c) == color || val(c) == val(top);
    }

    private int draw() {
        if (deck.isEmpty()) {
            // Pioche vide : on remélange une pioche neuve sans les cartes en main.
            newDeckKeepingHands();
        }
        return deck.isEmpty() ? -1 : deck.remove(deck.size() - 1);
    }

    private void newDeckKeepingHands() {
        List<Integer> keep0 = h0, keep1 = h1;
        int t = top, c = color;
        newGame();
        List<Integer> all = new ArrayList<>(deck);
        all.addAll(h0);
        all.addAll(h1);
        all.add(top);
        for (int v : keep0) all.remove((Integer) v);
        for (int v : keep1) all.remove((Integer) v);
        all.remove((Integer) t);
        deck = all;
        Collections.shuffle(deck, rnd);
        h0 = keep0;
        h1 = keep1;
        top = t;
        color = c;
    }

    /** Pose la carte n° i de la main du joueur dont c'est le tour ; colorChoice pour une carte noire. */
    private void play(int i, int colorChoice) {
        List<Integer> h = hand(turn);
        int c = h.remove(i);
        top = c;
        color = col(c) == 4 ? colorChoice : col(c);
        drew = false;
        if (h.isEmpty()) {
            winner = turn;
            return;
        }
        int o = 1 - turn;
        int v = val(c);
        if (v == 10 || v == 14) {
            for (int k = 0; k < (v == 10 ? 2 : 4); k++) {
                int d = draw();
                if (d >= 0) hand(o).add(d);
            }
            return; // l'adversaire passe son tour
        }
        if (v == 11) return; // Passe
        turn = o;
    }

    private void drawOne() {
        int d = draw();
        if (d >= 0) hand(turn).add(d);
        drew = true;
        if (d < 0 || !ok(d)) pass();
    }

    private void pass() {
        drew = false;
        turn = 1 - turn;
    }

    @Override
    protected void ai() {
        List<Integer> h = hand(turn);
        int best = -1;
        for (int i = 0; i < h.size(); i++) {
            if (!ok(h.get(i))) continue;
            // Garde les cartes noires pour la fin, préfère les cartes spéciales
            int score = col(h.get(i)) == 4 ? 0 : val(h.get(i)) >= 10 ? 3 : 2;
            if (best < 0 || score > (col(h.get(best)) == 4 ? 0 : val(h.get(best)) >= 10 ? 3 : 2)) best = i;
        }
        if (best < 0) {
            int d = draw();
            if (d < 0 || !ok(d)) {
                if (d >= 0) h.add(d);
                pass();
                return;
            }
            h.add(d);
            best = h.size() - 1; // carte piochée jouable : on la pose
        }
        play(best, favorite(h));
        if (winner < 0 && turn != me) ai(); // rejoue après un +2 / Passe / +4
    }

    private int favorite(List<Integer> h) {
        int[] n = new int[4];
        for (int c : h) if (col(c) < 4) n[col(c)]++;
        int b = 0;
        for (int i = 1; i < 4; i++) if (n[i] > n[b]) b = i;
        return b;
    }

    // ------------------------------------------------------------ rendu

    private void card(GuiGraphics g, int c, int cx, int cy, int cw, int ch, boolean hidden) {
        Ui.roundRect(g, cx, cy, cw, ch, 4, 0xFFFFFFFF);
        if (hidden) {
            Ui.roundRect(g, cx + 2, cy + 2, cw - 4, ch - 4, 3, 0xFF1C1C1E);
            Ui.scaled(g, "U", cx + cw / 2f, cy + ch / 2f - 4, 1f, 0xFFE8343C, true);
            return;
        }
        int bg = col(c) == 4 ? 0xFF1C1C1E : COLORS[col(c)];
        Ui.roundRect(g, cx + 2, cy + 2, cw - 4, ch - 4, 3, bg);
        int v = val(c);
        String s = v <= 9 ? String.valueOf(v) : v == 10 ? "+2" : v == 11 ? "⊘" : v == 13 ? "★" : "+4";
        float k = Math.max(0.7f, cw / 16f);
        Ui.scaled(g, s, cx + cw / 2f, cy + ch / 2f - 4 * k, k, 0xFFFFFFFF, true);
        if (col(c) == 4) for (int i = 0; i < 4; i++)
            g.fill(cx + 3 + i * (cw - 6) / 4, cy + ch - 5, cx + 3 + (i + 1) * (cw - 6) / 4, cy + ch - 3, COLORS[i]);
    }

    @Override
    protected void board(GuiGraphics g, int bx, int by, int bw, int bh) {
        int cw = Math.max(14, Math.min(26, bw / 7)), ch = cw * 3 / 2;
        // Main adverse (dos)
        List<Integer> them = hand(1 - me), mine = hand(me);
        fan(g, them, bx, by, bw, cw, ch, true);
        // Centre : pioche et défausse
        int my = by + bh / 2 - ch / 2 - 6;
        int px = bx + bw / 2 - cw - 8;
        card(g, 0, px, my, cw, ch, true);
        Ui.scaled(g, deck.size() + "", px + cw / 2f, my + ch + 2, 0.6f, Ui.sub(), true);
        card(g, top, bx + bw / 2 + 8, my, cw, ch, false);
        Ui.circle(g, bx + bw / 2 + 8 + cw + 9, my + ch / 2, 5, COLORS[color]);
        if (myTurn() && !picking) {
            if (!drew) os.hit(px, my, cw, ch, () -> {
                if (!myTurn()) return;
                drawOne();
                played();
            });
            else {
                button(g, "Passer", bx + bw / 2 - 26, my + ch + 10, 52, 14, Ui.GRAY, () -> {
                    if (!myTurn()) return;
                    pass();
                    played();
                });
            }
        }
        // Ma main
        int hy = by + bh - ch - 2;
        if (picking) {
            Ui.centered(g, "Choisis une couleur", bx + bw / 2, hy - 18, Ui.fg());
            int s = Math.min(30, bw / 5);
            for (int i = 0; i < 4; i++) {
                int ci = i, cx = bx + bw / 2 - 2 * s - 6 + i * (s + 4);
                Ui.roundRect(g, cx, hy, s, s, 8, COLORS[i]);
                Ui.scaled(g, CNAME[i], cx + s / 2f, hy + s / 2f - 3, 0.6f, 0xFFFFFFFF, true);
                os.hit(cx, hy, s, s, () -> {
                    picking = false;
                    play(pendingCard, ci);
                    played();
                });
            }
            return;
        }
        int step = mine.size() <= 1 ? cw : Math.min(cw + 2, (bw - cw) / (mine.size() - 1));
        int total = step * (mine.size() - 1) + cw;
        int ox = bx + (bw - total) / 2;
        boolean mt = myTurn();
        for (int i = 0; i < mine.size(); i++) {
            int c = mine.get(i);
            boolean playable = mt && ok(c) && (!drew || i == mine.size() - 1);
            int cy = playable ? hy - 5 : hy;
            card(g, c, ox + i * step, cy, cw, ch, false);
            if (!playable) {
                if (mt) Ui.roundRect(g, ox + i * step, cy, cw, ch, 4, 0x60000000);
                continue;
            }
            int idx = i;
            os.hit(ox + i * step, cy, i == mine.size() - 1 ? cw : step, ch, () -> {
                if (!myTurn()) return;
                if (col(mine.get(idx)) == 4) {
                    pendingCard = idx;
                    picking = true;
                    return;
                }
                play(idx, 0);
                played();
            });
        }
    }

    private int pendingCard;

    private void fan(GuiGraphics g, List<Integer> h, int bx, int by, int bw, int cw, int ch, boolean hidden) {
        int n = h.size();
        int step = n <= 1 ? cw : Math.min(cw / 2, (bw - cw) / (n - 1));
        int total = step * (n - 1) + cw;
        int ox = bx + (bw - total) / 2;
        for (int i = 0; i < n; i++) card(g, h.get(i), ox + i * step, by, cw, ch * 2 / 3, hidden);
        Ui.scaled(g, n + (n > 1 ? " cartes" : " carte") + (n == 1 ? " — Ultimo !" : ""), bx + bw / 2f, by + ch * 2 / 3 + 3, 0.65f,
                n == 1 ? Ui.RED : Ui.sub(), true);
    }
}
