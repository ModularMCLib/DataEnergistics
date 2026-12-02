package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.Polarice3.Goety.common.blocks.ModBlocks;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.Polarice3.Goety.config.BrewConfig;
import com.Polarice3.Goety.utils.BrewUtils;
import it.unimi.dsi.fastutil.objects.ObjectList;

/** A detached cauldron that uses Goety's item insertion and brew assembly on the server. */
final class GoetyBrewPreview extends BrewCauldronBlockEntity {

    private GoetyBrewPreview(ServerLevel level) {
        super(BlockPos.ZERO, ModBlocks.BREWING_CAULDRON.get().defaultBlockState());
        setLevel(level);
    }

    static ItemStack assemble(ServerLevel level, ObjectList<ItemStack> materials) {
        var preview = new GoetyBrewPreview(level);
        // The pattern already validated Nether Wart. Enter the state after activation without emitting particles.
        preview.mode = Mode.BREWING;
        preview.capacity = BrewConfig.InitialCapacity.get();
        if (preview.capacity <= 0 || preview.capacity > preview.getContainerSize()) return ItemStack.EMPTY;
        for (int index = 1; index < materials.size(); index++) {
            preview.mode = preview.insertItem(materials.get(index).copy());
            if (preview.mode != Mode.BREWING || preview.capacity > preview.getContainerSize()) return ItemStack.EMPTY;
        }
        var product = preview.getBrew();
        return BrewUtils.hasEffect(product) ? product : ItemStack.EMPTY;
    }

    @Override
    public Mode fail() {
        return Mode.FAILED;
    }

    @Override
    public void setColor(int color, boolean update) {
        this.liquidColor = color;
    }

    @Override
    public void markUpdated() {
        // The preview has no block to mark dirty or synchronize.
    }

    @Override
    public void discountCost() {
        // Witch poles and biomes affect the live soul cost only.
    }
}
