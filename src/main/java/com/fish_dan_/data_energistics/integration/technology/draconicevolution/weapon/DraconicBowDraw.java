package com.fish_dan_.data_energistics.integration.technology.draconicevolution.weapon;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.entities.AutoFireEntity;
import com.brandon3055.draconicevolution.items.equipment.ModularBow;

public final class DraconicBowDraw {

    private DraconicBowDraw() {}

    public static boolean isModularBow(ItemStack stack) {
        return stack.getItem() instanceof ModularBow;
    }

    public static boolean canRelease(Player player, ItemStack bow, int drawnTicks) {
        if (drawnTicks < ModularBow.getChargeTicks(bow, player.registryAccess())) return false;

        // The installed Auto Fire module also restarts the draw after firing.
        try (var host = DECapabilities.getHost(bow)) {
            return host.getEntitiesByType(ModuleTypes.AUTO_FIRE).map(AutoFireEntity.class::cast).noneMatch(AutoFireEntity::getAutoFireEnabled);
        }
    }
}
