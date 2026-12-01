package com.minephone.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Impression : feuille de texte ou photo (clic droit pour la regarder). */
public class PrintedItem extends Item {
    private final boolean photo;

    public PrintedItem(Properties p, boolean photo) {
        super(p);
        this.photo = photo;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) {
            CompoundTag d = s.getOrCreateTag().copy();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.PrintScreen.open(d, photo));
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        CompoundTag t = s.getOrCreateTag();
        if (!t.getString("title").isEmpty()) tip.add(Component.literal(t.getString("title")).withStyle(ChatFormatting.GRAY));
        if (!t.getString("from").isEmpty()) tip.add(Component.literal("Imprimé par " + t.getString("from")).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Clic droit pour regarder").withStyle(ChatFormatting.DARK_GRAY));
    }
}
