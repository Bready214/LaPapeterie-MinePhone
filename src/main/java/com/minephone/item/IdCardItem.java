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

/**
 * Carte nationale d'identité physique : copie des données Info.gouv + titulaire (UUID).
 * Clic droit : la montrer (s'affiche à l'écran).
 */
public class IdCardItem extends Item {
    public IdCardItem(Properties p) {
        super(p);
    }

    public static ItemStack create(UUID owner, CompoundTag id) {
        ItemStack s = new ItemStack(com.minephone.MinePhone.ID_CARD.get());
        CompoundTag t = id.copy();
        t.putUUID("owner", owner);
        s.getOrCreateTag().put("cni", t);
        s.setHoverName(Component.literal("Carte d'identité · " + id.getString("prenom") + " " + id.getString("nom"))
                .withStyle(s2 -> s2.withItalic(false)));
        return s;
    }

    public static CompoundTag data(ItemStack s) {
        return s.hasTag() ? s.getTag().getCompound("cni") : new CompoundTag();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) {
            CompoundTag d = data(s);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.IdCardScreen.open(d));
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        CompoundTag d = data(s);
        if (d.getString("nom").isEmpty()) {
            tip.add(Component.literal("Carte vierge").withStyle(ChatFormatting.GRAY));
            return;
        }
        tip.add(Component.literal(d.getString("nom") + " " + d.getString("prenom")).withStyle(ChatFormatting.WHITE));
        tip.add(Component.literal("Né(e) le " + d.getString("naissance") + " à " + d.getString("lieu")).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("N° " + d.getString("numero")).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Clic droit pour la montrer").withStyle(ChatFormatting.DARK_GRAY));
    }
}
