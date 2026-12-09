package com.fish_dan_.data_energistics.common.item.decor;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.common.block.decor.DollVariant;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;

public final class DollItem extends Item {

    public DollItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        var contents = stack.get(DEDataComponents.DOLL_CONTENTS.get());
        if (contents != null && contents.appearance().skin().isPresent() && Data_Energistics.isClientThread()) {
            var cached = ClientDollSkins.name(contents.appearance().skin().orElseThrow());
            if (cached != null) return Component.literal(cached);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return place(new BlockPlaceContext(context));
    }

    static InteractionResult place(BlockPlaceContext context) {
        if (!context.canPlace()) return InteractionResult.FAIL;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.FAIL;

        var position = context.getClickedPos();
        var facing = context.getHorizontalDirection().getOpposite();
        ItemStack stack = context.getItemInHand();
        if (!player.mayUseItemAt(position, context.getClickedFace(), stack)) return InteractionResult.FAIL;

        DollContents contents = stack.get(DEDataComponents.DOLL_CONTENTS.get());
        if (contents == null) {
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            contents = DollContents.empty(DollSkinServer.legacy(player.serverLevel(), id, DollVariant.fromStack(stack)));
        }
        if (DollPlacement.spawn(player, position, facing, contents, false) == null) return InteractionResult.FAIL;

        stack.consume(1, player);
        return InteractionResult.CONSUME;
    }
}
