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
import java.util.UUID;

/** Permis de conduire physique (copie à la délivrance ; les points à jour sont sur l'ANTS). */
public class LicenseItem extends Item {
    public LicenseItem(Properties p) {
        super(p);
    }

    public static ItemStack create(UUID owner, CompoundTag pm) {
        ItemStack s = new ItemStack(com.minephone.MinePhone.LICENSE.get());
        CompoundTag t = pm.copy();
        t.remove("log");
        t.putUUID("owner", owner);
        s.getOrCreateTag().put("permis", t);
        s.setHoverName(Component.literal("Permis de conduire · " + pm.getString("prenom") + " " + pm.getString("nom"))
                .withStyle(st -> st.withItalic(false)));
        return s;
    }

    public static CompoundTag data(ItemStack s) {
        return s.hasTag() ? s.getTag().getCompound("permis") : new CompoundTag();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) {
            CompoundTag d = data(s);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.IdCardScreen.openLicense(d));
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        CompoundTag d = data(s);
        tip.add(Component.literal(d.getString("nom") + " " + d.getString("prenom")).withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("Catégorie B · N° " + d.getString("numero")).withStyle(ChatFormatting.GRAY));
        if (d.contains("valid") && !d.getBoolean("valid"))
            tip.add(Component.literal("PERMIS ANNULÉ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        else if (d.contains("points"))
            tip.add(Component.literal(d.getInt("points") + "/12 points").withStyle(ChatFormatting.GREEN));
    }
}
