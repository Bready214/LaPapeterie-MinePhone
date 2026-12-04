package com.minephone.item;

import com.minephone.server.ServerPhone;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Un iPhone. Ses données vivent dans le NBT de l'objet :
 * pid (identifiant unique), sim {num}, set (réglages), apps (applis installées), notes.
 */
public class PhoneItem extends Item {
    public final String colorName;
    public final int color;

    public PhoneItem(Properties props, String colorName, int color) {
        super(props);
        this.colorName = colorName;
        this.color = color;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) ServerPhone.open(sp, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity e, int slot, boolean selected) {
        if (level.isClientSide || !(e instanceof ServerPlayer sp) || (level.getGameTime() + slot) % 10 != 0) return;
        var tag = stack.getTag();
        if (tag != null && tag.hasUUID("pid")) {
            // Copie d'un téléphone (clic molette en créatif) : même identifiant qu'un autre → nouvel appareil vierge.
            var id = tag.getUUID("pid");
            var inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack o = inv.getItem(i);
                if (o != stack && o.getItem() instanceof PhoneItem && o.hasTag() && o.getTag().hasUUID("pid") && o.getTag().getUUID("pid").equals(id)) {
                    stack.setTag(null);
                    break;
                }
            }
        }
        if (selected || sp.getOffhandItem() == stack) ServerPhone.equip(sp, stack);
    }

    /** Vue 3ᵉ personne : bras levé devant soi, téléphone tenu droit, écran tourné vers le visage. */
    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity e, InteractionHand hand, ItemStack stack) {
                return com.minephone.client.PhonePose.POSE;
            }

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.minephone.client.HeldPhoneScreen.renderer();
            }
        });
    }

    public static String number(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains("sim")) return "";
        return tag.getCompound("sim").getString("num");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("iPhone 16 Pro — " + colorName).withStyle(ChatFormatting.GRAY));
        String num = number(stack);
        if (num.isEmpty()) tip.add(Component.literal("Aucune carte SIM").withStyle(ChatFormatting.DARK_GRAY));
        else tip.add(Component.literal("SIM : " + SimCardItem.format(num)).withStyle(ChatFormatting.GREEN));
        tip.add(Component.literal("Clic droit ou touche Y pour l'utiliser").withStyle(ChatFormatting.DARK_GRAY));
    }
}
