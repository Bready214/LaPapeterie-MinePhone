package com.minephone.block;

import com.minephone.MinePhone;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Réglages et fichiers de l'ordinateur (fond d'écran, luminosité, notes…), gardés dans le bloc. */
public class ComputerBlockEntity extends BlockEntity {
    public CompoundTag data = new CompoundTag();

    public ComputerBlockEntity(BlockPos pos, BlockState state) {
        super(MinePhone.COMPUTER_BE.get(), pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("pc", data);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        data = t.getCompound("pc");
    }
}
