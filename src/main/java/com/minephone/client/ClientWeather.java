package com.minephone.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Météo réaliste par ville : zones définies par les admins avec l'outil « Zone météo ». */
public final class ClientWeather {
    public record Info(int temp, String sky, String place, String country, boolean zone, boolean rain, boolean storm, boolean snow,
                       boolean night) {}

    public static final List<CompoundTag> ZONES = new ArrayList<>();

    private ClientWeather() {}

    public static void receive(CompoundTag t) {
        ZONES.clear();
        for (Tag x : t.getList("zones", Tag.TAG_COMPOUND)) ZONES.add((CompoundTag) x);
    }

    /** Plus petite zone contenant la position (les quartiers l'emportent sur la ville). */
    public static CompoundTag zoneAt(String dim, int x, int z) {
        CompoundTag best = null;
        long bestArea = Long.MAX_VALUE;
        for (CompoundTag c : ZONES) {
            if (!c.getString("dim").equals(dim)) continue;
            if (x < c.getInt("x1") || x > c.getInt("x2") || z < c.getInt("z1") || z > c.getInt("z2")) continue;
            long area = (long) (c.getInt("x2") - c.getInt("x1") + 1) * (c.getInt("z2") - c.getInt("z1") + 1);
            if (area < bestArea) {
                bestArea = area;
                best = c;
            }
        }
        return best;
    }

    /** Température qui suit l'heure du jeu : minimum vers 5 h, maximum vers 15 h. */
    public static int tempAt(int base, long dayTime, boolean rain) {
        double hour = fr.lapapeterie.temps.Horloge.minuteOfDay(dayTime) / 60.0;
        double curve = Math.cos((hour - 15) / 24.0 * 2 * Math.PI); // 1 à 15 h, -1 à 3 h
        return (int) Math.round(base + curve * 5 - (rain ? 3 : 0));
    }

    public static Info current() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return new Info(18, "Ensoleillé", "", "", false, false, false, false, false);
        var level = mc.level;
        var pos = mc.player.blockPosition();
        boolean rain = level.isRaining(), storm = level.isThundering(), night = level.isNight();
        var biome = level.getBiome(pos);
        boolean snow = rain && biome.value().coldEnoughToSnow(pos);
        CompoundTag z = zoneAt(level.dimension().location().toString(), pos.getX(), pos.getZ());
        int temp;
        String place, country;
        if (z != null) {
            temp = tempAt(z.getInt("base"), level.getDayTime(), rain);
            if (snow) temp = Math.min(temp, 1);
            place = z.getString("name");
            country = z.getString("country");
        } else {
            float t = biome.value().getBaseTemperature();
            temp = tempAt(Math.round(t * 20 - 2), level.getDayTime(), rain);
            place = "Position actuelle";
            country = "Hors des villes";
        }
        String sky = storm ? "Orageux" : snow ? "Neige" : rain ? "Pluie" : night ? "Nuit claire" : "Ensoleillé";
        return new Info(temp, sky, place, country, z != null, rain, storm, snow, night);
    }
}
