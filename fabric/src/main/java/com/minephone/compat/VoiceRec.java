package com.minephone.compat;

import com.minephone.client.VideoRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Son de Voice Chat ajouté aux vidéos en cours d'enregistrement (côté client), atténué par la distance. */
final class VoiceRec {
    private VoiceRec() {}

    static void own(short[] pcm) {
        com.minephone.client.Lumi.svcAudio(pcm);
        if (VideoRecorder.recording()) VideoRecorder.sound("me", pcm, 1f);
    }

    static void entity(UUID id, short[] pcm, float range) {
        if (!VideoRecorder.recording()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        double d = 0;
        Entity src = null;
        for (var p : mc.level.players()) if (p.getUUID().equals(id)) src = p;
        if (src != null) d = src.distanceTo(mc.player);
        VideoRecorder.sound(id, pcm, gain(d, range));
    }

    static void located(UUID id, short[] pcm, double x, double y, double z, float range) {
        if (!VideoRecorder.recording()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        double d = Double.isNaN(x) ? 0 : Math.sqrt(mc.player.distanceToSqr(x, y, z));
        VideoRecorder.sound(id, pcm, range <= 0 ? 1f : gain(d, range));
    }

    private static float gain(double d, float range) {
        if (range <= 0) return 1f;
        return (float) Math.max(0, Math.min(1, 1 - d / range));
    }
}
