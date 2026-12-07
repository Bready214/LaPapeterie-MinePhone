package com.minephone.client;

import com.minephone.client.pc.sites.GouvSite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Affiche la carte d'identité physique en grand. */
public class IdCardScreen extends Screen {
    private final CompoundTag id;
    private boolean license;

    private IdCardScreen(CompoundTag id) {
        super(Component.literal("Carte d'identité"));
        this.id = id;
    }

    public static void openLicense(CompoundTag pm) {
        IdCardScreen s = new IdCardScreen(pm);
        s.license = true;
        Minecraft.getInstance().setScreen(s);
    }

    public static void open(CompoundTag id) {
        Minecraft.getInstance().setScreen(new IdCardScreen(id));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x90000000);
        int w = Math.min(320, width - 40);
        int h = w * 63 / 100;
        g.pose().pushPose();
        if (license) GouvSite.licenseCard(g, id, (width - w) / 2, (height - h) / 2, w);
        else GouvSite.idCard(g, id, (width - w) / 2, (height - h) / 2, w);
        g.pose().popPose();
        g.drawCenteredString(font, "Échap pour fermer", width / 2, (height + h) / 2 + 8, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
