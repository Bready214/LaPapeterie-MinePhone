package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les comptes d'applis (MineChats, MineGram, MineMail…) sont liés au téléphone, pas au joueur : si quelqu'un
 * prend ton téléphone, il y trouve tes comptes. On retient le téléphone utilisé par chaque joueur.
 */
public final class Devices {
    private static final Map<UUID, UUID> ACTIVE = new ConcurrentHashMap<>();
    /** Ordinateur ouvert par le joueur (position du bloc) : il a sa propre mémoire de sessions. */
    private static final Map<UUID, Long> PC = new ConcurrentHashMap<>();

    public static void usePc(ServerPlayer p, long pos) {
        PC.put(p.getUUID(), pos);
    }

    public static void forget(UUID player) {
        PC.remove(player);
        ACTIVE.remove(player);
    }

    public static void leavePc(ServerPlayer p) {
        PC.remove(p.getUUID());
    }

    /** Le joueur se sert d'un appareil (téléphone ou ordinateur) qui garde ses propres sessions. */
    public static boolean device(ServerPlayer p) {
        return PC.containsKey(p.getUUID()) || phone(p) != null;
    }

    private Devices() {}

    /** Le joueur se sert de ce téléphone (identifiant « id » des actions). */
    public static void use(ServerPlayer p, UUID phone) {
        ACTIVE.put(p.getUUID(), phone);
    }

    /** Téléphone actuellement utilisé (s'il est toujours dans l'inventaire), ou null. */
    public static UUID phone(ServerPlayer p) {
        UUID id = ACTIVE.get(p.getUUID());
        if (id != null && !ServerPhone.findPhone(p, id).isEmpty()) return id;
        // Après un redémarrage (ou avant la première action), on retrouve le téléphone porté : main, puis inventaire.
        id = pidOf(p.getMainHandItem());
        if (id == null) id = pidOf(p.getOffhandItem());
        var inv = p.getInventory();
        for (int i = 0; id == null && i < inv.getContainerSize(); i++) id = pidOf(inv.getItem(i));
        if (id != null) ACTIVE.put(p.getUUID(), id);
        return id;
    }

    private static UUID pidOf(net.minecraft.world.item.ItemStack s) {
        return s.getItem() instanceof com.minephone.item.PhoneItem && s.hasTag() && s.getTag().hasUUID("pid") ? s.getTag().getUUID("pid") : null;
    }

    /** Clé des sessions : « ph:&lt;téléphone&gt; », ou l'UUID du joueur sans téléphone (ordinateur). */
    public static String key(ServerPlayer p) {
        Long pc = PC.get(p.getUUID());
        if (pc != null) return "pc:" + pc;
        UUID id = phone(p);
        return id == null ? p.getUUID().toString() : "ph:" + id;
    }

    /**
     * Sessions d'un appareil (téléphone, ordinateur). Un téléphone neuf n'a aucune session : il faut se
     * reconnecter à tout ; un téléphone garde les comptes de son propriétaire, quelle que soit la main qui le tient.
     */
    public static CompoundTag of(CompoundTag all, ServerPlayer p) {
        return all.getCompound(key(p));
    }
}
