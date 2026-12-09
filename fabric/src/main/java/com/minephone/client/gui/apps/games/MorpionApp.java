package com.minephone.client.gui.apps.games;

import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Croix & Ronds : trois symboles alignés sur une grille 3 × 3. */
public class MorpionApp extends GameApp {
    private static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};
    private int[] g = new int[9];
    private final Random rnd = new Random();

    public MorpionApp() {
        super("croixronds", "Croix & Ronds", 0xFF5E5CE6);
    }

    @Override
    protected void newGame() {
        g = new int[9];
    }

    @Override
    protected CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("g", g);
        return t;
    }

    @Override
    protected void load(CompoundTag t) {
        int[] a = t.getIntArray("g");
        if (a.length == 9) g = a;
    }

    private static int line(int[] b) {
        for (int[] l : LINES) if (b[l[0]] != 0 && b[l[0]] == b[l[1]] && b[l[1]] == b[l[2]]) return b[l[0]];
        return 0;
    }

    private void play(int i) {
        if (g[i] != 0) return;
        g[i] = turn + 1;
        int l = line(g);
        if (l != 0) winner = l - 1;
        else {
            boolean full = true;
            for (int v : g) if (v == 0) full = false;
            if (full) winner = 2;
        }
        turn = 1 - turn;
    }

    @Override
    protected void ai() {
        int p = turn + 1, o = 2 - turn;
        for (int who : new int[]{p, o})
            for (int i = 0; i < 9; i++) {
                if (g[i] != 0) continue;
                int[] b = g.clone();
                b[i] = who;
                if (line(b) == who) {
                    play(i);
                    return;
                }
            }
        // Un peu d'erreur pour rester battable
        if (g[4] == 0 && rnd.nextInt(4) > 0) {
            play(4);
            return;
        }
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < 9; i++) if (g[i] == 0) free.add(i);
        if (!free.isEmpty()) play(free.get(rnd.nextInt(free.size())));
    }

    @Override
    protected void board(GuiGraphics gr, int bx, int by, int bw, int bh) {
        int cell = Math.min(bw, bh) / 3 - 2;
        int ox = bx + (bw - cell * 3) / 2, oy = by + (bh - cell * 3) / 2;
        for (int i = 0; i < 9; i++) {
            int cx = ox + (i % 3) * cell, cy = oy + (i / 3) * cell;
            Ui.roundRect(gr, cx + 2, cy + 2, cell - 4, cell - 4, 8, Ui.card());
            if (g[i] == 1) Ui.scaled(gr, "✕", cx + cell / 2f, cy + cell / 2f - cell * 0.22f, cell / 18f, 0xFFFF375F, true);
            else if (g[i] == 2) {
                Ui.circle(gr, cx + cell / 2, cy + cell / 2, cell / 3, 0xFF0A84FF);
                Ui.circle(gr, cx + cell / 2, cy + cell / 2, cell / 3 - Math.max(2, cell / 12), Ui.card());
            }
            int idx = i;
            if (myTurn() && g[i] == 0) os.hit(cx, cy, cell, cell, () -> {
                if (!myTurn()) return;
                play(idx);
                played();
            });
        }
    }
}
