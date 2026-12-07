package com.minephone.block;

import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Ordinateur portable. Clic droit : ouvre le capot et allume l'OS.
 * Accroupi + clic droit : ferme (ou ouvre) le capot.
 */
public class ComputerBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public enum Kind { LAPTOP }

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public final Kind kind;

    public ComputerBlock(Properties props, Kind kind) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        double top = s.getValue(OPEN) ? 10 : 1.6;
        return switch (s.getValue(FACING)) {
            case SOUTH -> Block.box(2, 0, 3, 14, top, 12);
            case EAST -> Block.box(3, 0, 2, 12, top, 14);
            case WEST -> Block.box(4, 0, 2, 13, top, 14);
            default -> Block.box(2, 0, 4, 14, top, 13);
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ComputerBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        boolean open = state.getValue(OPEN);
        if (player.isShiftKeyDown()) {
            level.setBlock(pos, state.setValue(OPEN, !open), 3);
            level.playSound(null, pos, open ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.WOODEN_TRAPDOOR_OPEN,
                    SoundSource.BLOCKS, 0.4f, 1.6f);
            return InteractionResult.CONSUME;
        }
        if (!open) {
            level.setBlock(pos, state.setValue(OPEN, true), 3);
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.6f);
        }
        if (level.getBlockEntity(pos) instanceof ComputerBlockEntity be && player instanceof ServerPlayer sp) {
            // Le premier joueur qui pose et ouvre l'ordinateur en devient le propriétaire ; chaque PC a sa mémoire.
            if (!be.data.hasUUID("owner")) {
                be.data.putUUID("owner", sp.getUUID());
                be.data.putString("ownerName", com.minephone.compat.Names.of(sp));
                be.setChanged();
            }
            com.minephone.server.Devices.usePc(sp, pos.asLong());
            CompoundTag t = new CompoundTag();
            t.putString("a", "pc_open");
            t.putLong("pos", pos.asLong());
            t.put("set", be.data.copy());
            t.putBoolean("laptop", true);
            t.putBoolean("tower", true);
            var box = com.minephone.server.ServerWifi.pcBox(level, be);
            t.putBoolean("online", box != null);
            t.putString("ssid", box == null ? "" : box.ssid);
            Net.toPlayer(sp, t);
        }
        return InteractionResult.CONSUME;
    }
}
