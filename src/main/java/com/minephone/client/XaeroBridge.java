package com.minephone.client;

import com.minephone.MinePhone;

/**
 * Pont facultatif vers Xaero's Minimap : la destination du GPS devient un point de passage temporaire
 * (visible sur la minimap et la carte du monde de Xaero). Sans Xaero, rien ne se passe.
 */
public final class XaeroBridge {
    private static Object waypoint, set;

    private XaeroBridge() {}

    private static Object currentSet() throws Exception {
        Class<?> mods = Class.forName("xaero.hud.minimap.BuiltInHudModules");
        Object module = mods.getField("MINIMAP").get(null);
        Object session = module.getClass().getMethod("getCurrentSession").invoke(module);
        if (session == null) return null;
        Object wm = session.getClass().getMethod("getWorldManager").invoke(session);
        Object world = wm.getClass().getMethod("getCurrentWorld").invoke(wm);
        if (world == null) return null;
        return world.getClass().getMethod("getCurrentWaypointSet").invoke(world);
    }

    public static void setDestination(int x, int z, String name) {
        clear();
        try {
            Object s = currentSet();
            if (s == null) return;
            var mc = net.minecraft.client.Minecraft.getInstance();
            int y = mc.player == null ? 64 : mc.player.getBlockY();
            Class<?> wp = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Object w = wp.getConstructor(int.class, int.class, int.class, String.class, String.class, int.class)
                    .newInstance(x, y, z, "GPS : " + name, "G", 9);
            try {
                wp.getMethod("setTemporary", boolean.class).invoke(w, true);
            } catch (Exception ignored) {}
            s.getClass().getMethod("add", wp).invoke(s, w);
            waypoint = w;
            set = s;
        } catch (ClassNotFoundException ignored) {
            // Xaero's Minimap absent
        } catch (Throwable t) {
            MinePhone.LOGGER.debug("Xaero : point GPS non ajouté ({})", t.toString());
        }
    }

    public static void clear() {
        if (waypoint == null || set == null) return;
        try {
            set.getClass().getMethod("remove", waypoint.getClass()).invoke(set, waypoint);
        } catch (Throwable ignored) {}
        waypoint = null;
        set = null;
    }

    public static boolean present() {
        try {
            Class.forName("xaero.hud.minimap.BuiltInHudModules");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
