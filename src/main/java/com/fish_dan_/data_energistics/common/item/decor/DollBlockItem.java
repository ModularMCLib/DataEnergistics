package com.fish_dan_.data_energistics.common.item.decor;

import com.fish_dan_.data_energistics.common.block.decor.DollVariant;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Placement adapter for item IDs retained to load existing worlds. */
public final class DollBlockItem extends BlockItem {

    public DollBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        return DollItem.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, lines, tooltipFlag);
        if (DollVariant.fromStack(stack) == 5) lines.add(Component.translatable("item.data_energistics.fish_dan_variant_5.tooltip"));
    }
}
