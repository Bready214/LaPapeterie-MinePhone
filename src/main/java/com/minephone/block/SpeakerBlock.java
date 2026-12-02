package com.minephone.block;

import com.minephone.MinePhone;
import com.minephone.server.ServerSpeaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Enceinte Bluetooth : clic droit pour l'allumer / l'éteindre ; un téléphone à 50 blocs peut s'y connecter. */
public class SpeakerBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;

    public SpeakerBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, ON);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Block.box(4, 0, 4, 12, 14, 12);
    }

    @Override
    public int getLightEmission(BlockState s, BlockGetter l, BlockPos p) {
        return s.getValue(ON) ? 4 : 0;
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            boolean on = !s.getValue(ON);
            level.setBlock(pos, s.setValue(ON, on), 3);
            level.playSound(null, pos, on ? SoundEvents.NOTE_BLOCK_CHIME.get() : SoundEvents.NOTE_BLOCK_BASS.get(), SoundSource.BLOCKS, 0.6f, on ? 1.6f : 0.7f);
            GlobalPos gp = GlobalPos.of(level.dimension(), pos.immutable());
            if (on) ServerSpeaker.on(sp.server, gp);
            else ServerSpeaker.off(sp.server, gp);
            sp.displayClientMessage(Component.literal(on ? "§bEnceinte allumée §7— connecte-toi en Bluetooth depuis ton téléphone"
                    : "§7Enceinte éteinte"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState ns, boolean moved) {
        if (!level.isClientSide && !ns.is(this) && level.getServer() != null)
            ServerSpeaker.off(level.getServer(), GlobalPos.of(level.dimension(), pos));
        super.onRemove(s, level, pos, ns, moved);
    }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide && s.getValue(ON) && level.getServer() != null) ServerSpeaker.on(level.getServer(), GlobalPos.of(level.dimension(), pos.immutable()));
        super.onPlace(s, level, pos, old, moved);
    }

    static {
        MinePhone.LOGGER.debug("SpeakerBlock chargé");
    }
}
