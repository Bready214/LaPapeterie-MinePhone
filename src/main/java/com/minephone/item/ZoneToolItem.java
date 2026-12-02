package com.minephone.item;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;

/**
 * Outil « Zone météo » (façon WorldEdit) : clic gauche sur un bloc = coin A, clic droit sur un bloc = coin B,
 * clic droit dans le vide = nommer la zone (ville, pays, température) et gérer les zones existantes.
 */
public class ZoneToolItem extends Item {
    public ZoneToolItem(Properties p) {
        super(p);
    }

    private static void set(ItemStack st, String k, BlockPos pos) {
        CompoundTag t = st.getOrCreateTag();
        t.putInt(k + "x", pos.getX());
        t.putInt(k + "z", pos.getZ());
        t.putBoolean(k, true);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        ItemStack st = player.getMainHandItem();
        if (st.getItem() == this) {
            set(st, "a", pos);
            if (!level.isClientSide) player.displayClientMessage(Component.literal("§bCoin A : " + pos.getX() + ", " + pos.getZ()), true);
        }
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (c.getPlayer() == null) return InteractionResult.PASS;
        set(c.getItemInHand(), "b", c.getClickedPos());
        if (!c.getLevel().isClientSide)
            c.getPlayer().displayClientMessage(Component.literal("§dCoin B : " + c.getClickedPos().getX() + ", " + c.getClickedPos().getZ()), true);
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (level.isClientSide)
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.ZoneToolScreen.open(st));
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack st, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("§7Clic gauche : coin A · Clic droit sur un bloc : coin B"));
        tip.add(Component.literal("§7Clic droit dans le vide : nommer la ville"));
        CompoundTag t = st.getTag();
        if (t != null && t.getBoolean("a")) tip.add(Component.literal("§bA : " + t.getInt("ax") + ", " + t.getInt("az")));
        if (t != null && t.getBoolean("b")) tip.add(Component.literal("§dB : " + t.getInt("bx") + ", " + t.getInt("bz")));
    }
}
