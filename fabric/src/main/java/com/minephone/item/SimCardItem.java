package com.minephone.item;

import com.minephone.server.PhoneData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Carte SIM : reçoit un numéro unique à 10 chiffres, un code PIN et un code PUK dès qu'elle est dans un inventaire. */
public class SimCardItem extends Item {
    public SimCardItem(Properties props) {
        super(props);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level instanceof ServerLevel sl && (stack.getTag() == null || !stack.getTag().contains("num"))) {
            PhoneData data = PhoneData.get(sl.getServer());
            stack.setTag(data.newSim());
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    public static String format(String num) {
        if (num == null || num.length() != 10) return num == null ? "" : num;
        return num.substring(0, 2) + " " + num.substring(2, 4) + " " + num.substring(4, 6) + " "
                + num.substring(6, 8) + " " + num.substring(8, 10);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains("num")) {
            tip.add(Component.literal("Carte neuve — activée dans ton inventaire").withStyle(ChatFormatting.GRAY));
            return;
        }
        tip.add(Component.literal("Numéro : " + format(tag.getString("num"))).withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("Code PIN : " + tag.getString("pin")).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Code PUK : " + tag.getString("puk")).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Insère-la depuis l'écran du téléphone").withStyle(ChatFormatting.DARK_GRAY));
    }
}
