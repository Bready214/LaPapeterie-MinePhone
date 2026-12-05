package com.minephone.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Trajets favoris du GPS (destination + mode voiture/à pied), gardés sur le PC du joueur. */
public final class GpsFavs {
    private GpsFavs() {}

    public static final List<CompoundTag> LIST = new ArrayList<>();
    private static boolean loaded;

    private static File file() {
        return FMLPaths.CONFIGDIR.get().resolve("minephone_gps_favoris.dat").toFile();
    }

    public static List<CompoundTag> all() {
        if (!loaded) {
            loaded = true;
            try {
                File f = file();
                if (f.exists()) {
                    CompoundTag t = NbtIo.read(f);
                    if (t != null) {
                        ListTag l = t.getList("favs", 10);
                        for (int i = 0; i < l.size(); i++) LIST.add(l.getCompound(i));
                    }
                }
            } catch (Exception ignored) {}
        }
        return LIST;
    }

    private static void save() {
        try {
            CompoundTag t = new CompoundTag();
            ListTag l = new ListTag();
            l.addAll(LIST);
            t.put("favs", l);
            NbtIo.write(t, file());
        } catch (Exception ignored) {}
    }

    public static CompoundTag find(int x, int z) {
        for (CompoundTag f : all()) if (Math.abs(f.getInt("x") - x) <= 2 && Math.abs(f.getInt("z") - z) <= 2) return f;
        return null;
    }

    public static boolean is(int x, int z) {
        return find(x, z) != null;
    }

    /** Ajoute ou retire le favori ; renvoie true s'il est maintenant en favori. */
    public static boolean toggle(String name, int x, int y, int z, boolean car) {
        CompoundTag f = find(x, z);
        if (f != null) {
            LIST.remove(f);
            save();
            return false;
        }
        CompoundTag t = new CompoundTag();
        t.putString("name", name);
        t.putInt("x", x);
        t.putInt("y", y);
        t.putInt("z", z);
        t.putBoolean("car", car);
        LIST.add(t);
        save();
        return true;
    }
}
