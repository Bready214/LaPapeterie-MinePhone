package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.gui.App;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Appareil photo : passe en mode visée dans le monde (voir CameraMode). */
public class CameraApp extends App {
    private boolean started;

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (!started) {
            started = true;
            com.minephone.client.Scheduler.later(1, () -> CameraMode.enter(new CompoundTag()));
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
