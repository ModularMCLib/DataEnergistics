package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.npc;

import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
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
public abstract class SplittingBookTradeMixin {

    @WrapOperation(method = "getOffer",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;getRandomElementOf(Lnet/minecraft/tags/TagKey;Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private Optional<Holder<Enchantment>> dataEnergistics$savannaBook(Registry<Enchantment> registry, TagKey<Enchantment> tag,
                                                                      RandomSource random, Operation<Optional<Holder<Enchantment>>> original,
                                                                      Entity trader) {
        if (tag.equals(EnchantmentTags.TRADEABLE) && trader instanceof VillagerDataHolder villager && villager.getVillagerData().getProfession() == VillagerProfession.LIBRARIAN && villager.getVillagerData().getType() == VillagerType.SAVANNA) {
            var splitting = registry.getHolder(SplittingEnchantment.KEY);
            if (splitting.isPresent()) {
                int existingBooks = registry.getTag(tag).map(HolderSet::size).orElse(0);
                if (random.nextInt(existingBooks + 1) == 0) return Optional.of(splitting.get());
            }
        }
        return original.call(registry, tag, random);
    }
}
