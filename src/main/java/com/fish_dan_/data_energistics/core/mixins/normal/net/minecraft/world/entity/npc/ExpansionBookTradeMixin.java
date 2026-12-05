package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.npc;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.enchantment.Enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(VillagerTrades.EnchantBookForEmeralds.class)
public abstract class ExpansionBookTradeMixin {

    @WrapOperation(method = "getOffer",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/core/Registry;getRandomElementOf(Lnet/minecraft/tags/TagKey;Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private Optional<Holder<Enchantment>> dataEnergistics$swampBook(Registry<Enchantment> registry, TagKey<Enchantment> tag,
                                                                    RandomSource random, Operation<Optional<Holder<Enchantment>>> original, Entity trader) {
        if (tag.equals(EnchantmentTags.TRADEABLE) && trader instanceof VillagerDataHolder villager && villager.getVillagerData().getProfession() == VillagerProfession.LIBRARIAN && villager.getVillagerData().getType() == VillagerType.SWAMP) {
            int vanillaCount = registry.getTag(tag).map(holders -> holders.size()).orElse(0);
            if (random.nextInt(vanillaCount + 1) == 0) {
                var expansion = registry.getHolder(ExpansionEnchantment.KEY);
                if (expansion.isPresent()) return Optional.of(expansion.get());
            }
        }
        return original.call(registry, tag, random);
    }
}
