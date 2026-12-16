package com.fish_dan_.data_energistics.common.item.decor;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

public final class DollItem extends BlockItem {

    public DollItem(Properties properties) {
        super(DEBlocks.DOLL.get(), properties);
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public Component getName(ItemStack stack) {
        var contents = stack.get(DEDataComponents.DOLL_CONTENTS.get());
        if (contents != null && contents.appearance().skin().isPresent() && Data_Energistics.isClientThread()) {
            var cached = ClientDollSkins.getName(contents.appearance().skin().orElseThrow());
            if (cached != null) return Component.literal(cached);
        }
        return super.getName(stack);
    }
}
