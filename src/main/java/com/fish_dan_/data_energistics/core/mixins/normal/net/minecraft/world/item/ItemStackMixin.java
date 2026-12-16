package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.PortableEnergyExpansion;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.protection.EquipmentMutation;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.protection.EquipmentProtection;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/** In-place stack mutations cannot bypass the guarded equipment list or return a duplicated rejected item. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @ModifyReturnValue(method = "isEnchantable", at = @At("RETURN"))
    private boolean dataEnergistics$allowExpansion(boolean original) {
        var stack = (ItemStack) (Object) this;
        return original || stack.has(DataComponents.ENCHANTMENTS) && stack.getTagEnchantments().isEmpty() && ExpansionEnchantment.supports(stack);
    }

    @ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
    private int dataEnergistics$expandToolDurability(int maximum) {
        return DurabilityConversion.expandedDurability((ItemStack) (Object) this, maximum);
    }

    @ModifyReturnValue(method = "getBarWidth", at = @At("RETURN"))
    private int dataEnergistics$syncExpandedEnergyBar(int width) {
        return PortableEnergyExpansion.barWidth((ItemStack) (Object) this, width);
    }

    @Inject(method = { "split", "copyAndClear" }, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$extract(CallbackInfoReturnable<ItemStack> cir) {
        if (EquipmentProtection.denyExtraction((ItemStack) (Object) this)) cir.setReturnValue(ItemStack.EMPTY);
    }

    @WrapMethod(method = "setCount")
    private void dataEnergistics$count(int count, Operation<Void> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (count < stack.getCount() && EquipmentProtection.denyExtraction(stack)) return;
        original.call(count);
    }

    @WrapMethod(method = "set")
    private <T> T dataEnergistics$contents(DataComponentType<T> type, @Nullable T value, Operation<T> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (EquipmentProtection.denyContents(stack, type, value)) return stack.get(type);
        if (type == DataComponents.DAMAGE && value instanceof Integer damage) {
            CraftingToolWear.recordDamage(stack, damage);
        }
        T previous = original.call(type, value);
        if (type == DataComponents.ENCHANTMENTS && previous instanceof ItemEnchantments enchantments) {
            ExpansionEnchantment.onEnchantmentsChanged(stack, enchantments);
            DurabilityConversion.onEnchantmentsChanged(stack, enchantments);
        }
        return previous;
    }

    @WrapMethod(method = "remove")
    private <T> T dataEnergistics$removeContents(DataComponentType<T> type, Operation<T> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (EquipmentProtection.denyContents(stack, type, null)) return stack.get(type);
        T previous = original.call(type);
        if (type == DataComponents.ENCHANTMENTS && previous instanceof ItemEnchantments enchantments) {
            ExpansionEnchantment.onEnchantmentsChanged(stack, enchantments);
            DurabilityConversion.onEnchantmentsChanged(stack, enchantments);
        }
        return previous;
    }

    @WrapMethod(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V")
    private void dataEnergistics$durability(int damage, ServerLevel level, @Nullable LivingEntity entity, Consumer<Item> onBreak, Operation<Void> original) {
        if (entity instanceof Player player) {
            try (var ignored = new EquipmentMutation(player)) {
                original.call(damage, level, entity, onBreak);
            }
        } else original.call(damage, level, entity, onBreak);
    }
}
