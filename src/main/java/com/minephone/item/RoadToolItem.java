package com.minephone.item;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * Outil « Voirie » (administrateurs) : trace les rues du GPS.
 * <ul>
 *   <li>Clic droit sur la chaussée : ajoute un point (accroché au carrefour existant si on clique dessus).</li>
 *   <li>Clic gauche : retire le dernier point. Accroupi + clic gauche sur un point existant : le supprime.</li>
 *   <li>Clic droit dans le vide : fiche de la voie (nom, type, sens, péage, pont/tunnel) et liste des voies.</li>
 *   <li>Accroupi + clic droit dans le vide : efface le tracé en cours.</li>
 * </ul>
 */
public class RoadToolItem extends Item {
    public RoadToolItem(Properties p) {
        super(p);
    }

    public static ListTag points(ItemStack st) {
        return st.getTag() == null ? new ListTag() : st.getTag().getList("pts", Tag.TAG_COMPOUND);
    }

    private static boolean admin(Player p) {
        return p.hasPermissions(2);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        ItemStack st = player.getMainHandItem();
        if (st.getItem() != this || level.isClientSide || !admin(player)) return false;
        ListTag l = points(st);
        if (player.isShiftKeyDown()) {
            CompoundTag t = new CompoundTag();
            t.putString("a", "gps_road_delnode");
            t.putInt("x", pos.getX());
            t.putInt("y", pos.getY());
            t.putInt("z", pos.getZ());
            com.minephone.server.ServerRoads.handle((ServerPlayer) player, t);
        } else if (!l.isEmpty()) {
            l.remove(l.size() - 1);
            st.getOrCreateTag().put("pts", l);
            player.displayClientMessage(Component.literal("§eDernier point retiré (" + l.size() + " restant(s))"), true);
        }
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!c.getLevel().isClientSide) {
            if (!admin(p)) {
                p.displayClientMessage(Component.literal("§cOutil réservé aux administrateurs"), true);
                return InteractionResult.FAIL;
            }
            BlockPos pos = c.getClickedPos();
            String dim = c.getLevel().dimension().location().toString();
            BlockPos snap = com.minephone.server.ServerRoads.snap(((ServerPlayer) p).server, dim, pos);
            ListTag l = points(c.getItemInHand());
            BlockPos at = snap != null ? snap : pos;
            if (!l.isEmpty()) {
                CompoundTag last = l.getCompound(l.size() - 1);
                if (last.getInt("x") == at.getX() && last.getInt("y") == at.getY() && last.getInt("z") == at.getZ())
                    return InteractionResult.SUCCESS;
            }
            CompoundTag pt = new CompoundTag();
            pt.putInt("x", at.getX());
            pt.putInt("y", at.getY());
            pt.putInt("z", at.getZ());
            l.add(pt);
            c.getItemInHand().getOrCreateTag().put("pts", l);
            p.displayClientMessage(Component.literal("§bPoint " + l.size() + (snap != null ? " §a(raccordé au carrefour)" : "")
                    + " §7— clic droit dans le vide pour enregistrer"), true);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && st.getTag() != null) {
                st.getTag().remove("pts");
                player.displayClientMessage(Component.literal("§eTracé effacé"), true);
            }
        } else if (level.isClientSide)
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.minephone.client.RoadToolScreen.open(st));
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack st, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("§7Clic droit sur la route : ajouter un point"));
        tip.add(Component.literal("§7Clic gauche : retirer le dernier point"));
        tip.add(Component.literal("§7Accroupi + clic gauche : supprimer un point existant"));
        tip.add(Component.literal("§7Clic droit dans le vide : enregistrer / gérer les voies"));
        int n = points(st).size();
        if (n > 0) tip.add(Component.literal("§b" + n + " point(s) en cours"));
    }
}
