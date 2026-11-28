package com.fish_dan_.data_energistics.core.mixins.normal.com.blakebr0.extendedcrafting.tileentity;

import com.fish_dan_.data_energistics.integration.technology.extendedcrafting.packaged.QuantumCompressionBuffer;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.world.item.ItemStack;

import com.blakebr0.extendedcrafting.tileentity.CompressorTileEntity;
import com.blakebr0.extendedcrafting.tileentity.CompressorTileEntity.MaterialInput;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Restriction(require = @Condition("extendedcrafting"))
@Mixin(value = CompressorTileEntity.class, remap = false)
abstract class PackagedCompressorBufferMixin implements QuantumCompressionBuffer {

    @Shadow
    private ItemStack materialStack;
    @Shadow
    private List<MaterialInput> inputs;
    @Shadow
    private int materialCount;
    @Shadow
    private int progress;

    @Override
    public void dataEnergistics$bufferMaterial(ItemStack material, int count) {
        int total = Math.addExact(this.materialCount, count);
        // Keep the native ItemStack template at one item and store the quantity in MaterialInput's persisted count.
        if (this.materialCount == 0) this.materialStack = material.copy();
        if (this.inputs.isEmpty()) {
            this.inputs.add(new MaterialInput(material.copy(), count));
        } else {
            MaterialInput input = this.inputs.getLast();
            if (this.inputs.size() != 1 || input.count != this.materialCount ||
                    !ItemStack.isSameItemSameComponents(input.stack, material))
                throw new IllegalStateException("Packaged compressor material buffer changed");
            input.count = total;
        }
        this.materialCount = total;
        ((CompressorTileEntity) (Object) this).setChangedFast();
    }

    @Override
    public ObjectList<GenericStack> dataEnergistics$drainOperation() {
        var tile = (CompressorTileEntity) (Object) this;
        var inventory = tile.getInventory();
        var assets = new ObjectArrayList<GenericStack>();
        for (var input : this.inputs) {
            if (input.count > 0) assets.add(new GenericStack(AEItemKey.of(input.stack), input.count));
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            var stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) assets.add(new GenericStack(AEItemKey.of(stack), stack.getCount()));
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        this.inputs.clear();
        this.materialStack = ItemStack.EMPTY;
        this.materialCount = 0;
        this.progress = 0;
        tile.setChangedFast();
        return assets;
    }
}
