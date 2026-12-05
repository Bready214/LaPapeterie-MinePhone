package com.minephone.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;

/**
 * Outil « Adresses » (administrateurs) : clic droit sur une maison, une porte ou un commerce pour lui donner un
 * numéro dans une rue tracée à l'outil Voirie (numéro proposé selon le côté de la rue : pairs à droite).
 */
public class AddressToolItem extends Item {
    public AddressToolItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (c.getPlayer() == null) return InteractionResult.PASS;
        if (c.getLevel().isClientSide) {
            var pos = c.getClickedPos();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.AddressToolScreen.open(pos.getX(), pos.getY(), pos.getZ()));
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack st, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("§7Clic droit sur une maison ou une porte :"));
        tip.add(Component.literal("§7lui donner un numéro dans la rue la plus proche"));
    }
}
