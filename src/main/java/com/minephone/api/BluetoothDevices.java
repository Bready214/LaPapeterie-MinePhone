package com.minephone.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Appareils Bluetooth fournis par d'autres mods (ex. autoradio des véhicules de La Papeterie - Véhicules).
 * <p>
 * Uniquement des types Java / Minecraft pour pouvoir s'y brancher par réflexion, sans dépendre de MinePhone :
 * <pre>
 * Class.forName("com.minephone.api.BluetoothDevices")
 *      .getMethod("register", BiFunction.class, Function.class, BiConsumer.class)
 *      .invoke(null, scan, locate, link);
 * </pre>
 * Étiquette d'un appareil : {@code id} (unique), {@code name}, {@code dim}, {@code x}, {@code y}, {@code z},
 * et en option {@code hear} (portée d'écoute en blocs) et {@code gain} (volume 0..1).
 */
public final class BluetoothDevices {
    /**
     * @param scan   (joueur, portée) → appareils visibles par ce joueur
     * @param locate id → position actuelle de l'appareil (mêmes clés), ou null s'il n'est plus disponible
     * @param link   (id, connecté) → prévient l'appareil d'une connexion / déconnexion
     */
    public record Provider(BiFunction<ServerPlayer, Integer, List<CompoundTag>> scan,
                           Function<String, CompoundTag> locate,
                           BiConsumer<String, Boolean> link) {}

    public static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();

    private BluetoothDevices() {}

    public static void register(BiFunction<ServerPlayer, Integer, List<CompoundTag>> scan,
                                Function<String, CompoundTag> locate,
                                BiConsumer<String, Boolean> link) {
        PROVIDERS.add(new Provider(scan, locate, link));
    }

    /** Fournisseur qui connaît cet appareil, ou null. */
    public static Provider owner(String id) {
        for (Provider p : PROVIDERS) {
            try {
                if (p.locate().apply(id) != null) return p;
            } catch (RuntimeException ignored) {}
        }
        return null;
    }
}
