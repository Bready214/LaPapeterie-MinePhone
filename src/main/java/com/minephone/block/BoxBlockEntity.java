package com.minephone.block;

import com.minephone.MinePhone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Box internet : nom du réseau (SSID), clé Wi-Fi, identifiants d'administration (Admin / Admin par défaut),
 * et appareils connectés. {@code gen} change quand la clé change : les appareils doivent se reconnecter.
 */
public class BoxBlockEntity extends BlockEntity {
    /** Toutes les box chargées côté serveur (pour la recherche de réseaux). */
    public static final Set<GlobalPos> LOADED = ConcurrentHashMap.newKeySet();
    public static final int RANGE = 40;

    public String ssid = "", key = "", admin = "Admin", adminPass = "Admin";
    public int gen;
    /** Propriétaire (celui qui a posé la box) : lui seul peut lire l'étiquette. */
    public java.util.UUID owner;
    public ListTag clients = new ListTag();

    public BoxBlockEntity(BlockPos pos, BlockState state) {
        super(MinePhone.BOX_BE.get(), pos, state);
    }

    void init() {
        if (!ssid.isEmpty()) return;
        Random r = new Random();
        ssid = "MineBox-" + String.format("%04X", r.nextInt(0x10000));
        String chars = "abcdefghjkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        key = sb.toString();
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            init();
            LOADED.add(GlobalPos.of(level.dimension(), worldPosition));
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putString("ssid", ssid);
        t.putString("key", key);
        t.putString("admin", admin);
        t.putString("adminPass", adminPass);
        t.putInt("gen", gen);
        t.put("clients", clients);
        if (owner != null) t.putUUID("owner", owner);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        ssid = t.getString("ssid");
        key = t.getString("key");
        admin = t.contains("admin") ? t.getString("admin") : "Admin";
        adminPass = t.contains("adminPass") ? t.getString("adminPass") : "Admin";
        gen = t.getInt("gen");
        clients = t.getList("clients", 10);
        owner = t.hasUUID("owner") ? t.getUUID("owner") : null;
    }
}
