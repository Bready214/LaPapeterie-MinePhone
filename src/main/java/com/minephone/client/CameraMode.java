package com.minephone.client;

import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;

/**
 * Appareil photo : le téléphone se range, le joueur vise librement (clic gauche = photo,
 * clic droit = selfie, Échap = retour). La photo est prise sans l'interface puis envoyée au serveur.
 */
public final class CameraMode {
    public static boolean active, selfie;
    /** Zoom optique simulé (réduction du champ de vision), 1x à 10x. */
    public static float zoom = 1f;
    private static CompoundTag ctx = new CompoundTag();
    private static CameraType before;
    private static int captureStep;
    private static boolean hideBefore;
    private static long flashAt;

    // ---------- Vidéo ----------
    public static boolean videoMode, recording;
    private static long recStart, lastFrame;
    private static final int FPS = 5, MAX_SECONDS = 30 * 60; // pratiquement illimité (30 min)
    private static java.util.concurrent.ExecutorService encoder;
    private static final java.util.List<java.util.concurrent.Future<byte[]>> frames = new java.util.ArrayList<>();
    private static final java.io.ByteArrayOutputStream audio = new java.io.ByteArrayOutputStream();
    private static volatile boolean micOn;
    private static Thread mic;

    public static void toggleMode() {
        if (recording) return;
        videoMode = !videoMode;
    }

    private static void startRecording() {
        recording = true;
        recStart = System.currentTimeMillis();
        lastFrame = 0;
        frames.clear();
        audio.reset();
        encoder = java.util.concurrent.Executors.newSingleThreadExecutor();
        micOn = true;
        mic = new Thread(CameraMode::micLoop, "MinePhone-VideoMic");
        mic.setDaemon(true);
        mic.start();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.get(), 1.4f, 0.5f));
    }

    /** Son du micro pendant l'enregistrement : blocs ADPCM précédés de leur longueur. */
    private static void micLoop() {
        javax.sound.sampled.AudioFormat f = new javax.sound.sampled.AudioFormat(16000f, 16, 1, true, false);
        javax.sound.sampled.TargetDataLine line;
        try {
            line = javax.sound.sampled.AudioSystem.getTargetDataLine(f);
            line.open(f, 640 * 8);
            line.start();
        } catch (Exception e) {
            return;
        }
        byte[] buf = new byte[1280];
        short[] pcm = new short[640];
        while (micOn) {
            int n = 0;
            while (n < buf.length && micOn) n += line.read(buf, n, buf.length - n);
            if (n < buf.length) break;
            for (int i = 0; i < 640; i++) pcm[i] = (short) ((buf[i * 2] & 0xFF) | (buf[i * 2 + 1] << 8));
            byte[] blk = VoiceClient.encode(pcm, 640);
            synchronized (audio) {
                audio.write(blk.length & 0xFF);
                audio.write(blk.length >> 8 & 0xFF);
                audio.write(blk, 0, blk.length);
            }
        }
        line.stop();
        line.close();
    }

    private static void stopRecording() {
        if (!recording) return;
        recording = false;
        micOn = false;
        var mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.get(), 1.0f, 0.5f));
        CompoundTag context = ctx.copy();
        var list = new java.util.ArrayList<>(frames);
        var enc = encoder;
        new Thread(() -> {
            java.util.List<byte[]> imgs = new java.util.ArrayList<>();
            for (var fu : list) {
                try {
                    byte[] b = fu.get();
                    if (b != null && b.length > 0) imgs.add(b);
                } catch (Exception ignored) {
                }
            }
            enc.shutdown();
            try {
                if (mic != null) mic.join(500);
            } catch (InterruptedException ignored) {
            }
            byte[] au;
            synchronized (audio) {
                au = audio.toByteArray();
            }
            long uid = new java.util.Random().nextLong();
            mc.execute(() -> {
                for (int i = 0; i < imgs.size(); i++) {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "vid_part");
                    t.putLong("uid", uid);
                    t.putInt("idx", i);
                    t.putByteArray("data", imgs.get(i));
                    Net.toServer(t);
                }
                for (int o = 0, i = 0; o < au.length; o += 24000, i++) {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "vid_audio");
                    t.putLong("uid", uid);
                    t.putInt("idx", i);
                    t.putByteArray("data", java.util.Arrays.copyOfRange(au, o, Math.min(au.length, o + 24000)));
                    Net.toServer(t);
                }
                CompoundTag t = ClientPhone.action("vid_end");
                t.putLong("uid", uid);
                t.putInt("fps", FPS);
                t.put("ctx", context);
                Net.toServer(t);
                ClientPhone.notify("camera", "Appareil photo", "Vidéo enregistrée (" + imgs.size() / FPS + " s)");
                if (!context.getString("kind").isEmpty()) exit(false);
            });
        }, "MinePhone-VideoUpload").start();
    }

    /** Juste avant le dessin de l'interface : image du monde seule (pas besoin de cacher le HUD). */
    static void guiPre() {
        if (!recording) return;
        long now = System.currentTimeMillis();
        if (now - recStart > MAX_SECONDS * 1000L) {
            stopRecording();
            return;
        }
        if (now - lastFrame < 1000 / FPS) return;
        lastFrame = now;
        NativeImage shot = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        frames.add(encoder.submit(() -> {
            try {
                return PhotoCache.encode(shot, 256);
            } finally {
                shot.close();
            }
        }));
    }

    private CameraMode() {}

    public static void enter(CompoundTag context) {
        var mc = Minecraft.getInstance();
        ctx = context;
        active = true;
        selfie = false;
        zoom = 1f;
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setScreen(null);
    }

    public static void exit(boolean reopen) {
        if (recording) stopRecording();
        var mc = Minecraft.getInstance();
        active = false;
        if (before != null) mc.options.setCameraType(before);
        if (reopen) Scheduler.later(1, CameraMode::reopen);
    }

    private static void reopen() {
        var mc = Minecraft.getInstance();
        {
            String kind = ctx.getString("kind");
            if (kind.equals("msg")) mc.setScreen(PhoneScreen.openApp("messages", "conv:" + ctx.getString("to")));
            else if (kind.equals("gram") || kind.equals("gramstory")) mc.setScreen(PhoneScreen.openApp("minegram", ""));
            else if (kind.equals("snap")) mc.setScreen(PhoneScreen.openApp("minechats", ""));
            else mc.setScreen(PhoneScreen.openApp("photos", ""));
        }
    }

    public static void scroll(double delta) {
        zoom = (float) Math.max(1, Math.min(10, zoom * (delta > 0 ? 1.15 : 1 / 1.15)));
    }

    public static void toggleSelfie() {
        selfie = !selfie;
        Minecraft.getInstance().options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    public static void shoot() {
        if (videoMode) {
            if (recording) stopRecording();
            else startRecording();
            return;
        }
        if (captureStep == 0) captureStep = 1;
    }

    /** Début de l'image : on cache l'interface pour la capture. */
    static void frameStart() {
        if (captureStep == 1) {
            var mc = Minecraft.getInstance();
            hideBefore = mc.options.hideGui;
            mc.options.hideGui = true;
            captureStep = 2;
        }
    }

    /** Fin de l'image : capture du rendu, avant l'affichage. */
    static void frameEnd() {
        if (captureStep != 2) return;
        captureStep = 0;
        var mc = Minecraft.getInstance();
        NativeImage shot = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        mc.options.hideGui = hideBefore;
        flashAt = System.currentTimeMillis();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.8f, 0.6f));
        CompoundTag context = ctx.copy();
        new Thread(() -> {
            byte[] jpg;
            try {
                jpg = PhotoCache.encode(shot, 480);
            } finally {
                shot.close();
            }
            byte[] img = jpg;
            mc.execute(() -> {
                CompoundTag t = ClientPhone.action("photo_up");
                t.putByteArray("img", img);
                t.put("ctx", context);
                Net.toServer(t);
                if (!context.getString("kind").isEmpty()) exit(false);
            });
        }, "MinePhone-Photo").start();
    }

    /** Interface de l'appareil photo, façon iPhone. */
    public static void render(GuiGraphics g, int w, int h) {
        if (!active || captureStep != 0) return;
        var font = Minecraft.getInstance().font;
        int band = Math.max(22, h / 9);
        g.fill(0, 0, w, band, 0xC0000000);
        g.fill(0, h - band * 2, w, h, 0xC0000000);
        // grille des tiers
        for (int i = 1; i < 3; i++) {
            g.fill(w * i / 3, band, w * i / 3 + 1, h - band * 2, 0x40FFFFFF);
            g.fill(0, band + (h - band * 3) * i / 3, w, band + (h - band * 3) * i / 3 + 1, 0x40FFFFFF);
        }
        g.drawCenteredString(font, "⚡ AUTO", 30, band / 2 - 4, 0xFFFFD60A);
        String kind = ctx.getString("kind");
        String title = kind.startsWith("gram") ? "MineGram" : kind.equals("snap") ? "MineChats" : kind.equals("msg") ? "iMessage" : "";
        // Sélecteur PHOTO / VIDÉO (touche V)
        g.drawCenteredString(font, (videoMode ? "§7PHOTO   §eVIDÉO" : "§ePHOTO   §7VIDÉO") + (title.isEmpty() ? "" : "  §f· " + title),
                w / 2, h - band * 2 + 6, 0xFFFFFFFF);
        if (recording) {
            long s = (System.currentTimeMillis() - recStart) / 1000;
            g.fill(w / 2 - 34, band / 2 - 6, w / 2 + 34, band / 2 + 6, 0xC0E0242A);
            g.drawCenteredString(font, "● " + String.format("%02d:%02d", s / 60, s % 60), w / 2, band / 2 - 4, 0xFFFFFFFF);
        }
        int cx = w / 2, cy = h - band + 2, r = Math.min(band - 6, 22);
        Ui.circle(g, cx, cy, r, 0xFFFFFFFF);
        Ui.circle(g, cx, cy, r - 3, 0xFF000000);
        if (videoMode) {
            if (recording) g.fill(cx - r / 3, cy - r / 3, cx + r / 3, cy + r / 3, 0xFFE0242A);
            else Ui.circle(g, cx, cy, r - 5, 0xFFE0242A);
        } else Ui.circle(g, cx, cy, r - 5, 0xFFFFFFFF);
        Ui.circle(g, w - 50, cy, 12, 0x60FFFFFF);
        g.drawCenteredString(font, "⟲", w - 50, cy - 4, 0xFFFFFFFF);
        g.drawString(font, videoMode ? (recording ? "Clic gauche : arrêter" : "Clic gauche : filmer") : "Clic gauche : photo  ·  V : vidéo",
                10, h - band - 10, 0xFFCCCCCC);
        g.drawString(font, "Clic droit : " + (selfie ? "caméra arrière" : "selfie"), 10, h - band + 2, 0xFFCCCCCC);
        g.drawString(font, "Échap : retour  ·  Molette : zoom", 10, h - band + 14, 0xFFCCCCCC);
        // Indicateur de zoom au-dessus du déclencheur
        String z = (zoom < 9.95f && Math.abs(zoom - Math.round(zoom)) > 0.05f) ? String.format(java.util.Locale.FRENCH, "%.1fx", zoom) : Math.round(zoom) + "x";
        int zx = w / 2, zy = h - band * 2 - 16;
        Ui.circle(g, zx, zy, 11, 0x90000000);
        g.drawCenteredString(font, z, zx, zy - 4, zoom > 1.01f ? 0xFFFFD60A : 0xFFFFFFFF);
        // Graduation du zoom
        int gw = Math.min(160, w / 2), gx = (w - gw) / 2, gy = zy - 18;
        g.fill(gx, gy, gx + gw, gy + 1, 0x80FFFFFF);
        for (int i = 1; i <= 10; i++) {
            int tx = gx + (int) ((Math.log(i) / Math.log(10)) * gw);
            g.fill(tx, gy - (i == 1 || i == 2 || i == 5 || i == 10 ? 3 : 1), tx + 1, gy + 1, 0xC0FFFFFF);
        }
        int kx = gx + (int) ((Math.log(zoom) / Math.log(10)) * gw);
        g.fill(kx - 1, gy - 4, kx + 2, gy + 3, 0xFFFFD60A);
        long since = System.currentTimeMillis() - flashAt;
        if (since < 250) g.fill(0, 0, w, h, ((int) (255 * (1 - since / 250f)) << 24) | 0xFFFFFF);
    }
}
