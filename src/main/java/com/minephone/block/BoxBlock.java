package com.minephone.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Box internet. Clic droit : lit l'étiquette (nom du réseau et clé Wi-Fi). */
public class BoxBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public BoxBlock(Properties p) {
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
        Direction d = s.getValue(FACING);
        return d.getAxis() == Direction.Axis.Z ? Block.box(3, 0, 5, 13, 9, 11) : Block.box(5, 0, 3, 11, 9, 13);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide && placer instanceof Player p && level.getBlockEntity(pos) instanceof BoxBlockEntity be) {
            be.owner = p.getUUID();
            be.setChanged();
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoxBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BoxBlockEntity be) {
            be.init();
            if (be.owner == null) {
                be.owner = player.getUUID();
                be.setChanged();
            }
            if (!be.owner.equals(player.getUUID())) {
                player.displayClientMessage(Component.literal("Cette box ne t'appartient pas : demande la clé Wi-Fi à son propriétaire.")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            player.sendSystemMessage(Component.literal("── Étiquette de la box ──").withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(Component.literal("Réseau Wi-Fi : ").append(Component.literal(be.ssid).withStyle(ChatFormatting.AQUA)));
            player.sendSystemMessage(Component.literal("Clé Wi-Fi : ").append(Component.literal(be.key).withStyle(ChatFormatting.YELLOW)));
            player.sendSystemMessage(Component.literal("Configuration : http://192.1.1.18 (identifiant et mot de passe par défaut : Admin)")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
