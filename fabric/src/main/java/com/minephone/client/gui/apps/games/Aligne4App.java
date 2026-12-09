package com.minephone.client.gui.apps.games;

import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.Random;

/** Aligne 4 : fais tomber tes jetons, aligne-en quatre (ligne, colonne ou diagonale). */
public class Aligne4App extends GameApp {
    private static final int C = 7, R = 6;
    private static final int[] COL = {0, 0xFFFF3B30, 0xFFFFCC00};
    private int[] g = new int[C * R];
    private int last = -1;
    private final Random rnd = new Random();

    public Aligne4App() {
        super("aligne4", "Aligne 4", 0xFFFF3B30);
    }

    @Override
    protected void newGame() {
        g = new int[C * R];
        last = -1;
    }

    @Override
    protected CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("g", g);
        t.putInt("l", last);
        return t;
    }

    @Override
    protected void load(CompoundTag t) {
        int[] a = t.getIntArray("g");
        if (a.length == C * R) g = a;
        last = t.getInt("l");
    }

    /** Ligne où tombe un jeton dans la colonne, -1 si pleine. */
    private static int drop(int[] b, int c) {
        for (int r = R - 1; r >= 0; r--) if (b[r * C + c] == 0) return r;
        return -1;
    }

    static boolean wins(int[] b, int p) {
        int[][] d = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        for (int r = 0; r < R; r++)
            for (int c = 0; c < C; c++)
                for (int[] v : d) {
                    int k = 0;
                    while (k < 4) {
                        int rr = r + v[1] * k, cc = c + v[0] * k;
                        if (rr < 0 || rr >= R || cc < 0 || cc >= C || b[rr * C + cc] != p) break;
                        k++;
                    }
                    if (k == 4) return true;
                }
        return false;
    }

    private void play(int c) {
        int r = drop(g, c);
        if (r < 0) return;
        g[r * C + c] = turn + 1;
        last = r * C + c;
        if (wins(g, turn + 1)) winner = turn;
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
        // Gagner, sinon bloquer, sinon éviter d'offrir la victoire, centre de préférence.
        for (int who : new int[]{p, o})
            for (int c = 0; c < C; c++) {
                int r = drop(g, c);
                if (r < 0) continue;
                int[] b = g.clone();
                b[r * C + c] = who;
                if (wins(b, who)) {
                    play(c);
                    return;
                }
            }
        int best = -1;
        double bs = -1e9;
        for (int c = 0; c < C; c++) {
            int r = drop(g, c);
            if (r < 0) continue;
            int[] b = g.clone();
            b[r * C + c] = p;
            double s = -Math.abs(3 - c) + rnd.nextDouble() * 1.5;
            int r2 = drop(b, c);
            if (r2 >= 0) {
                b[r2 * C + c] = o;
                if (wins(b, o)) s -= 50;
            }
            if (s > bs) {
                bs = s;
                best = c;
            }
        }
        if (best >= 0) play(best);
    }

    @Override
    protected void board(GuiGraphics gr, int bx, int by, int bw, int bh) {
        int cell = Math.min(bw / C, bh / R);
        int ox = bx + (bw - cell * C) / 2, oy = by + (bh - cell * R) / 2;
        Ui.roundRect(gr, ox - 3, oy - 3, cell * C + 6, cell * R + 6, 8, 0xFF1E4FD8);
        for (int r = 0; r < R; r++)
            for (int c = 0; c < C; c++) {
                int v = g[r * C + c];
                int cx = ox + c * cell + cell / 2, cy = oy + r * cell + cell / 2;
                Ui.circle(gr, cx, cy, cell / 2 - 2, v == 0 ? 0xFF0E2B7A : COL[v]);
                if (r * C + c == last) Ui.circle(gr, cx, cy, Math.max(1, cell / 8), 0x80FFFFFF);
            }
        if (!myTurn()) return;
        for (int c = 0; c < C; c++) {
            int col = c;
            if (drop(g, c) >= 0) os.hit(ox + c * cell, oy - 3, cell, cell * R + 6, () -> {
                if (!myTurn()) return;
                play(col);
                played();
            });
        }
    }
}
