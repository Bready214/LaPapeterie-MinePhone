package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.item.RoadToolItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Outil Voirie en main : affiche le réseau de rues dans le monde. Couleur par voie (bleu rue, vert piéton,
 * orange pont, violet tunnel, jaune péage), chevrons blancs dans le sens de circulation des sens uniques,
 * tracé en cours en jaune vif.
 */
@Mod.EventBusSubscriber(modid = MinePhone.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RoadOverlay {
    private RoadOverlay() {}

    private static final double RANGE = 160;

    private static ItemStack held() {
        var p = Minecraft.getInstance().player;
        if (p == null) return null;
        if (p.getMainHandItem().getItem() instanceof RoadToolItem) return p.getMainHandItem();
        if (p.getOffhandItem().getItem() instanceof RoadToolItem) return p.getOffhandItem();
        if (p.getMainHandItem().getItem() instanceof com.minephone.item.AddressToolItem) return p.getMainHandItem();
        if (p.getOffhandItem().getItem() instanceof com.minephone.item.AddressToolItem) return p.getOffhandItem();
        return null;
    }

    public static int color(Roads.Way w) {
        if (w.kind.equals("pont")) return 0xFFFF9800;
        if (w.kind.equals("tunnel")) return 0xFFB04DFF;
        if (w.toll > 0) return 0xFFFFD600;
        if (!w.carsAllowed()) return 0xFF43D17A;
        return switch (w.type) {
            case "autoroute", "voie rapide" -> 0xFFFF4D4D;
            case "boulevard", "avenue", "route" -> 0xFF4DA3FF;
            case "chemin", "parking" -> 0xFFB0B0B0;
            default -> 0xFF4DE1FF;
        };
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        ItemStack st = held();
        var mc = Minecraft.getInstance();
        if (st == null || mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lines());
        double px = cam.x, pz = cam.z;
        for (Roads.Way w : Roads.WAYS) {
            if (!w.dim.equals(dim)) continue;
            int c = color(w);
            for (int i = 0; i + 1 < w.n.length; i++) {
                int[] a = Roads.NODES.get(w.n[i]), b = Roads.NODES.get(w.n[i + 1]);
                if (a == null || b == null) continue;
                if (Math.hypot(a[0] - px, a[2] - pz) > RANGE && Math.hypot(b[0] - px, b[2] - pz) > RANGE) continue;
                double ax = a[0] + 0.5, ay = a[1] + 1.1, az = a[2] + 0.5, bx = b[0] + 0.5, by = b[1] + 1.1, bz = b[2] + 0.5;
                line(vc, m, n, ax, ay, az, bx, by, bz, c);
                line(vc, m, n, ax, ay + 0.05, az, bx, by + 0.05, bz, c);
                if (w.dir != 0) arrows(vc, m, n, ax, ay, az, bx, by, bz, w.dir);
            }
        }
        for (var en : Roads.NODES.entrySet()) {
            int[] a = en.getValue();
            if (Math.hypot(a[0] - px, a[2] - pz) > RANGE) continue;
            line(vc, m, n, a[0] + 0.5, a[1] + 1, a[2] + 0.5, a[0] + 0.5, a[1] + 1.8, a[2] + 0.5, 0xFFFFFFFF);
        }
        ListTag pts = RoadToolItem.points(st);
        for (int i = 0; i < pts.size(); i++) {
            CompoundTag p = pts.getCompound(i);
            double x = p.getInt("x") + 0.5, y = p.getInt("y") + 1.15, z = p.getInt("z") + 0.5;
            line(vc, m, n, x, y - 0.1, z, x, y + 1.2, z, 0xFFFFEB3B);
            if (i + 1 < pts.size()) {
                CompoundTag q = pts.getCompound(i + 1);
                line(vc, m, n, x, y, z, q.getInt("x") + 0.5, q.getInt("y") + 1.15, q.getInt("z") + 0.5, 0xFFFFEB3B);
                line(vc, m, n, x, y + 0.08, z, q.getInt("x") + 0.5, q.getInt("y") + 1.23, q.getInt("z") + 0.5, 0xFFFFEB3B);
            }
        }
        buf.endBatch(RenderType.lines());
        // Numéros des maisons (et nom des rues) en étiquettes flottantes
        for (CompoundTag pl : Gps.PLACES) {
            if (!pl.contains("way") || !pl.getString("dim").equals(dim)) continue;
            double x = pl.getInt("x") + 0.5, y = pl.getInt("y") + 1.2, z = pl.getInt("z") + 0.5;
            if (Math.hypot(x - px, z - pz) > 48) continue;
            String t = pl.getInt("num") + (pl.getString("bis").isEmpty() ? "" : " " + pl.getString("bis"));
            label(ps, buf, x, y, z, t, 0xFF1648AA, e.getCamera());
        }
        for (Roads.Way w : Roads.WAYS) {
            if (!w.dim.equals(dim) || w.n.length < 2) continue;
            int[] a = Roads.NODES.get(w.n[w.n.length / 2 - (w.n.length % 2 == 0 ? 1 : 0)]), b = Roads.NODES.get(w.n[w.n.length / 2]);
            if (a == null || b == null) continue;
            double x = (a[0] + b[0]) / 2.0 + 0.5, y = (a[1] + b[1]) / 2.0 + 2.6, z = (a[2] + b[2]) / 2.0 + 0.5;
            if (Math.hypot(x - px, z - pz) > 64) continue;
            label(ps, buf, x, y, z, w.label(), 0xC0000000, e.getCamera());
        }
        buf.endBatch();
        ps.popPose();
    }

    private static void label(PoseStack ps, MultiBufferSource buf, double x, double y, double z, String text, int bg, net.minecraft.client.Camera cam) {
        var font = Minecraft.getInstance().font;
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(cam.rotation());
        ps.scale(-0.03f, -0.03f, 0.03f);
        float w = font.width(text) / 2f;
        font.drawInBatch(text, -w, 0, 0xFFFFFFFF, false, ps.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, bg, 0xF000F0);
        ps.popPose();
    }

    /** Chevrons tous les 4 blocs dans le sens de circulation. */
    private static void arrows(VertexConsumer vc, Matrix4f m, Matrix3f n, double ax, double ay, double az, double bx, double by, double bz, int dir) {
        if (dir < 0) {
            double t;
            t = ax; ax = bx; bx = t;
            t = ay; ay = by; by = t;
            t = az; az = bz; bz = t;
        }
        double len = Math.hypot(bx - ax, bz - az);
        if (len < 1) return;
        double ux = (bx - ax) / len, uz = (bz - az) / len;
        for (double s = 2; s < len - 0.5; s += 4) {
            double k = s / len;
            double cx = ax + (bx - ax) * k, cy = ay + (by - ay) * k + 0.1, cz = az + (bz - az) * k;
            double bxp = cx - ux * 0.6, bzp = cz - uz * 0.6;
            line(vc, m, n, cx, cy, cz, bxp - uz * 0.45, cy, bzp + ux * 0.45, 0xFFFFFFFF);
            line(vc, m, n, cx, cy, cz, bxp + uz * 0.45, cy, bzp - ux * 0.45, 0xFFFFFFFF);
        }
    }

    private static void line(VertexConsumer vc, Matrix4f m, Matrix3f n, double x1, double y1, double z1, double x2, double y2, double z2, int c) {
        float dx = (float) (x2 - x1), dy = (float) (y2 - y1), dz = (float) (z2 - z1);
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-4) return;
        dx /= l;
        dy /= l;
        dz /= l;
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, a = c >>> 24;
        vc.vertex(m, (float) x1, (float) y1, (float) z1).color(r, g, b, a).normal(n, dx, dy, dz).endVertex();
        vc.vertex(m, (float) x2, (float) y2, (float) z2).color(r, g, b, a).normal(n, dx, dy, dz).endVertex();
    }
}
