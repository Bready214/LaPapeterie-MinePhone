package com.minephone.client.gui;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.apps.CallView;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** L'iPhone ouvert : cadre, écran verrouillé, code PIN, écran d'accueil et applications. */
public class PhoneScreen extends Screen {
    private record Hit(int x, int y, int w, int h, Runnable r) {}
    private record DragHit(int x, int y, int w, int h, BiConsumer<Double, Double> r) {}

    public static final List<String> DOCK = List.of("phone", "internet", "messages", "camera");

    private final List<Hit> hits = new ArrayList<>();
    /** Zones de clic droit (menu contextuel) et menu ouvert. */
    private final List<Hit> rhits = new ArrayList<>();
    public record MenuItem(String label, Runnable r) {}
    private List<MenuItem> menu;
    private int menuX, menuY, lastMx, lastMy;
    private final List<DragHit> dragHits = new ArrayList<>();
    private final List<int[]> clips = new ArrayList<>();
    private DragHit dragging;

    public int px, py, pw, ph, sx, sy, sw, sh;
    private String mode = "lock";
    private App app;
    private CallView callView;
    private boolean callHidden, editing;
    public TextField focused;
    /** Champ pour lequel le clavier d'émojis est ouvert (ou null). */
    public TextField emojiFor;
    private static final String[] EMOJIS = {
            "😀", "😂", "🤣", "😊", "😍", "😘", "😎", "🤔", "😅", "🙄", "😢", "😭", "😡", "😱", "🥰", "😴",
            "👍", "👎", "👏", "🙏", "💪", "👋", "✌", "👀", "❤", "💔", "🔥", "💯", "🎉", "✨", "⭐", "💀",
            "😇", "🤩", "😏", "😬", "🤯", "🥳", "😋", "🤗", "🍕", "🍔", "🍺", "☕", "🎵", "⚽", "🚗", "💸",
            "☀", "☁", "☂", "❄", "⚡", "🌙", "🌹", "🍀", "🐶", "🐱", "✔", "❌", "❓", "❗", "☎", "✉"};
    private String pendingApp, pendingArg = "";
    /** Téléphone tourné en paysage (vidéos et photos uniquement). */
    public static boolean landscape;
    private final TextField pin = new TextField("").digits(8);
    private String pinMsg = "";
    private String pukValue;
    private int ticks, bez = 5;

    public PhoneScreen() {
        super(Component.literal("iPhone"));
    }

    public static PhoneScreen openApp(String id, String arg) {
        PhoneScreen s = new PhoneScreen();
        s.pendingApp = id;
        s.pendingArg = arg == null ? "" : arg;
        s.mode = locked() ? "lock" : "home";
        return s;
    }

    /** Échelle virtuelle : si l'interface de Minecraft est trop grande, le téléphone est dessiné plus petit. */
    private float k = 1;
    /** Échelle virtuelle du téléphone affiché (pour les ciseaux des fenêtres intégrées). */
    public static float SCALE = 1;

    @Override
    public void render(GuiGraphics base, int mx, int my, float pt) {
        FitGraphics g = FitGraphics.of(base);
        g.pose().pushPose();
        if (k != 1) g.pose().scale(k, k, 1);
        SCALE = k;
        render0(g, (int) (mx / k), (int) (my / k), pt);
        g.pose().popPose();
        g.flush();
        com.minephone.client.HeldPhoneScreen.captureUi(sx * k, sy * k, sw * k, sh * k);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        return mouseClicked0(mx / k, my / k, b);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        return mouseDragged0(mx / k, my / k, b, dx / k, dy / k);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        return mouseReleased0(mx / k, my / k, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        return mouseScrolled0(mx / k, my / k, d);
    }

    @Override
    protected void init() {
        this.font = com.minephone.client.Hd.font();
        if (minecraft != null && !false) {
            int rw = minecraft.getWindow().getGuiScaledWidth(), rh = minecraft.getWindow().getGuiScaledHeight();
            k = 1; // la taille d'interface est adaptée par GuiFit (texte net)
            if (k > 0.999f) k = 1;
            width = Math.round(rw / k);
            height = Math.round(rh / k);
        }
        float zoom = ClientPhone.flag("zoom") ? 1.25f : 1f;
        ph = Math.min(height - 12, (int) (330 * zoom));
        pw = (int) (ph * 0.49f);
        if (pw > width - 10) {
            pw = width - 10;
            ph = (int) (pw / 0.49f);
        }
        if (landscape && app != null && app.landscapeOk()) {
            int lng = Math.min(width - 12, Math.min((int) ((height - 12) / 0.49f), (int) (ph * 1.5f)));
            pw = lng;
            ph = (int) (lng * 0.49f);
        } else landscape = false;
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int bez = Math.max(5, pw / 26);
        this.bez = bez;
        sx = px + bez;
        sy = py + bez;
        sw = pw - bez * 2;
        sh = ph - bez * 2;
        if (pendingApp != null && !locked()) {
            String id = pendingApp;
            pendingApp = null;
            launch(id, pendingArg);
        } else if (app != null) {
            app.attach(this, sx, sy, sw, sh);
        }
        if (callView == null) callView = new CallView();
        callView.attach(this, sx, sy, sw, sh);
    }

    /** Nouvel état reçu du serveur (SIM insérée/retirée, verrouillage…). */
    public void refresh() {
        if (locked() && !mode.equals("lock") && !mode.equals("code")) {
            if (app != null) app.close();
            app = null;
            mode = "lock";
            return;
        }
        if (ClientPhone.hasSim() && !ClientPhone.unlocked && !ClientPhone.dead && !mode.equals("lock")) {
            mode = ClientPhone.blocked ? "puk" : "pin";
            pin.value = "";
        }
    }

    public void onCall() {
        if (ClientPhone.callState.isEmpty()) callHidden = false;
        else if (ClientPhone.callState.equals("in")) callHidden = false;
    }

    /** Téléphone protégé par un code et pas encore déverrouillé ? */
    public static boolean locked() {
        return ClientPhone.hasLock && !ClientPhone.deviceOk;
    }

    public void onDeviceUnlock(String res, int left, int secs) {
        pin.value = "";
        switch (res) {
            case "ok" -> {
                ClientPhone.deviceOk = true;
                pinMsg = "";
                mode = "lock";
                unlockFlow();
                if (pendingApp != null && mode.equals("home")) {
                    String id = pendingApp;
                    pendingApp = null;
                    launch(id, pendingArg);
                }
            }
            case "bad" -> pinMsg = "Code incorrect. " + left + " essai" + (left > 1 ? "s" : "") + " restant" + (left > 1 ? "s" : "");
            case "wait" -> pinMsg = "iPhone désactivé. Réessaie dans " + secs + " s";
            default -> {}
        }
    }

    public void onUnlock(String res, int left) {
        switch (res) {
            case "ok" -> {
                mode = "home";
                pinMsg = "";
                ClientPhone.send("sync");
                if (pendingApp != null) {
                    String id = pendingApp;
                    pendingApp = null;
                    launch(id, pendingArg);
                }
            }
            case "bad" -> {
                pinMsg = "Code PIN incorrect. " + left + " essai" + (left > 1 ? "s" : "") + " restant" + (left > 1 ? "s" : "");
                pin.value = "";
            }
            case "blocked" -> {
                mode = "puk";
                pukValue = null;
                pinMsg = "SIM bloquée. Saisis le code PUK.";
                pin.value = "";
            }
            case "badpuk" -> {
                pinMsg = "Code PUK incorrect";
                pukValue = null;
                pin.value = "";
            }
            default -> {}
        }
    }

    public void launch(String id, String arg) {
        if (com.minephone.client.gui.apps.StoreApp.DOWNLOADS.containsKey(id)) return; // pas encore installée
        if (app != null) app.close();
        focused = null;
        App a = Apps.create(id);
        if (a == null) return;
        app = a;
        app.attach(this, sx, sy, sw, sh);
        app.open(arg == null ? "" : arg);
        mode = "app";
    }

    public void home() {
        if (app != null) app.close();
        app = null;
        focused = null;
        editing = false;
        mode = "home";
    }

    public void hideCall() {
        callHidden = true;
    }

    // ---------- Zones cliquables ----------

    /** Zone qui réagit au clic droit (ouvre en général un menu avec {@link #openMenu}). */
    public void rhit(int x, int y, int w, int h, Runnable r) {
        int[] c = clips.isEmpty() ? null : clips.get(clips.size() - 1);
        if (c != null) {
            int x0 = Math.max(x, c[0]), y0 = Math.max(y, c[1]), x1 = Math.min(x + w, c[2]), y1 = Math.min(y + h, c[3]);
            if (x1 <= x0 || y1 <= y0) return;
            x = x0;
            y = y0;
            w = x1 - x0;
            h = y1 - y0;
        }
        rhits.add(new Hit(x, y, w, h, r));
    }

    /** Menu contextuel à l'endroit du dernier clic. */
    public void openMenu(MenuItem... items) {
        menu = List.of(items);
        menuX = lastMx;
        menuY = lastMy;
    }

    private void renderMenu(GuiGraphics g) {
        if (menu == null) return;
        int mw = 0;
        for (MenuItem m : menu) mw = Math.max(mw, font.width(m.label()));
        mw += 16;
        int mh = menu.size() * 16 + 4;
        int x0 = Math.min(menuX, sx + sw - mw - 2), y0 = Math.min(menuY, sy + sh - mh - 2);
        Ui.roundRect(g, x0 - 1, y0 - 1, mw + 2, mh + 2, 7, 0x40000000);
        Ui.roundRect(g, x0, y0, mw, mh, 6, Ui.dark() ? 0xF02C2C2E : 0xF8FFFFFF);
        for (int i = 0; i < menu.size(); i++) {
            MenuItem m = menu.get(i);
            int iy = y0 + 2 + i * 16;
            if (i > 0) g.fill(x0 + 4, iy, x0 + mw - 4, iy + 1, Ui.sep());
            g.drawString(font, m.label(), x0 + 8, iy + 4, Ui.fg(), false);
            hit(x0, iy, mw, 16, () -> {
                menu = null;
                m.r().run();
            });
        }
    }

    public void hit(int x, int y, int w, int h, Runnable r) {
        int[] c = clips.isEmpty() ? null : clips.get(clips.size() - 1);
        if (c != null) {
            int x0 = Math.max(x, c[0]), y0 = Math.max(y, c[1]), x1 = Math.min(x + w, c[2]), y1 = Math.min(y + h, c[3]);
            if (x1 <= x0 || y1 <= y0) return;
            x = x0;
            y = y0;
            w = x1 - x0;
            h = y1 - y0;
        }
        hits.add(new Hit(x, y, w, h, r));
    }

    public void dragHit(int x, int y, int w, int h, BiConsumer<Double, Double> r) {
        dragHits.add(new DragHit(x, y, w, h, r));
    }

    public void pushClip(GuiGraphics g, int x0, int y0, int x1, int y1) {
        clips.add(new int[]{x0, y0, x1, y1});
        g.enableScissor((int) (x0 * k), (int) (y0 * k), (int) Math.ceil(x1 * k), (int) Math.ceil(y1 * k));
    }

    public void popClip(GuiGraphics g) {
        clips.remove(clips.size() - 1);
        g.disableScissor();
    }

    /** Clavier d'émojis : au-dessus du champ s'il est en bas de l'écran, sinon en dessous. */
    private void renderEmojis(GuiGraphics g) {
        if (emojiFor == null) return;
        if (focused != emojiFor) {
            emojiFor = null;
            return;
        }
        TextField f = emojiFor;
        int cols = 8, cell = Math.max(14, (sw - 8) / cols), rows = (EMOJIS.length + cols - 1) / cols;
        int pw0 = cols * cell + 6, ph0 = rows * cell + 6;
        int px0 = sx + (sw - pw0) / 2;
        int py0 = f.ry > sy + sh / 2 ? f.ry - ph0 - 2 : f.ry + f.rh + 2;
        py0 = Math.max(sy + App.TOP, Math.min(py0, sy + sh - ph0 - 8));
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        Ui.roundRect(g, px0, py0, pw0, ph0, 8, Ui.dark() ? 0xF02C2C2E : 0xF0F2F2F7);
        hit(px0, py0, pw0, ph0, () -> focused = f); // un clic entre deux émojis ne ferme pas le clavier
        for (int i = 0; i < EMOJIS.length; i++) {
            int cx = px0 + 3 + (i % cols) * cell, cy = py0 + 3 + (i / cols) * cell;
            String e = EMOJIS[i];
            Ui.centered(g, e, cx + cell / 2, cy + (cell - 8) / 2, Ui.fg());
            hit(cx, cy, cell, cell, () -> {
                focused = f;
                f.insert(e);
            });
        }
        g.pose().popPose();
    }

    // ---------- Rendu ----------

    private void render0(GuiGraphics g, int mx, int my, float pt) {
        hits.clear();
        rhits.clear();
        dragHits.clear();
        clips.clear();
        g.fill(0, 0, width, height, 0x80000000);
        int color = ClientPhone.phoneColor() | 0xFF000000;
        // Le coin de l'écran doit rester dans le cadre arrondi : rayon limité par la bordure.
        int rad = (int) (bez * 3.3f);
        // Boutons latéraux
        drawSideButtons(g, color);
        // Cadre en titane et bordure noire
        for (int i = 6; i > 0; i--) Ui.roundRect(g, px - i, py - i + 4, pw + 2 * i, ph + 2 * i, rad + i, 0x0C000000); // ombre douce
        Ui.roundRectV(g, px, py, pw, ph, rad, Ui.shade(color, 1.35f), Ui.shade(color, 0.8f));
        Ui.roundRectV(g, px + 1, py + 1, pw - 2, ph - 2, rad - 1, Ui.shade(color, 1.1f), Ui.shade(color, 0.7f)); // chanfrein
        Ui.roundRect(g, px + 2, py + 2, pw - 4, ph - 4, rad - 2, 0xFF050505);

        boolean wantLand = landscape && "app".equals(mode) && app != null && app.landscapeOk();
        if (landscape != wantLand || (landscape && pw < ph)) {
            landscape = wantLand;
            init();
            return;
        }
        pushClip(g, sx, sy, sx + sw, sy + sh);
        boolean lightStatus = true;
        switch (mode) {
            case "lock" -> renderLock(g);
            case "pin", "puk", "code" -> renderPin(g);
            case "home" -> renderHome(g);
            default -> {
                if (app != null) {
                    g.fill(sx, sy, sx + sw, sy + sh, Ui.bg());
                    float[] ob = g instanceof FitGraphics fg ? fg.bounds(sx, sx + sw) : null;
                    app.render(g, mx, my, pt);
                    if (ob != null) ((FitGraphics) g).restore(ob);
                    lightStatus = app.lightStatus();
                    renderEmojis(g);
                }
            }
        }
        boolean showCall = !ClientPhone.callState.isEmpty() && !callHidden && !mode.equals("lock");
        if (!ClientPhone.callState.isEmpty() && !callHidden && mode.equals("lock")) showCall = true;
        if (showCall) {
            hits.clear();
            dragHits.clear();
            callView.render(g, mx, my, pt);
            lightStatus = true;
        }
        if (showCall) menu = null;
        else renderMenu(g);
        // Téléphone neuf : première configuration (installation de MineOS, thème, compte…)
        if (!showCall && !mode.equals("lock") && !mode.equals("pin") && !mode.equals("puk") && !mode.equals("code") && Setup.pending()) {
            hits.clear();
            dragHits.clear();
            menu = null;
            Setup.render(this, g, sx, sy, sw, sh);
            lightStatus = Ui.dark();
        }
        // Nouvelle version du mod : mise à jour de MineOS obligatoire (une fois par version)
        if (!showCall && !mode.equals("lock") && !mode.equals("pin") && !mode.equals("puk") && !mode.equals("code") && OsUpdate.pending()) {
            hits.clear();
            dragHits.clear();
            menu = null;
            OsUpdate.render(this, g, sx, sy, sw, sh);
            lightStatus = Ui.dark();
        }
        renderStatus(g, lightStatus);
        // Barre d'accueil
        if (!mode.equals("lock") && !mode.equals("pin") && !mode.equals("puk") && !mode.equals("code")) {
            int hw = sw / 3;
            g.fill(sx + (sw - hw) / 2, sy + sh - 5, sx + (sw + hw) / 2, sy + sh - 3, lightStatus ? 0xFFFFFFFF : 0xFF000000);
            hit(sx + (sw - hw) / 2 - 6, sy + sh - 10, hw + 12, 10, this::home);
        }
        renderVolumeHud(g);
        int bright = ClientPhone.setting("bright", 100);
        if (bright < 100) g.fill(sx, sy, sx + sw, sy + sh, ((int) ((100 - bright) * 1.9f)) << 24);
        popClip(g);
        Ui.cornerMask(g, sx, sy, sw, sh, rad - bez, 0xFF050505);
        sideButtonHits();
    }

    // ---------- Boutons physiques ----------

    private final long[] pressedAt = new long[5];
    private long hudAt;
    private String hudKind = "";

    /** Les boutons s'enfoncent un instant quand on clique dessus. */
    private int press(int i) {
        return System.currentTimeMillis() - pressedAt[i] < 150 ? 1 : 0;
    }

    private void drawSideButtons(GuiGraphics g, int color) {
        int c = Ui.shade(color, 0.8f);
        g.fill(px - 2 + press(0), py + ph / 6, px, py + ph / 6 + 8, Ui.shade(color, 0.7f));      // bouton Action / silencieux
        g.fill(px - 2 + press(1), py + ph / 4, px, py + ph / 4 + 18, c);                       // volume +
        g.fill(px - 2 + press(2), py + ph / 4 + 22, px, py + ph / 4 + 40, c);                  // volume -
        g.fill(px + pw, py + ph / 4, px + pw + 2 - press(3), py + ph / 4 + 26, c);             // bouton latéral
        g.fill(px + pw, py + ph * 3 / 5, px + pw + 2 - press(4), py + ph * 3 / 5 + 14, Ui.shade(color, 0.7f)); // commande photo
    }

    private void sideButtonHits() {
        hit(px - 7, py + ph / 6 - 2, 8, 12, () -> sideButton(0));
        hit(px - 7, py + ph / 4 - 1, 8, 20, () -> sideButton(1));
        hit(px - 7, py + ph / 4 + 21, 8, 20, () -> sideButton(2));
        hit(px + pw - 1, py + ph / 4 - 1, 8, 28, () -> sideButton(3));
        hit(px + pw - 1, py + ph * 3 / 5 - 1, 8, 16, () -> sideButton(4));
    }

    /** Le volume réglé par les boutons : appel en cours, sinon médias (musique, vidéos). */
    private static String volumeKey() {
        return ClientPhone.callState.equals("active") ? "callVol" : "mediaVol";
    }

    private void sideButton(int i) {
        pressedAt[i] = System.currentTimeMillis();
        var sm = minecraft.getSoundManager();
        switch (i) {
            case 0 -> {
                boolean silent = !ClientPhone.flag("silent");
                ClientPhone.settings().putBoolean("silent", silent);
                ClientPhone.saveSettings();
                hudKind = silent ? "silent" : "ring";
                hudAt = System.currentTimeMillis();
                sm.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), silent ? 0.7f : 1.3f, 0.5f));
            }
            case 1, 2 -> {
                String k = volumeKey();
                int v = ClientPhone.setting(k, 80);
                v = Math.max(0, Math.min(100, v + (i == 1 ? 6 : -6)));
                ClientPhone.settings().putInt(k, v);
                ClientPhone.saveSettings();
                com.minephone.client.BackgroundMedia.applyVolumeAll();
                hudKind = "volume";
                hudAt = System.currentTimeMillis();
                if (!ClientPhone.flag("silent"))
                    sm.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6f, 0.25f * v / 100f));
            }
            case 3 -> {
                // Bouton latéral : verrouille l'écran.
                if (app != null) app.close();
                app = null;
                focused = null;
                mode = "lock";
                if (ClientPhone.hasLock) {
                    ClientPhone.deviceOk = false;
                    ClientPhone.send("lock_now");
                }
                sm.play(SimpleSoundInstance.forUI(SoundEvents.WOODEN_BUTTON_CLICK_OFF, 1.5f, 0.4f));
            }
            default -> {
                // Commande de l'appareil photo
                if (locked()) mode = "lock";
                else launch("camera", "");
            }
        }
    }

    /** Barre de volume façon iOS sur le bord gauche de l'écran. */
    private void renderVolumeHud(GuiGraphics g) {
        long age = System.currentTimeMillis() - hudAt;
        if (hudAt == 0 || age > 1600) return;
        int alpha = age > 1300 ? (int) (255 * (1600 - age) / 300f) : 255;
        int a = Math.max(0, Math.min(255, alpha)) << 24;
        if (hudKind.equals("volume")) {
            int v = ClientPhone.setting(volumeKey(), 80);
            int bw = 10, bh = sh / 4, bx = sx + 4, by = sy + sh / 4 - 8;
            Ui.roundRect(g, bx, by, bw, bh, 5, a | 0x505055);
            int fh = bh * v / 100;
            if (fh > 0) Ui.roundRect(g, bx, by + bh - fh, bw, fh, Math.min(5, fh / 2), a | 0xFFFFFF);
            String icon = v == 0 ? "✕" : "♪";
            g.drawString(font, icon, bx + bw / 2 - font.width(icon) / 2, by + bh + 3, a | 0xFFFFFF, true);
            String label = ClientPhone.callState.equals("active") ? "Appel" : "Médias";
            Ui.scaled(g, label, bx + bw / 2f, by - 8, 0.6f, a | 0xFFFFFF, true);
        } else {
            boolean silent = hudKind.equals("silent");
            String s = silent ? "Mode silencieux" : "Sonnerie";
            int tw = font.width(s) + 26, tx = sx + (sw - tw) / 2, ty = sy + 18;
            Ui.roundRect(g, tx, ty, tw, 16, 8, a | 0x1C1C1E);
            g.drawString(font, silent ? "⊘" : "♫", tx + 7, ty + 4, a | (silent ? 0xFF3B30 : 0xFFFFFF), false);
            g.drawString(font, s, tx + 19, ty + 4, a | 0xFFFFFF, false);
        }
    }

    private void renderStatus(GuiGraphics g, boolean light) {
        int c = light ? 0xFFFFFFFF : 0xFF000000;
        String time = Ui.gameTime();
        int ty = sy + 5;
        // Dynamic Island
        int iw = sw * 30 / 100;
        Ui.roundRect(g, sx + (sw - iw) / 2, sy + 3, iw, 10, 5, 0xFF000000);
        if (!ClientPhone.callState.isEmpty() && callHidden) {
            Ui.roundRect(g, sx + 6, sy + 3, font.width(time) + 8, 10, 5, Ui.GREEN);
            g.drawString(font, time, sx + 10, ty + 1, 0xFFFFFFFF, false);
            hit(sx + 4, sy + 2, font.width(time) + 12, 12, () -> callHidden = false);
        } else {
            g.drawString(font, "§l" + time, sx + 12, ty + 1, c, false);
        }
        int rx = sx + sw - 10;
        // Batterie
        g.fill(rx - 14, ty + 1, rx, ty + 8, c & 0x80FFFFFF);
        g.fill(rx - 13, ty + 2, rx - 3, ty + 7, c);
        g.fill(rx, ty + 3, rx + 1, ty + 6, c & 0x80FFFFFF);
        rx -= 18;
        boolean wifi = ClientPhone.wifiConnected();
        boolean cell = ClientPhone.hasSim() && ClientPhone.unlocked && !ClientPhone.flag("airplane");
        if (wifi) {
            Ui.wifiIcon(g, rx - 10, ty + 1, c);
            rx -= 13;
        } else if (cell) {
            g.drawString(font, "5G", rx - 10, ty + 1, c, false);
            rx -= 13;
        }
        if (ClientPhone.flag("airplane")) {
            g.drawString(font, "✈", rx - 8, ty + 1, c, false);
        } else if (cell) {
            for (int i = 0; i < 4; i++) g.fill(rx - 14 + i * 4, ty + 7 - i * 2, rx - 11 + i * 4, ty + 8, c);
        } else if (wifi) {
            // Pas de réseau mobile : barres vides
            for (int i = 0; i < 4; i++) g.fill(rx - 14 + i * 4, ty + 7 - i * 2, rx - 11 + i * 4, ty + 8, c & 0x50FFFFFF);
        } else {
            String s = !ClientPhone.hasSim() ? "Pas de SIM" : "SIM bloquée";
            // jamais sous l'encoche : réduit si la place manque
            int room = rx - (sx + sw * 2 / 3);
            float k = Math.min(1f, room / (float) Math.max(1, font.width(s)));
            Ui.scaled(g, s, rx - font.width(s) * k, ty + 1 + (1 - k) * 4, k, c, false);
        }
    }

    private void renderLock(GuiGraphics g) {
        Ui.wallpaper(g, sx, sy, sw, sh);
        long now = System.currentTimeMillis();
        var lvl = minecraft.level;
        String date = fr.lapapeterie.temps.WorldCalendar.today(lvl).full()
                + (lvl != null && lvl.isRaining() ? " · Pluie" : "");
        // Cadenas
        int lx = sx + sw / 2;
        g.fill(lx - 4, sy + 22, lx + 4, sy + 28, 0xFFFFFFFF);
        g.fill(lx - 3, sy + 18, lx - 2, sy + 22, 0xFFFFFFFF);
        g.fill(lx + 2, sy + 18, lx + 3, sy + 22, 0xFFFFFFFF);
        g.fill(lx - 2, sy + 17, lx + 2, sy + 18, 0xFFFFFFFF);
        Ui.scaled(g, date, lx, sy + 36, 1f, 0xFFFFFFFF, true);
        Ui.scaled(g, Ui.gameTime(), lx, sy + 48, Math.max(2.5f, sw / 45f), 0xFFFFFFFF, true);
        // Notifications récentes
        int ny = sy + sh / 2 - 20;
        notifRects.clear();
        List<LockNotif> list = lockNotifs();
        for (int i = 0; i < list.size() && ny < sy + sh - 80; i++) {
            LockNotif n = list.get(i);
            int off = swipe.getOrDefault(n.key(), 0);
            int nx = sx + 8, nw = sw - 16;
            // Bouton ✕ révélé en glissant vers la gauche
            if (off < 0) {
                int cx = nx + nw - 18;
                Ui.circle(g, cx, ny + 14, 11, 0xD0505058);
                Ui.centered(g, "✕", cx, ny + 10, 0xFFFFFFFF);
            }
            Ui.roundRect(g, nx + off, ny, nw, 28, 8, 0xD0303035);
            Apps.drawIcon(g, n.app(), nx + off + 4, ny + 5, 18);
            g.drawString(font, Ui.clip(font, n.title(), nw - 64), nx + off + 26, ny + 5, 0xFFFFFFFF, false);
            String when = Ui.day(n.ts());
            g.drawString(font, when, nx + off + nw - 4 - font.width(when), ny + 5, 0xFF9A9AA0, false);
            g.drawString(font, Ui.clip(font, n.text(), nw - 30), nx + off + 26, ny + 16, 0xFFD0D0D0, false);
            notifRects.add(new int[]{nx, ny, nw, 28, i});
            ny += 31;
        }
        if (list.size() > 1) {
            String clear = "Tout effacer";
            g.drawString(font, clear, sx + sw - 10 - font.width(clear), sy + sh / 2 - 32, 0xFFE0E0E0, false);
            hit(sx + sw - 14 - font.width(clear), sy + sh / 2 - 35, font.width(clear) + 8, 13, () -> {
                for (LockNotif n : lockNotifs()) dismiss(n.key());
            });
        }
        lastNotifs = list;
        // Déverrouillage (enregistré d'abord : les ronds, ajoutés après, sont prioritaires)
        hit(sx, sy, sw, sh, () -> {
            pendingApp = null;
            unlockFlow();
        });
        // Lecture en cours (YouTube Music) : titre, artiste, précédent / lecture-pause / suivant
        for (var en : com.minephone.client.BackgroundMedia.all().entrySet()) {
            var e = en.getValue();
            String key = en.getKey();
            int mx0 = sx + 8, mw = sw - 16, my0 = sy + 48 + (int) (9 * Math.max(2.5f, sw / 45f)) + 8, mh = 46; // sous la grande heure
            Ui.roundRect(g, mx0, my0, mw, mh, 10, 0xD0303035);
            Apps.drawIcon(g, e.app, mx0 + 6, my0 + 6, 16);
            String t = e.title.isEmpty() ? "Lecture en cours" : e.title;
            g.drawString(font, Ui.clip(font, t, mw - 34), mx0 + 28, my0 + 6, 0xFFFFFFFF, false);
            Ui.scaled(g, Ui.clip(font, e.artist, (int) ((mw - 34) / 0.75f)), mx0 + 28, my0 + 16, 0.75f, 0xFFB0B0B8, false);
            int cy = my0 + 34, cx = mx0 + mw / 2;
            // précédent
            g.fill(cx - 42, cy - 4, cx - 40, cy + 4, 0xFFFFFFFF);
            for (int i = 0; i < 5; i++) g.fill(cx - 39 + i, cy - i + 0, cx - 38 + i, cy + i + 1, 0xFFFFFFFF);
            // lecture / pause
            if (e.paused) for (int i = 0; i < 6; i++) g.fill(cx - 3 + i, cy - 6 + i, cx - 2 + i, cy + 7 - i, 0xFFFFFFFF);
            else {
                g.fill(cx - 4, cy - 5, cx - 1, cy + 6, 0xFFFFFFFF);
                g.fill(cx + 2, cy - 5, cx + 5, cy + 6, 0xFFFFFFFF);
            }
            // suivant
            for (int i = 0; i < 5; i++) g.fill(cx + 34 + i, cy - 4 + i, cx + 35 + i, cy + 5 - i, 0xFFFFFFFF);
            g.fill(cx + 40, cy - 4, cx + 42, cy + 5, 0xFFFFFFFF);
            hit(cx - 50, cy - 9, 20, 18, () -> com.minephone.client.BackgroundMedia.prev(key));
            hit(cx - 10, cy - 9, 20, 18, () -> com.minephone.client.BackgroundMedia.togglePause(key));
            hit(cx + 30, cy - 9, 20, 18, () -> com.minephone.client.BackgroundMedia.next(key));
            hit(mx0, my0, mw, 26, () -> {});
            break;
        }
        // Gauche : appareil photo (code demandé s'il est activé). Droite : lampe torche.
        int ly = sy + sh - 28, lxl = sx + 26, lxr = sx + sw - 26;
        Ui.circle(g, lxl, ly, 12, 0x80303035);
        Ui.circle(g, lxr, ly, 12, ClientPhone.torch ? 0xFFF2F2F7 : 0x80303035);
        // appareil photo
        g.fill(lxl - 6, ly - 3, lxl + 6, ly + 5, 0xFFFFFFFF);
        g.fill(lxl - 2, ly - 5, lxl + 3, ly - 3, 0xFFFFFFFF);
        Ui.circle(g, lxl, ly + 1, 3, 0xFF303035);
        Ui.circle(g, lxl, ly + 1, 1, 0xFFFFFFFF);
        // lampe torche
        int tc = ClientPhone.torch ? 0xFF1C1C1E : 0xFFFFFFFF;
        g.fill(lxr - 4, ly - 7, lxr + 4, ly - 3, tc);
        g.fill(lxr - 2, ly - 3, lxr + 2, ly + 7, tc);
        g.fill(lxr - 1, ly - 1, lxr + 1, ly + 2, ClientPhone.torch ? 0xFFFFD60A : 0xFF303035);
        Ui.centered(g, (System.currentTimeMillis() / 600) % 2 == 0 ? "Clique pour déverrouiller" : "", lx, sy + sh - 14, 0xFFE0E0E0);
        g.fill(sx + sw / 3, sy + sh - 5, sx + sw * 2 / 3, sy + sh - 3, 0xFFFFFFFF);
        hit(lxl - 14, ly - 14, 28, 28, () -> {
            pendingApp = "camera";
            pendingArg = "";
            unlockFlow();
            if (mode.equals("home")) {
                pendingApp = null;
                launch("camera", "");
            }
        });
        hit(lxr - 14, ly - 14, 28, 28, () -> {
            playClick();
            ClientPhone.send("torch");
        });
    }

    // ---------- Notifications de l'écran verrouillé ----------

    public record LockNotif(String key, String app, String arg, String title, String text, long ts) {}

    private final List<int[]> notifRects = new ArrayList<>();
    private final java.util.Map<String, Integer> swipe = new java.util.HashMap<>();
    private List<LockNotif> lastNotifs = new ArrayList<>();
    private String swipeKey;
    private double swipeStartX;
    private int swipeBase;
    private boolean swipeMoved;

    private static void dismiss(String key) {
        CompoundTag d = ClientPhone.settings().getCompound("ndis");
        d.putBoolean(key, true);
        // On ne garde que les plus récentes pour ne pas grossir à l'infini.
        if (d.size() > 200) for (String k : new ArrayList<>(d.getAllKeys()).subList(0, 100)) d.remove(k);
        ClientPhone.settings().put("ndis", d);
        ClientPhone.saveSettings();
    }

    /** Ce qui n'a pas encore été lu ni supprimé : messages, snaps, chats, appels manqués. */
    public static List<LockNotif> lockNotifs() {
        List<LockNotif> out = new ArrayList<>();
        CompoundTag dis = ClientPhone.settings().getCompound("ndis");
        String me = ClientPhone.number;
        long seenFallback = ClientPhone.settings().getLong("seenMsgs");
        for (CompoundTag m : ClientPhone.msgs) {
            String f = m.getString("f");
            if (f.equals(me) || !m.getString("t").equals(me)) continue;
            if (m.getLong("id") <= MessagesUnread.seenOf(f, seenFallback)) continue;
            String key = "m" + m.getLong("id");
            if (dis.getBoolean(key)) continue;
            String txt = switch (m.getString("ty")) {
                case "photo" -> "Photo";
                case "items" -> ItemList.preview();
                case "link" -> m.getString("tx");
                default -> m.getString("tx");
            };
            out.add(new LockNotif(key, "messages", "conv:" + f, ClientPhone.name(f), txt, m.getLong("ts")));
        }
        String sk = ClientPhone.snapKey;
        for (CompoundTag s : ClientPhone.snaps) {
            if (sk.isEmpty() || !s.getString("t").equals(sk) || s.getString("f").equals(sk) || s.getBoolean("o")) continue;
            String key = "s" + s.getLong("id");
            if (dis.getBoolean(key)) continue;
            boolean text = s.getString("ty").equals("text");
            out.add(new LockNotif(key, "minechats", "", "MineChats",
                    ClientPhone.name(s.getString("f")) + (text ? " : " + s.getString("tx") : " t'a envoyé un snap"), s.getLong("ts")));
        }
        long seenCalls = ClientPhone.settings().getLong("seenCalls");
        for (CompoundTag c : ClientPhone.calls) {
            if (!c.getString("t").equals(me) || !c.getString("st").equals("missed") || c.getLong("ts") <= seenCalls) continue;
            String key = "c" + c.getLong("ts");
            if (dis.getBoolean(key)) continue;
            out.add(new LockNotif(key, "phone", "", "Appel manqué", ClientPhone.name(c.getString("f")), c.getLong("ts")));
        }
        out.sort((a, b) -> Long.compare(b.ts(), a.ts()));
        return out;
    }

    private void unlockFlow() {
        playClick();
        if (locked()) {
            mode = "code";
            pin.value = "";
        } else if (ClientPhone.hasSim() && !ClientPhone.unlocked && !ClientPhone.dead) {
            mode = ClientPhone.blocked ? "puk" : "pin";
            pin.value = "";
            pinMsg = ClientPhone.blocked ? "SIM bloquée. Saisis le code PUK (voir la carte SIM)." : "";
        } else mode = "home";
    }

    private void renderPin(GuiGraphics g) {
        Ui.wallpaper(g, sx, sy, sw, sh);
        g.fill(sx, sy, sx + sw, sy + sh, 0xA0000000);
        boolean puk = mode.equals("puk"), code = mode.equals("code");
        int len = code ? Math.max(4, ClientPhone.lockLen) : puk ? (pukValue == null ? 8 : 4) : 4;
        String title = code ? "Saisir le code" : puk ? (pukValue == null ? "Code PUK" : "Nouveau code PIN") : "Code PIN de la SIM";
        Ui.centered(g, title, sx + sw / 2, sy + 34, 0xFFFFFFFF);
        // Points
        int dw = 10, total = len * dw;
        for (int i = 0; i < len; i++) {
            int cx = sx + (sw - total) / 2 + i * dw + 5;
            if (i < pin.value.length()) Ui.circle(g, cx, sy + 52, 3, 0xFFFFFFFF);
            else {
                Ui.circle(g, cx, sy + 52, 3, 0xFFFFFFFF);
                Ui.circle(g, cx, sy + 52, 2, 0xFF303030);
            }
        }
        if (!pinMsg.isEmpty()) {
            int yy = sy + 62;
            for (String l : Ui.wrap(font, pinMsg, sw - 16)) {
                Ui.centered(g, l, sx + sw / 2, yy, 0xFFFF6961);
                yy += 10;
            }
        }
        // Clavier
        int bs = Math.min(sw / 5, 30), gap = bs / 3;
        int kx = sx + (sw - bs * 3 - gap * 2) / 2, ky = sy + sh / 2 - 20;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫"};
        String[] letters = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "+", ""};
        for (int i = 0; i < 12; i++) {
            if (keys[i].isEmpty()) continue;
            int bx = kx + (i % 3) * (bs + gap), by = ky + (i / 3) * (bs + gap / 2);
            String k = keys[i];
            if (!k.equals("⌫")) {
                Ui.circle(g, bx + bs / 2, by + bs / 2, bs / 2, 0x50FFFFFF);
                Ui.scaled(g, k, bx + bs / 2f, by + bs / 2f - 7, 1.4f, 0xFFFFFFFF, true);
                Ui.scaled(g, letters[i], bx + bs / 2f, by + bs / 2f + 5, 0.5f, 0xFFFFFFFF, true);
            } else Ui.centered(g, k, bx + bs / 2, by + bs / 2 - 4, 0xFFFFFFFF);
            hit(bx, by, bs, bs, () -> pinKey(k));
        }
        String skip = code ? "" : "Ignorer";
        g.drawString(font, skip, sx + sw - font.width(skip) - 10, sy + sh - 20, 0xFFFFFFFF, false);
        if (!code) hit(sx + sw - font.width(skip) - 14, sy + sh - 24, font.width(skip) + 8, 14, () -> mode = locked() ? "lock" : "home");
        g.drawString(font, "Annuler", sx + 10, sy + sh - 20, 0xFFFFFFFF, false);
        hit(sx + 6, sy + sh - 24, font.width("Annuler") + 8, 14, () -> {
            mode = "lock";
            pin.value = "";
        });
    }

    private void pinKey(String k) {
        playClick();
        if (k.equals("⌫")) {
            if (!pin.value.isEmpty()) pin.value = pin.value.substring(0, pin.value.length() - 1);
            return;
        }
        if (mode.equals("code")) {
            if (pin.value.length() >= Math.max(4, ClientPhone.lockLen)) return;
            pin.value += k;
            if (pin.value.length() == Math.max(4, ClientPhone.lockLen)) {
                CompoundTag t = ClientPhone.action("unlock_phone");
                t.putString("code", pin.value);
                Net.toServer(t);
            }
            return;
        }
        boolean puk = mode.equals("puk");
        int len = puk && pukValue == null ? 8 : 4;
        if (pin.value.length() >= len) return;
        pin.value += k;
        if (pin.value.length() == len) {
            if (!puk) {
                CompoundTag t = ClientPhone.action("unlock");
                t.putString("pin", pin.value);
                Net.toServer(t);
                pin.value = "";
            } else if (pukValue == null) {
                pukValue = pin.value;
                pin.value = "";
                pinMsg = "";
            } else {
                CompoundTag t = ClientPhone.action("puk");
                t.putString("puk", pukValue);
                t.putString("newpin", pin.value);
                Net.toServer(t);
                pin.value = "";
            }
        }
    }

    // ---------- Écran d'accueil : pages, glisser-déposer ----------

    private int homePage, homeSlide;
    private boolean homePressed, homeMoved;
    private double hpX, hpY, dragMx, dragMy;
    private long hpAt, edgeAt;
    private String pressApp, dragApp;
    private int homeDockY, homeGridTop0, homeGridTopN, homeRowH, homeRows0, homeRowsN;
    private final List<int[]> homeIconRects = new ArrayList<>();
    private final List<String> homeIconIds = new ArrayList<>();

    /** Disposition des icônes (cases vides = ""), dans les réglages du téléphone. */
    private static List<String> homeLayout() {
        List<String> valid = new ArrayList<>(ClientPhone.apps());
        // applis en cours de téléchargement : déjà à leur place, avec l'animation
        for (String d : com.minephone.client.gui.apps.StoreApp.DOWNLOADS.keySet()) if (!valid.contains(d)) valid.add(d);
        valid.removeAll(DOCK);
        List<String> lay = new ArrayList<>();
        for (net.minecraft.nbt.Tag t : ClientPhone.settings().getList("homeLayout", net.minecraft.nbt.Tag.TAG_STRING)) {
            String id = t.getAsString();
            lay.add(valid.contains(id) && !lay.contains(id) ? id : "");
        }
        for (String id : valid) {
            if (lay.contains(id)) continue;
            int free = -1;
            // première case vide après la dernière icône placée par l'ordre d'installation
            for (int i = 0; i < lay.size(); i++) if (lay.get(i).isEmpty()) {
                free = i;
                break;
            }
            if (free >= 0) lay.set(free, id);
            else lay.add(id);
        }
        while (!lay.isEmpty() && lay.get(lay.size() - 1).isEmpty()) lay.remove(lay.size() - 1);
        return lay;
    }

    private static void saveLayout(List<String> lay) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (String id : lay) l.add(net.minecraft.nbt.StringTag.valueOf(id));
        ClientPhone.settings().put("homeLayout", l);
        ClientPhone.saveSettings();
    }

    private int pageCap(int p) {
        return (p == 0 ? homeRows0 : homeRowsN) * 4;
    }

    private int pageBase(int p) {
        return p == 0 ? 0 : pageCap(0) + (p - 1) * pageCap(1);
    }

    private int pageCount(List<String> lay) {
        int last = -1;
        for (int i = 0; i < lay.size(); i++) if (!lay.get(i).isEmpty()) last = i;
        int pages = 1;
        while (pageBase(pages) <= last) pages++;
        return editing ? pages + 1 : pages;
    }

    private void renderHome(GuiGraphics g) {
        Ui.wallpaper(g, sx, sy, sw, sh);
        int icon = Math.max(16, sw * (13 + 3 * ClientPhone.setting("iconSize", 1)) / 100); // taille des icônes (réglage)
        int cellW = sw / 4;
        int wy = sy + App.TOP + 6, wh = Math.max(icon + 18, 52);
        int dh = icon + 14, dy = sy + sh - dh - 10;
        boolean media = com.minephone.client.BackgroundMedia.playing();
        int gridBottom = dy - (media ? 34 : 4) - 10;
        homeRowH = icon + 16;
        homeGridTop0 = wy + wh + 10;
        homeGridTopN = sy + App.TOP + 8;
        homeRows0 = Math.max(1, (gridBottom - homeGridTop0) / homeRowH);
        homeRowsN = Math.max(1, (gridBottom - homeGridTopN) / homeRowH);
        homeDockY = dy;
        List<String> lay = homeLayout();
        int pages = pageCount(lay);
        homePage = Math.max(0, Math.min(homePage, pages - 1));
        long now = System.currentTimeMillis();
        // Appui long : mode édition (et on attrape l'icône sous le doigt)
        if (homePressed && !homeMoved && now - hpAt > 550) {
            editing = true;
            homeMoved = true;
            if (pressApp != null) {
                dragApp = pressApp;
                dragMx = hpX;
                dragMy = hpY;
            }
            playClick();
        }
        // Icône tenue contre un bord : on change de page
        if (dragApp != null) {
            boolean left = dragMx < sx + 10 && homePage > 0, right = dragMx > sx + sw - 10 && homePage < pages - 1;
            if (left || right) {
                if (edgeAt == 0) edgeAt = now;
                else if (now - edgeAt > 650) {
                    homePage += left ? -1 : 1;
                    edgeAt = 0;
                }
            } else edgeAt = 0;
        }
        homeIconRects.clear();
        homeIconIds.clear();
        pushClip(g, sx, sy, sx + sw, sy + sh);
        for (int p = homePage - 1; p <= homePage + 1; p++) {
            if (p < 0 || p >= pages) continue;
            int ox = (p - homePage) * sw + homeSlide;
            if (Math.abs(ox) >= sw) continue;
            g.pose().pushPose();
            g.pose().translate(ox, 0, 0);
            renderHomePage(g, p, lay, icon, cellW, wy, wh, p == homePage && homeSlide == 0);
            g.pose().popPose();
        }
        popClip(g);
        // Points de pagination
        if (pages > 1) {
            int py = gridBottom + 6, tot = pages * 8;
            for (int i = 0; i < pages; i++)
                Ui.circle(g, sx + sw / 2 - tot / 2 + i * 8 + 4, py, 2, i == homePage ? 0xFFFFFFFF : 0x70FFFFFF);
        }
        // Icône en cours de déplacement
        if (dragApp != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 50);
            Apps.drawIcon(g, dragApp, (int) dragMx - icon / 2 - 2, (int) dragMy - icon / 2 - 2, icon + 4);
            g.pose().popPose();
        }
        if (editing) {
            Ui.roundRect(g, sx + sw - 46, sy + App.TOP + 1, 40, 12, 6, 0xC0FFFFFF);
            Ui.centered(g, "OK", sx + sw - 26, sy + App.TOP + 3, 0xFF000000);
            hit(sx + sw - 46, sy + App.TOP, 40, 14, () -> editing = false);
        }
        // Dock
        // Lecteur « En cours de lecture » (musique en arrière-plan)
        if (com.minephone.client.BackgroundMedia.playing()) {
            var entry = com.minephone.client.BackgroundMedia.all().entrySet().iterator().next();
            String key = entry.getKey();
            var e = entry.getValue();
            int my = dy - 30;
            Ui.roundRect(g, sx + 6, my, sw - 12, 26, 12, 0xC0202025);
            Apps.drawIcon(g, e.app, sx + 10, my + 4, 18);
            g.drawString(font, Ui.clip(font, Apps.name(e.app), sw - 110), sx + 32, my + 4, 0xFFFFFFFF, false);
            g.drawString(font, e.paused ? "En pause" : "Lecture en cours", sx + 32, my + 14, 0xFFB0B0B8, false);
            int bx = sx + sw - 62;
            g.drawString(font, e.paused ? "▶" : "❚❚", bx, my + 9, 0xFFFFFFFF, false);
            hit(bx - 4, my, 16, 26, () -> com.minephone.client.BackgroundMedia.togglePause(key));
            g.drawString(font, "⏭", bx + 18, my + 9, 0xFFFFFFFF, false);
            hit(bx + 14, my, 16, 26, () -> com.minephone.client.BackgroundMedia.next(key));
            g.drawString(font, "✕", bx + 36, my + 9, 0xFFFFFFFF, false);
            hit(bx + 32, my, 18, 26, () -> com.minephone.client.BackgroundMedia.stop(key));
            hit(sx + 6, my, sw - 80, 26, () -> launch(e.app, ""));
        }
        Ui.roundRect(g, sx + 6, dy, sw - 12, dh, 16, 0x70E0E0E8);
        for (int i = 0; i < DOCK.size(); i++) {
            String id = DOCK.get(i);
            int cx = sx + 6 + (sw - 12) * i / 4 + ((sw - 12) / 4 - icon) / 2;
            Apps.drawIcon(g, id, cx, dy + 7, icon);
            badge(g, id, cx + icon, dy + 7);
            hit(cx, dy + 7, icon, icon, () -> launch(id, ""));
        }
    }

    /** Icône en cours de téléchargement : voile sombre et anneau de progression, comme sur iPhone. */
    private void drawDownload(GuiGraphics g, int cx, int cy, int icon, float p) {
        Ui.roundRect(g, cx, cy, icon, icon, Math.max(3, icon / 4), 0xA0000000);
        int mx = cx + icon / 2, my = cy + icon / 2, r = Math.max(4, icon / 4);
        Ui.circle(g, mx, my, r + 1, 0x60FFFFFF);
        Ui.circle(g, mx, my, r - 1, 0xC0000000);
        int steps = 48, done = (int) (steps * p);
        for (int i = 0; i < done; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / steps;
            int px = mx + (int) Math.round(Math.cos(a) * r), py = my + (int) Math.round(Math.sin(a) * r);
            g.fill(px - 1, py - 1, px + 1, py + 1, 0xFFFFFFFF);
        }
        // petit carré « pause » au centre, comme iOS
        g.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFFFFFFFF);
    }

    private void renderHomePage(GuiGraphics g, int p, List<String> lay, int icon, int cellW, int wy, int wh, boolean active) {
        if (p == 0) {
            Ui.roundRect(g, sx + 8, wy, sw - 16, wh, 12, 0x80202025);
            var mc = minecraft;
            com.minephone.client.ClientWeather.Info wi = com.minephone.client.ClientWeather.current();
            Ui.scaled(g, wi.temp() + "°", sx + 16, wy + 6, 2f, 0xFFFFFFFF, false);
            g.drawString(font, Ui.clip(font, wi.sky(), sw / 2 - 24), sx + 16, wy + 26, 0xFFFFFFFF, false);
            g.drawString(font, Ui.clip(font, wi.place(), sw / 2 - 24), sx + 16, wy + 36, 0xFFC8C8D0, false);
            String day = fr.lapapeterie.temps.WorldCalendar.today(mc.level).shortText();
            g.drawString(font, day, sx + sw - 16 - font.width(day), wy + 8, 0xFFFFFFFF, false);
            String gt = Ui.gameTime();
            g.drawString(font, "⌚ " + gt, sx + sw - 16 - font.width("⌚ " + gt), wy + 20, 0xFFC8C8D0, false);
            if (active && !editing) hit(sx + 8, wy, sw - 16, wh, () -> {
                if (ClientPhone.apps().contains("meteo")) launch("meteo", "");
            });
        }
        int gy = p == 0 ? homeGridTop0 : homeGridTopN;
        int base = pageBase(p), cap = pageCap(p);
        for (int k = 0; k < cap; k++) {
            int i = base + k;
            if (i >= lay.size()) break;
            String id = lay.get(i);
            if (id.isEmpty() || id.equals(dragApp)) continue;
            int cx = sx + (k % 4) * cellW + (cellW - icon) / 2;
            int cy = gy + (k / 4) * homeRowH;
            boolean sys = Apps.ALL.get(id).system();
            int jig = editing ? (int) (Math.sin(ticks * 1.3 + i) * 1.2) : 0;
            Apps.drawIcon(g, id, cx + jig, cy, icon);
            boolean dl = com.minephone.client.gui.apps.StoreApp.DOWNLOADS.containsKey(id);
            if (dl) {
                drawDownload(g, cx, cy, icon, com.minephone.client.gui.apps.StoreApp.progress(id));
                Ui.scaled(g, "Chargement…", cx + icon / 2f, cy + icon + 3, 0.7f, 0xFFDDDDE3, true);
                continue;
            }
            Ui.scaled(g, Ui.clip(font, Apps.name(id), (int) (cellW / 0.7f) - 2), cx + icon / 2f, cy + icon + 3, 0.7f, 0xFFFFFFFF, true);
            badge(g, id, cx + icon, cy);
            if (!active) continue;
            homeIconRects.add(new int[]{cx, cy, icon, icon});
            homeIconIds.add(id);
            if (editing && !sys) {
                Ui.circle(g, cx + 2, cy + 2, 5, 0xFF8E8E93);
                g.drawString(font, "-", cx, cy - 2, 0xFFFFFFFF, false);
                hit(cx - 4, cy - 4, 12, 12, () -> {
                    List<String> l = new ArrayList<>(ClientPhone.apps());
                    l.remove(id);
                    ClientPhone.setApps(l);
                });
            } else hit(cx, cy, icon, icon, () -> {
                if (editing) editing = false;
                else launch(id, "");
            });
        }
    }

    /** Lâcher l'icône déplacée sur la case visée de la page courante. */
    private void dropApp() {
        String id = dragApp;
        dragApp = null;
        edgeAt = 0;
        List<String> lay = homeLayout();
        int cellW = sw / 4;
        int gy = homePage == 0 ? homeGridTop0 : homeGridTopN;
        int col = Math.max(0, Math.min(3, (int) ((dragMx - sx) / cellW)));
        int row = Math.max(0, Math.min((homePage == 0 ? homeRows0 : homeRowsN) - 1, (int) ((dragMy - gy) / homeRowH)));
        int target = pageBase(homePage) + row * 4 + col;
        int from = lay.indexOf(id);
        if (from < 0 || from == target) return;
        lay.set(from, "");
        while (lay.size() <= target) lay.add("");
        if (lay.get(target).isEmpty()) lay.set(target, id);
        else {
            // On décale les icônes suivantes jusqu'à la première case libre.
            lay.add(target, id);
            for (int i = target + 1; i < lay.size(); i++)
                if (lay.get(i).isEmpty()) {
                    lay.remove(i);
                    break;
                }
        }
        saveLayout(lay);
    }

    private boolean runHits(double mx, double my) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (Ui.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                focused = null;
                h.r().run();
                return true;
            }
        }
        return false;
    }

    private void badge(GuiGraphics g, String id, int rx, int ty) {
        int n = 0;
        if (id.equals("messages")) n = MessagesUnread.count();
        else if (id.equals("minechats")) n = (int) ClientPhone.snaps.stream()
                .filter(s -> s.getString("t").equals(ClientPhone.number) && !s.getBoolean("o")).count();
        else if (id.equals("phone")) n = (int) ClientPhone.calls.stream()
                .filter(c -> c.getString("t").equals(ClientPhone.number) && c.getString("st").equals("missed")
                        && c.getLong("ts") > ClientPhone.settings().getLong("seenCalls")).count();
        if (n <= 0) return;
        String s = n > 99 ? "99+" : String.valueOf(n);
        int bw = Math.max(10, font.width(s) + 4);
        Ui.roundRect(g, rx - bw / 2 - 1, ty - 4, bw, 10, 5, Ui.RED);
        g.drawString(font, s, rx - font.width(s) / 2 - 1, ty - 3, 0xFFFFFFFF, false);
    }

    // ---------- Entrées ----------

    public static void playClick() {
        if (ClientPhone.flag("keyClicks"))
            net.minecraft.client.Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.WOODEN_BUTTON_CLICK_ON, 2f, 0.15f));
    }

    private boolean mouseClicked0(double mx, double my, int button) {
        lastMx = (int) mx;
        lastMy = (int) my;
        // Menu contextuel ouvert : un clic dessus choisit, ailleurs le ferme.
        if (menu != null) {
            for (int i = hits.size() - 1; i >= 0 && button == 0; i--) {
                Hit h = hits.get(i);
                if (Ui.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                    h.r().run();
                    return true;
                }
            }
            menu = null;
            return true;
        }
        if (button == 1 && mode.equals("app")) {
            for (int i = rhits.size() - 1; i >= 0; i--) {
                Hit h = rhits.get(i);
                if (Ui.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                    h.r().run();
                    return true;
                }
            }
        }
        if (button == 1 && mode.equals("home") && Ui.in(mx, my, sx, sy, sw, sh)) {
            editing = !editing;
            return true;
        }
        if (app instanceof com.minephone.client.gui.apps.IntranetApp ia && mode.equals("app")
                && (ClientPhone.callState.isEmpty() || callHidden) && ia.click(mx, my)) return true;
        if (app instanceof com.minephone.client.gui.apps.BrowserApp b && mode.equals("app")
                && (ClientPhone.callState.isEmpty() || callHidden) && b.press(mx, my, button)) return true;
        // Notification de l'écran verrouillé : on attend de savoir si c'est un clic ou un glissement.
        if (mode.equals("lock") && button == 0 && (ClientPhone.callState.isEmpty() || callHidden)) {
            for (int[] r : notifRects) {
                if (Ui.in(mx, my, r[0], r[1], r[2], r[3]) && r[4] < lastNotifs.size()) {
                    swipeKey = lastNotifs.get(r[4]).key();
                    swipeStartX = mx;
                    swipeBase = swipe.getOrDefault(swipeKey, 0);
                    swipeMoved = false;
                    return true;
                }
            }
        }
        // Écran d'accueil : clic, appui long (édition), glissement de page ou d'icône
        if (mode.equals("home") && button == 0 && (ClientPhone.callState.isEmpty() || callHidden)
                && Ui.in(mx, my, sx, sy, sw, sh) && my < homeDockY - 34) {
            homePressed = true;
            homeMoved = false;
            hpX = mx;
            hpY = my;
            hpAt = System.currentTimeMillis();
            pressApp = null;
            for (int i = 0; i < homeIconRects.size(); i++) {
                int[] r = homeIconRects.get(i);
                if (Ui.in(mx, my, r[0], r[1], r[2], r[3])) pressApp = homeIconIds.get(i);
            }
            return true;
        }
        for (DragHit d : dragHits) {
            if (Ui.in(mx, my, d.x(), d.y(), d.w(), d.h())) {
                dragging = d;
                d.r().accept(mx, my);
                return true;
            }
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (Ui.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                focused = null;
                h.r().run();
                return true;
            }
        }
        focused = null;
        return super.mouseClicked(mx, my, button);
    }

    /** Bouton de la souris du glissement en cours (0 gauche, 1 droit). */
    public static int dragButton;

    private boolean mouseDragged0(double mx, double my, int button, double dx, double dy) {
        dragButton = button;
        if (swipeKey != null) {
            int off = (int) Math.max(-60, Math.min(0, swipeBase + mx - swipeStartX));
            if (Math.abs(mx - swipeStartX) > 3) swipeMoved = true;
            swipe.put(swipeKey, off);
            return true;
        }
        if (homePressed) {
            if (!homeMoved && (Math.abs(mx - hpX) > 5 || Math.abs(my - hpY) > 5)) {
                homeMoved = true;
                if (editing && pressApp != null) dragApp = pressApp;
            }
            if (dragApp != null) {
                dragMx = mx;
                dragMy = my;
            } else if (homeMoved) homeSlide = (int) (mx - hpX);
            return true;
        }
        if (dragging != null) {
            dragging.r().accept(mx, my);
            return true;
        }
        if (app != null && mode.equals("app") && app.drag(mx, my, dx, dy)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    private boolean mouseReleased0(double mx, double my, int button) {
        if (swipeKey != null) {
            String key = swipeKey;
            swipeKey = null;
            int off = swipe.getOrDefault(key, 0);
            if (!swipeMoved) {
                // Simple clic : sur le ✕ révélé → supprimer ; sinon ouvrir l'appli concernée.
                if (off < -20 && mx > sx + sw - 8 - 32) {
                    dismiss(key);
                } else if (off < 0) {
                    swipe.put(key, 0);
                } else {
                    for (LockNotif n : lastNotifs) {
                        if (n.key().equals(key)) {
                            pendingApp = n.app();
                            pendingArg = n.arg();
                        }
                    }
                    unlockFlow();
                    if (mode.equals("home") && pendingApp != null) {
                        String id = pendingApp;
                        pendingApp = null;
                        launch(id, pendingArg);
                    }
                }
            } else if (off < -52) {
                dismiss(key); // glissé jusqu'au bout
            } else {
                swipe.put(key, off < -20 ? -40 : 0);
            }
            return true;
        }
        if (homePressed) {
            homePressed = false;
            if (dragApp != null) dropApp();
            else if (homeMoved) {
                if (homeSlide < -sw / 5) homePage++;
                else if (homeSlide > sw / 5) homePage = Math.max(0, homePage - 1);
            } else runHits(mx, my);
            homeSlide = 0;
            return true;
        }
        dragging = null;
        if (app != null && mode.equals("app")) app.release(mx, my);
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (app instanceof com.minephone.client.gui.apps.BrowserApp b && mode.equals("app")) b.mouseMoved(mx / k, my / k);
    }

    private boolean mouseScrolled0(double mx, double my, double d) {
        if (OsUpdate.pending() && OsUpdate.scroll(d)) return true;
        if (app != null && mode.equals("app") && app.scroll(mx, my, d)) return true;
        return super.mouseScrolled(mx, my, d);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // R : tourner le téléphone (paysage ⇄ portrait) sur les vidéos et les photos
        // (Verr. Maj / Verr. Num ignorés ; jamais pendant une saisie, ni dans un champ de page web)
        if (key == GLFW.GLFW_KEY_R && (mods & ~(GLFW.GLFW_MOD_CAPS_LOCK | GLFW.GLFW_MOD_NUM_LOCK)) == 0 && focused == null
                && !com.minephone.client.gui.apps.BrowserApp.webInput && "app".equals(mode) && app != null && app.landscapeOk()) {
            landscape = !landscape;
            init();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (focused != null) {
                focused = null;
                return true;
            }
            if (!ClientPhone.callState.isEmpty() && !callHidden && !ClientPhone.callState.equals("in")) {
                callHidden = true;
                return true;
            }
            if (mode.equals("app") && app != null && !app.back()) home();
            else if (mode.equals("home") || mode.equals("lock") || mode.equals("pin") || mode.equals("puk") || mode.equals("code")) onClose();
            return true;
        }
        if (mode.equals("pin") || mode.equals("puk") || mode.equals("code")) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) pinKey("⌫");
            return true;
        }
        if (focused != null) return focused.key(key, mods);
        if (mode.equals("app") && app != null && app.key(key, scan, mods)) return true;
        if (minecraft.options.keyInventory.matches(key, scan) || com.minephone.client.ClientSetup.OPEN.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (app instanceof com.minephone.client.gui.apps.BrowserApp b && mode.equals("app") && focused == null)
            return b.keyReleased(key, scan, mods);
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (mode.equals("pin") || mode.equals("puk") || mode.equals("code")) {
            if (Character.isDigit(c)) pinKey(String.valueOf(c));
            return true;
        }
        if (focused != null) return focused.chr(c);
        if (mode.equals("app") && app != null) return app.chr(c);
        return false;
    }

    @Override
    public void tick() {
        ticks++;
        if (mode.equals("app") && app != null) app.tick();
        if (callView != null && !ClientPhone.callState.isEmpty()) callView.tick();
    }

    @Override
    public void removed() {
        if (app != null) app.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g) {}

    /** Petit utilitaire pour le badge iMessage. */
    public static final class MessagesUnread {
        public static int count() {
            long seen = ClientPhone.settings().getLong("seenMsgs");
            int n = 0;
            for (CompoundTag m : ClientPhone.msgs)
                if (m.getString("t").equals(ClientPhone.number) && !m.getString("f").equals(ClientPhone.number)
                        && m.getLong("id") > seenOf(m.getString("f"), seen)) n++;
            return n;
        }

        public static long seenOf(String num, long fallback) {
            CompoundTag s = ClientPhone.settings().getCompound("seen");
            return s.contains(num) ? s.getLong(num) : fallback;
        }

        public static void markSeen(String num) {
            long max = 0;
            for (CompoundTag m : ClientPhone.msgs)
                if (m.getString("f").equals(num) || m.getString("t").equals(num)) max = Math.max(max, m.getLong("id"));
            CompoundTag s = ClientPhone.settings().getCompound("seen");
            if (s.getLong(num) != max) {
                s.putLong(num, max);
                ClientPhone.settings().put("seen", s);
                ClientPhone.saveSettings();
                // Accusé de lecture envoyé à l'expéditeur
                if (ClientPhone.online()) {
                    CompoundTag t = ClientPhone.action("msg_read");
                    t.putString("num", num);
                    com.minephone.network.Net.toServer(t);
                }
            }
        }
    }
}
