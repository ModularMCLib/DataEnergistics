package com.fish_dan_.data_energistics.integration.technology.extendedcrafting.packaged;

import appeng.api.stacks.GenericStack;

import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectList;

/** Server-thread access to a claimed compressor's native counted material buffer. */
public interface QuantumCompressionBuffer {

    /** Adds operation-owned material in unlimited mode. The input is an exact one-item template. */
    void dataEnergistics$bufferMaterial(ItemStack material, int count);

    /** Transfers the buffered materials and physical slots of a started operation during recovery. */
    ObjectList<GenericStack> dataEnergistics$drainOperation();
}
