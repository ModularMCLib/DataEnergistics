package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.npc;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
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
public abstract class EnchantmentBookTradeMixin {

    @WrapOperation(method = "getOffer",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/core/Registry;getRandomElementOf(Lnet/minecraft/tags/TagKey;Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private Optional<Holder<Enchantment>> dataEnergistics$biomeBook(Registry<Enchantment> registry, TagKey<Enchantment> tag,
                                                                    RandomSource random, Operation<Optional<Holder<Enchantment>>> original, Entity trader) {
        if (tag.equals(EnchantmentTags.TRADEABLE) && trader instanceof VillagerDataHolder villager) {
            var data = villager.getVillagerData();
            if (data.getProfession() == VillagerProfession.LIBRARIAN) {
                VillagerType type = data.getType();
                ResourceKey<Enchantment> key = type == VillagerType.SWAMP ? ExpansionEnchantment.KEY :
                        type == VillagerType.SAVANNA ? SplittingEnchantment.KEY : null;
                if (key != null) {
                    Holder<Enchantment> extra = registry.getHolder(key).orElse(null);
                    if (extra != null && random.nextInt(registry.getTag(tag).map(HolderSet::size).orElse(0) + 1) == 0) return Optional.of(extra);
                }
            }
        }
        return original.call(registry, tag, random);
    }
}
