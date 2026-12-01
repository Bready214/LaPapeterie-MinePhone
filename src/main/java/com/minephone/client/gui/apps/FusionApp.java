package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/** Fusion : glisse les tuiles (flèches / ZQSD / glisser la souris), fusionne les nombres identiques. */
public class FusionApp extends App {
    private int[][] grid = new int[4][4];
    private int score;
    private boolean over;
    private final Random rnd = new Random();
    private double dragX, dragY;
    private boolean dragging;

    public FusionApp() {
        reset();
    }

    private void reset() {
        grid = new int[4][4];
        score = 0;
        over = false;
        spawn();
        spawn();
    }

    private void spawn() {
        int free = 0;
        for (int[] r : grid) for (int v : r) if (v == 0) free++;
        if (free == 0) return;
        int k = rnd.nextInt(free);
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++)
                if (grid[i][j] == 0 && k-- == 0) grid[i][j] = rnd.nextInt(10) == 0 ? 4 : 2;
    }

    /** dir : 0 gauche, 1 droite, 2 haut, 3 bas */
    private void move(int dir) {
        if (over) return;
        boolean moved = false;
        for (int line = 0; line < 4; line++) {
            int[] out = new int[4];
            int n = 0, last = 0;
            for (int i = 0; i < 4; i++) {
                int v = get(dir, line, i);
                if (v == 0) continue;
                if (last == v) {
                    out[n - 1] = v * 2;
                    score += v * 2;
                    last = 0;
                } else {
                    out[n++] = v;
                    last = v;
                }
            }
            for (int i = 0; i < 4; i++) {
                if (get(dir, line, i) != out[i]) moved = true;
                set(dir, line, i, out[i]);
            }
        }
        if (moved) spawn();
        if (!canMove()) {
            over = true;
            if (score > ClientPhone.setting("hs_fusion", 0)) {
                ClientPhone.settings().putInt("hs_fusion", score);
                ClientPhone.saveSettings();
            }
        }
    }

    private int get(int dir, int line, int i) {
        return switch (dir) {
            case 0 -> grid[line][i];
            case 1 -> grid[line][3 - i];
            case 2 -> grid[i][line];
            default -> grid[3 - i][line];
        };
    }

    private void set(int dir, int line, int i, int v) {
        switch (dir) {
            case 0 -> grid[line][i] = v;
            case 1 -> grid[line][3 - i] = v;
            case 2 -> grid[i][line] = v;
            default -> grid[3 - i][line] = v;
        }
    }

    private boolean canMove() {
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                if (grid[i][j] == 0) return true;
                if (j < 3 && grid[i][j] == grid[i][j + 1]) return true;
                if (i < 3 && grid[i][j] == grid[i + 1][j]) return true;
            }
        return false;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_Q -> move(0);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> move(1);
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_Z -> move(2);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> move(3);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean drag(double mx, double my, double ddx, double ddy) {
        if (!dragging) {
            dragging = true;
            dragX = mx - ddx;
            dragY = my - ddy;
        }
        return true;
    }

    @Override
    public void release(double mx, double my) {
        if (!dragging) return;
        dragging = false;
        double ddx = mx - dragX, ddy = my - dragY;
        if (Math.max(Math.abs(ddx), Math.abs(ddy)) < 10) return;
        if (Math.abs(ddx) > Math.abs(ddy)) move(ddx < 0 ? 0 : 1);
        else move(ddy < 0 ? 2 : 3);
    }

    private static int color(int v) {
        return switch (v) {
            case 0 -> 0xFFCDC1B4;
            case 2 -> 0xFFEEE4DA;
            case 4 -> 0xFFEDE0C8;
            case 8 -> 0xFFF2B179;
            case 16 -> 0xFFF59563;
            case 32 -> 0xFFF67C5F;
            case 64 -> 0xFFF65E3B;
            case 128 -> 0xFFEDCF72;
            case 256 -> 0xFFEDCC61;
            case 512 -> 0xFFEDC850;
            case 1024 -> 0xFFEDC53F;
            default -> 0xFFEDC22E;
        };
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, 0xFFFAF8EF);
        Ui.scaled(g, "Fusion", x + 8, y + TOP + 6, 1.6f, 0xFF776E65, false);
        Ui.roundRect(g, x + w - 64, y + TOP + 4, 56, 22, 4, 0xFFBBADA0);
        Ui.scaled(g, "SCORE", x + w - 36, y + TOP + 6, 0.6f, 0xFFEEE4DA, true);
        Ui.centered(g, String.valueOf(score), x + w - 36, y + TOP + 14, 0xFFFFFFFF);
        g.drawString(font, "Record : " + ClientPhone.setting("hs_fusion", 0), x + 8, y + TOP + 26, 0xFF776E65, false);
        int size = w - 16, gx = x + 8, gy = y + TOP + 40;
        Ui.roundRect(g, gx, gy, size, size, 6, 0xFFBBADA0);
        int gap = 4, cell = (size - gap * 5) / 4;
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                int cx = gx + gap + j * (cell + gap), cy = gy + gap + i * (cell + gap);
                int v = grid[i][j];
                Ui.roundRect(g, cx, cy, cell, cell, 4, color(v));
                if (v > 0) {
                    String s = String.valueOf(v);
                    float sc = s.length() <= 2 ? 1.6f : s.length() == 3 ? 1.2f : 0.9f;
                    Ui.scaled(g, s, cx + cell / 2f, cy + cell / 2f - 4 * sc, sc, v <= 4 ? 0xFF776E65 : 0xFFFFFFFF, true);
                }
            }
        g.drawString(font, "Flèches ou glisser", x + 8, gy + size + 6, 0xFF9B8F84, false);
        Ui.roundRect(g, x + w / 2 - 44, gy + size + 20, 88, 16, 4, 0xFF8F7A66);
        Ui.centered(g, "Nouvelle partie", x + w / 2, gy + size + 24, 0xFFFFFFFF);
        os.hit(x + w / 2 - 44, gy + size + 20, 88, 16, this::reset);
        if (over) {
            g.fill(gx, gy, gx + size, gy + size, 0xA0EEE4DA);
            Ui.scaled(g, "Partie terminée", gx + size / 2f, gy + size / 2f - 6, 1.2f, 0xFF776E65, true);
        }
    }
}
