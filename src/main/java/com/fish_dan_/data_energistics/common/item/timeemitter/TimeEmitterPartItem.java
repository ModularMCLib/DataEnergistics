package com.fish_dan_.data_energistics.common.item.timeemitter;

import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterPart;

import appeng.items.parts.PartItem;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class TimeEmitterPartItem extends PartItem<TimeEmitterPart> {

    public TimeEmitterPartItem(Properties properties) {
        super(properties, TimeEmitterPart.class, TimeEmitterPart::new);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.data_energistics.time_emitter.tip"));
    }
}
