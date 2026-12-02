package com.fish_dan_.data_energistics.integration.magic.goety.transfer;

import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter.OrderedRecipe;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import com.Polarice3.Goety.common.crafting.CauldronRecipe;
import com.Polarice3.Goety.common.effects.brew.BrewEffectInstance;
import com.Polarice3.Goety.common.items.ModItems;
import com.Polarice3.Goety.compat.jei.WitchBrewJeiRecipe;
import com.Polarice3.Goety.utils.BrewUtils;
import com.Polarice3.Goety.utils.ModPotionUtil;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Converts Goety's viewer examples to the processing terminal's playable inputs and output sample. */
@NullMarked
public final class GoetyPatternTransfer {

    private GoetyPatternTransfer() {}

    public static @Nullable ResourceLocation recipeId(Object view) {
        return view instanceof WitchBrewJeiRecipe ? GoetyCauldronPattern.ITEM_BREW : null;
    }

    public static @Nullable OrderedRecipe orderedRecipe(Object viewerRecipe) {
        if (!(viewerRecipe instanceof WitchBrewJeiRecipe example)) return null;
        // The catalyst keeps its own slot even when it matches another input key.
        return new OrderedRecipe(
                ObjectList.of(new GenericStack(AEItemKey.of(Items.NETHER_WART), 1),
                        new GenericStack(AEItemKey.of(example.getCatalyst()), 1),
                        new GenericStack(AEItemKey.of(ModItems.CAULDRON_LADLE.get()), 1),
                        new GenericStack(AEItemKey.of(Items.GLASS_BOTTLE), GoetyCauldronPattern.BOTTLES_PER_BREW)),
                ObjectList.of(new GenericStack(AEItemKey.of(nativeSample(example)), GoetyCauldronPattern.BOTTLES_PER_BREW)));
    }

    public static @Nullable GenericStack output(Object viewerRecipe, RegistryAccess registries) {
        if (!(viewerRecipe instanceof CauldronRecipe recipe)) return null;
        // The server applies the stew effects of the selected flower during encoding.
        return GenericStack.fromItemStack(recipe.getResultItem(registries));
    }

    private static ItemStack nativeSample(WitchBrewJeiRecipe example) {
        var brew = example.getOutput().copy();
        var effects = ModPotionUtil.getCustomEffects(brew);
        var blockEffects = BrewUtils.getBrewEffects(brew).stream().map(GoetyPatternTransfer::nativeDuration).toList();
        BrewUtils.setCustomEffects(brew, effects, blockEffects);
        BrewUtils.setAreaOfEffect(brew, 0);
        BrewUtils.setLingering(brew, 0);
        BrewUtils.setQuaff(brew, 0);
        BrewUtils.setVelocity(brew, 0);
        BrewUtils.setAquatic(brew, false);
        BrewUtils.setFireProof(brew, false);
        CustomData.update(DataComponents.CUSTOM_DATA, brew, tag -> {
            tag.putInt("CustomPotionColor", BrewUtils.getColor(effects, blockEffects));
            tag.putBoolean("CustomBrew", true);
        });
        return brew;
    }

    private static BrewEffectInstance nativeDuration(BrewEffectInstance displayed) {
        var effect = displayed.getEffect();
        int duration = effect.isInstantenous() ? Math.max(1, effect.duration) : effect.duration;
        return new BrewEffectInstance(effect, duration, displayed.getAmplifier());
    }
}
