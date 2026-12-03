package com.minephone.client;

import com.minephone.MinePhone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AirPods : mis automatiquement quand le téléphone joue du son (musique, vidéo, appel) sans enceinte Bluetooth.
 * L'état est envoyé au serveur pour que tout le monde les voie.
 */
public final class AirPods {
    private static final Set<UUID> WEARING = ConcurrentHashMap.newKeySet();
    private static boolean sent;
    private static int ticks;

    private AirPods() {}

    /** Le téléphone diffuse du son que seul le joueur entend. */
    public static boolean listening() {
        if (ClientBt.connected != null) return false;
        if (ClientPhone.callState.equals("active")) return true;
        for (var e : BackgroundMedia.all().values()) if (!e.paused) return true;
        if (Minecraft.getInstance().screen instanceof com.minephone.client.gui.PhoneScreen
                && com.minephone.client.gui.apps.BrowserApp.currentBrowser() != null) return true;
        return VideoCache.isPlaying();
    }

    public static void tick() {
        if (++ticks % 10 != 0 || Minecraft.getInstance().player == null) return;
        boolean on = listening();
        if (on == sent) return;
        sent = on;
        CompoundTag t = ClientPhone.action("airpods");
        t.putBoolean("on", on);
        com.minephone.network.Net.toServer(t);
    }

    public static void handle(CompoundTag t) {
        if (t.contains("all")) {
            WEARING.clear();
            for (Tag x : t.getList("all", Tag.TAG_STRING)) WEARING.add(UUID.fromString(x.getAsString()));
            return;
        }
        if (t.getBoolean("on")) WEARING.add(t.getUUID("p"));
        else WEARING.remove(t.getUUID("p"));
    }

    public static void reset() {
        WEARING.clear();
        sent = false;
    }

    /** Couche de rendu : les écouteurs sur la tête du joueur. */
    public static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt,
                           float pt, float age, float yaw, float pitch) {
            if (!WEARING.contains(p.getUUID()) || p.isInvisible()) return;
            ps.pushPose();
            getParentModel().getHead().translateAndRotate(ps);
            ps.translate(0, -0.25, 0);
            ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.scale(0.625f, -0.625f, -0.625f);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(MinePhone.AIRPODS.get()), ItemDisplayContext.HEAD,
                    light, OverlayTexture.NO_OVERLAY, ps, buf, p.level(), p.getId());
            ps.popPose();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            LivingEntityRenderer r = e.getSkin(skin);
            if (r instanceof PlayerRenderer pr) pr.addLayer(new Layer(pr));
        }
    }
}
