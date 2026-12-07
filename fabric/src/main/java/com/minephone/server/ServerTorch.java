package com.minephone.server;

import com.minephone.item.PhoneItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Lampe torche du téléphone : un bloc de lumière invisible suit le joueur tant qu'elle est allumée. */
public final class ServerTorch {
    private record Lit(ServerLevel level, BlockPos pos) {}

    private static final Map<UUID, Lit> ON = new HashMap<>();
    private static final Set<UUID> WANT = new HashSet<>();

    private ServerTorch() {}

    public static boolean on(UUID u) {
        return WANT.contains(u);
    }

    public static void toggle(ServerPlayer p) {
        set(p, !WANT.contains(p.getUUID()));
    }

    public static void set(ServerPlayer p, boolean on) {
        if (on) WANT.add(p.getUUID());
        else {
            WANT.remove(p.getUUID());
            clear(p.getUUID());
        }
        CompoundTag t = new CompoundTag();
        t.putBoolean("on", on);
        ServerPhone.send(p, "torch", t);
    }

    private static void clear(UUID u) {
        Lit l = ON.remove(u);
        if (l != null && l.level.getBlockState(l.pos).is(Blocks.LIGHT)) l.level.removeBlock(l.pos, false);
    }

    private static boolean hasPhone(ServerPlayer p) {
        for (var s : p.getInventory().items) if (s.getItem() instanceof PhoneItem) return true;
        return p.getOffhandItem().getItem() instanceof PhoneItem;
    }

    public static void tick(MinecraftServer s) {
        if (WANT.isEmpty() || s.getTickCount() % 2 != 0) return;
        for (UUID u : new ArrayList<>(WANT)) {
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (p == null || !hasPhone(p) || p.isSpectator()) {
                WANT.remove(u);
                clear(u);
                continue;
            }
            ServerLevel lv = p.serverLevel();
            // Un peu devant les yeux, là où le téléphone éclaire.
            BlockPos pos = BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(1.2)));
            if (!lv.getBlockState(pos).isAir() && !lv.getBlockState(pos).is(Blocks.LIGHT)) pos = BlockPos.containing(p.getEyePosition());
            Lit old = ON.get(u);
            if (old != null && old.level == lv && old.pos.equals(pos)) continue;
            clear(u);
            BlockState st = lv.getBlockState(pos);
            if (st.isAir()) {
                lv.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), 3);
                ON.put(u, new Lit(lv, pos));
            }
        }
    }

    public static void playerLeft(UUID u) {
        WANT.remove(u);
        clear(u);
    }

    public static void stopAll() {
        for (UUID u : new ArrayList<>(ON.keySet())) clear(u);
        WANT.clear();
    }
}
