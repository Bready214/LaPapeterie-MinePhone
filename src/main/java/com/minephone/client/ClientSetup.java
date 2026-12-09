package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.Ringtones;
import com.minephone.client.gui.PhoneScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static final KeyMapping OPEN = new KeyMapping("key.minephone.open", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Y, "key.categories.minephone");
    /** Zoom de la mini-carte du GPS (3 niveaux). */
    public static final KeyMapping MINIMAP_ZOOM = new KeyMapping("key.minephone.minimap_zoom", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N, "key.categories.minephone");

    public static String keyName() {
        return OPEN.getTranslatedKeyMessage().getString().toUpperCase();
    }

    @Mod.EventBusSubscriber(modid = MinePhone.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN);
            e.register(MINIMAP_ZOOM);
        }

        @SubscribeEvent
        public static void layers(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers e) {
            AirPods.addLayers(e);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("lumi", (gui, g, pt, w, h) -> LumiHud.render(g, w, h));
            e.registerAboveAll("camera", (gui, g, pt, w, h) -> CameraMode.render(g, w, h));
            e.registerAbove(VanillaGuiOverlay.CHAT_PANEL.id(), "banners", (gui, g, pt, w, h) -> Banners.render(g, w, h));
        }
    }

    @Mod.EventBusSubscriber(modid = MinePhone.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeEvents {
        private static Minecraft mc0() {
            return Minecraft.getInstance();
        }

        private static int ringback, volTick;
        private static boolean ducked;

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Scheduler.tick();
            if (++volTick % 40 == 0) BackgroundMedia.applyVolumeAll();
            if (volTick % 20 == 5) BackgroundMedia.pollNow();
            boolean duck = Lumi.ducking();
            if (duck != ducked) {
                ducked = duck;
                BackgroundMedia.applyVolumeAll();
            }
            if (volTick % 5 == 0) Gps.tick();
            ClientBt.tick();
            Lumi.tick();
            com.minephone.client.gui.apps.StoreApp.tickAll();
            AirPods.tick();
            VideoCache.tick();
            VideoRecorder.tick();
            // Téléphone posé (coffre, sol, coffre de l'Ender…) : la musique s'arrête.
            if (volTick % 20 == 0 && mc0().player != null && BackgroundMedia.playing()) {
                boolean has = false;
                var inv = mc0().player.getInventory();
                for (int i = 0; i < inv.getContainerSize() && !has; i++)
                    has = inv.getItem(i).getItem() instanceof com.minephone.item.PhoneItem;
                has |= mc0().player.containerMenu.getCarried().getItem() instanceof com.minephone.item.PhoneItem;
                if (!has) BackgroundMedia.stopAll();
            }
            var mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (MINIMAP_ZOOM.consumeClick()) {
                com.minephone.client.gui.apps.GpsApp.miniZoom = com.minephone.client.gui.apps.GpsApp.miniZoom % 4 + 1;
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Mini-carte : zoom "
                        + new String[]{"très éloigné", "éloigné", "moyen", "rapproché"}[com.minephone.client.gui.apps.GpsApp.miniZoom - 1]), true);
            }
            while (OPEN.consumeClick()) {
                if (CameraMode.active) CameraMode.exit(true);
                else if (mc.screen == null) {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "open");
                    com.minephone.network.Net.toServer(t);
                }
            }
            // Tonalité de retour d'appel chez l'appelant.
            if (ClientPhone.callState.equals("out")) {
                if (ringback++ % 60 == 0) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.get(),
                            Ringtones.pitch(7), 0.35f));
                    Scheduler.later(14, () -> mc.getSoundManager().play(SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.get(), Ringtones.pitch(7), 0.35f)));
                }
            } else ringback = 0;
        }

        @SubscribeEvent
        public static void render(TickEvent.RenderTickEvent e) {
            if (e.phase == TickEvent.Phase.START) CameraMode.frameStart();
            else CameraMode.frameEnd();
        }

        @SubscribeEvent
        public static void guiPre(net.minecraftforge.client.event.RenderGuiEvent.Pre e) {
            CameraMode.guiPre();
        }

        @SubscribeEvent
        public static void key(InputEvent.Key e) {
            if (CameraMode.active && Minecraft.getInstance().screen == null && e.getAction() == GLFW.GLFW_PRESS && e.getKey() == GLFW.GLFW_KEY_V)
                CameraMode.toggleMode();
            if (CameraMode.active && Minecraft.getInstance().screen == null && e.getAction() == GLFW.GLFW_PRESS && e.getKey() == GLFW.GLFW_KEY_R)
                CameraMode.toggleOrientation();
        }

        @SubscribeEvent
        public static void fov(net.minecraftforge.client.event.ViewportEvent.ComputeFov e) {
            if (CameraMode.active && CameraMode.zoom > 1f) e.setFOV(e.getFOV() / CameraMode.zoom);
        }

        @SubscribeEvent
        public static void wheel(InputEvent.MouseScrollingEvent e) {
            if (!CameraMode.active || Minecraft.getInstance().screen != null) return;
            CameraMode.scroll(e.getScrollDelta());
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void click(InputEvent.InteractionKeyMappingTriggered e) {
            if (!CameraMode.active) return;
            e.setCanceled(true);
            e.setSwingHand(false);
            if (e.isAttack()) CameraMode.shoot();
            else if (e.isUseItem()) CameraMode.toggleSelfie();
        }

        @SubscribeEvent
        public static void screen(ScreenEvent.Opening e) {
            if (CameraMode.active && e.getNewScreen() instanceof PauseScreen) {
                e.setCanceled(true);
                CameraMode.exit(true);
            } else if (CameraMode.active && e.getNewScreen() != null && !(e.getNewScreen() instanceof PhoneScreen)) {
                CameraMode.exit(false);
            }
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
            VoiceClient.stop();
            BackgroundMedia.stopAll();
            ClientBt.reset();
            AirPods.reset();
            GameNet.reset();
            CameraMode.active = false;
            ClientPhone.callState = "";
            ClientPhone.id = null;
            ClientPhone.unlocked = false;
        }
    }

    private ClientSetup() {}
}
