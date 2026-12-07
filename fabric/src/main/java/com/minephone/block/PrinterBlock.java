package com.minephone.block;

import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Imprimante Wi-Fi : clic droit (propriétaire) pour la connecter à une box ; imprime depuis le PC ou le téléphone. */
public class PrinterBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final Set<GlobalPos> LOADED = ConcurrentHashMap.newKeySet();

    public PrinterBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(2, 0, 2, 14, 7, 14);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && placer instanceof Player p && level.getBlockEntity(pos) instanceof Entity be) {
            be.owner = p.getUUID();
            be.setChanged();
        }
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Entity be && player instanceof ServerPlayer sp) {
            if (be.owner == null) {
                be.owner = player.getUUID();
                be.setChanged();
            }
            if (!be.owner.equals(player.getUUID())) {
                player.displayClientMessage(Component.literal("Cette imprimante ne t'appartient pas"), true);
                return InteractionResult.CONSUME;
            }
            CompoundTag t = new CompoundTag();
            t.putString("a", "printer_open");
            t.putLong("pos", pos.asLong());
            t.putString("ssid", be.wifi.getString("ssid"));
            t.putBoolean("online", com.minephone.server.ServerWifi.printerBox(level, be) != null);
            Net.toPlayer(sp, t);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Données de l'imprimante : Wi-Fi (box + version de clé) et propriétaire. */
    public static class Entity extends BlockEntity {
        public CompoundTag wifi = new CompoundTag();
        public UUID owner;
        public int printed;

        public Entity(BlockPos pos, BlockState state) {
            super(com.minephone.MinePhone.PRINTER_BE.get(), pos, state);
        }

        @Override
        public void setLevel(net.minecraft.world.level.Level lv) {
            super.setLevel(lv);
            if (level != null && !level.isClientSide) LOADED.add(GlobalPos.of(level.dimension(), worldPosition));
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null && !level.isClientSide) LOADED.remove(GlobalPos.of(level.dimension(), worldPosition));
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            super.saveAdditional(t);
            t.put("wifi", wifi);
            if (owner != null) t.putUUID("owner", owner);
            t.putInt("printed", printed);
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            wifi = t.getCompound("wifi");
            owner = t.hasUUID("owner") ? t.getUUID("owner") : null;
            printed = t.getInt("printed");
        }
    }
}
