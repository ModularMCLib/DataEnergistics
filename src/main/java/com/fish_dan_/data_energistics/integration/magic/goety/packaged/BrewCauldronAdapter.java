package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputContext;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRule;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRuleAdapter;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.reusable.PackagedReusableState;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntityAccess;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern.Pot;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity.Mode;
import com.Polarice3.Goety.common.items.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Runs a single pot with the exact native recipe or ordered item brew selected in the pattern. */
@NullMarked
public final class BrewCauldronAdapter implements PackagedMachineAdapter, ReusableInputRuleAdapter {

    private static final ObjectSet<ResourceLocation> TYPES = ObjectSet.of(GoetyCauldronPattern.ITEMS_RECIPE, GoetyCauldronPattern.BREWING_TYPE);

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("goety_witch_cauldron");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return TYPES;
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(ResourceLocation.fromNamespaceAndPath("goety", "witch_cauldron"));
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof BrewCauldronBlockEntity;
    }

    @Override
    public boolean supportsRecipe(ServerLevel level, BlockPos position, ResourceLocation recipeTypeId, ResourceLocation recipeId) {
        return acceptsType(recipeTypeId, recipeId) && recognizes(level, position);
    }

    private static boolean acceptsType(@Nullable ResourceLocation type, ResourceLocation recipe) {
        return (GoetyCauldronPattern.ITEM_BREW.equals(recipe) ? GoetyCauldronPattern.BREWING_TYPE : GoetyCauldronPattern.ITEMS_RECIPE).equals(type);
    }

    @Override
    public boolean supportsReusableInputs() {
        return true;
    }

    @Override
    public boolean mayMatch(IPatternDetails pattern, Optional<ResourceLocation> recipeId) {
        var type = pattern.getDefinition().get(DEDataComponents.PROCESSING_PATTERN_RECIPE_TYPE.get());
        return recipeId.isPresent() && acceptsType(type, recipeId.get());
    }

    @Override
    public Optional<ReusableInputRule> resolve(ReusableInputContext context) {
        if (context.target().providerScoped() || context.machineMode().filter(PackagedReusableState.MODE::equals).isEmpty() ||
                !mayMatch(context.pattern(), context.recipeId()) ||
                !(context.actualInput().what() instanceof AEItemKey key) || key.getItem() != ModItems.CAULDRON_LADLE.get() ||
                context.actualInput().amount() != 1)
            return Optional.empty();
        var inputs = new KeyCounter();
        for (var stack : context.exactInputsFast()) inputs.add(stack.what(), stack.amount());
        var recipeId = context.recipeId().orElseThrow();
        var pattern = context.pattern();
        var pot = plan(context.level(), recipeId, pattern, new KeyCounter[] { inputs });
        if (pot == null || inputs.get(key) != 1 || !key.equals(AEItemKey.of(pot.ladle()))) return Optional.empty();
        var product = expectedProduct(context.level(), recipeId, pattern, pot);
        // Reusable sessions hold the ladle between rounds, so it cannot also be an expected product.
        if (!PackagedOutputMatching.matchesWithAdditionalReturns(pattern, product, (long) product.getCount() * pot.servings(), pot.remainders())) {
            return Optional.empty();
        }
        return Optional.of(ReusableInputRule.unchanged(id(), 1L, key));
    }

    @Override
    public boolean derivesEncodingOutputs(ResourceLocation recipeType, ResourceLocation recipeId) {
        return GoetyCauldronPattern.BREWING_TYPE.equals(recipeType) && GoetyCauldronPattern.ITEM_BREW.equals(recipeId);
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack encodedPattern) {
        return GoetyCauldronPattern.completeEncoding(level, recipeId, encodedPattern);
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!level.isLoaded(position) || !(level.getBlockEntity(position) instanceof BrewCauldronBlockEntity cauldron) ||
                !GoetyCauldronJob.idle(cauldron))
            return null;
        var pot = plan(level, recipeId, pattern, inputs);
        if (pot == null) return null;
        var expected = expectedProduct(level, recipeId, pattern, pot);
        var returns = pot.remainders();
        returns.add(AEItemKey.of(pot.ladle()), 1);
        if (!PackagedOutputMatching.matchesWithAdditionalReturns(pattern, expected, (long) expected.getCount() * pot.servings(), returns)) return null;
        return pot.save(level, expected);
    }

    private static ItemStack expectedProduct(ServerLevel level, ResourceLocation recipeId, IPatternDetails pattern, Pot pot) {
        if (!GoetyCauldronPattern.ITEM_BREW.equals(recipeId)) {
            var recipe = GoetyCauldronPattern.fixedRecipe(level, recipeId);
            return recipe == null ? ItemStack.EMPTY : GoetyCauldronPattern.product(level, recipe, pot);
        }
        var processing = pattern.getDefinition().get(AEComponents.ENCODED_PROCESSING_PATTERN);
        var output = processing == null ? pattern.getPrimaryOutput() : GoetyCauldronPattern.firstOutput(processing);
        return output != null && output.what() instanceof AEItemKey key && GoetyCauldronPattern.isBrew(key) && output.amount() == pot.servings() ? key.toStack() : ItemStack.EMPTY;
    }

    private static @Nullable Pot plan(ServerLevel level, ResourceLocation id, IPatternDetails pattern, KeyCounter[] inputs) {
        if (GoetyCauldronPattern.ITEM_BREW.equals(id)) {
            var processing = pattern.getDefinition().get(AEComponents.ENCODED_PROCESSING_PATTERN);
            return processing == null ? null : GoetyCauldronPattern.brew(processing, inputs);
        }
        var recipe = GoetyCauldronPattern.fixedRecipe(level, id);
        return recipe == null ? null : GoetyCauldronPattern.fixed(recipe, inputs);
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        var position = operation.position();
        if (!(level.getBlockEntity(position) instanceof BrewCauldronBlockEntity cauldron)) return GoetyPackagedJob.reject(operation);
        var finished = GoetyCauldronJob.result(operation);
        if (finished != null) {
            var pot = Pot.load(operation);
            if (pot.servings() != finished.servings() || !ItemStack.matches(expected(operation), finished.product())) {
                return GoetyPackagedJob.reject(operation);
            }
            finished.collect(operation, pot);
            GoetyCauldronJob.reset(operation, cauldron, true);
            operation.complete();
            return true;
        }
        var recipe = GoetyCauldronPattern.fixedRecipe(level, operation.recipeId());
        if (recipe == null && !GoetyCauldronPattern.ITEM_BREW.equals(operation.recipeId())) return GoetyPackagedJob.reject(operation);
        if (GoetyPackagedJob.owns(cauldron, operation.id())) {
            if (cauldron.mode == Mode.CRAFTED || cauldron.mode == Mode.COMPLETED) {
                // The provider and cauldron can reload before the recovery journal reaches disk.
                cauldron.recipeId = null;
                cauldron.recipe = recipe;
                GoetyCauldronJob.recordCompletion(cauldron, level, operation.id());
                return true;
            }
            return cauldron.mode == Mode.FAILED && GoetyPackagedJob.reject(operation);
        }
        if (!GoetyCauldronJob.idle(cauldron) || GoetyCauldronJob.waterLevel(cauldron) != GoetyCauldronPattern.BOTTLES_PER_BREW ||
                !cauldron.isHeated() || !((BrewCauldronBlockEntityAccess) cauldron).dataEnergistics$hasHeatSource())
            return false;
        var pot = Pot.load(operation);
        var expected = expected(operation);
        if (recipe != null && (recipe.getLevelLeft() != pot.servings() ||
                !ItemStack.matches(expected, GoetyCauldronPattern.product(level, recipe, pot))))
            return GoetyPackagedJob.reject(operation);
        return GoetyCauldronJob.start(operation, cauldron, pot, recipe, expected);
    }

    private static ItemStack expected(PackagedMachineOperation operation) {
        return ItemStack.parse(operation.level().registryAccess(), operation.progress().getCompound("expected")).orElseThrow();
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        var level = operation.level();
        if (!level.isLoaded(operation.position())) return false;
        var owned = level.getBlockEntity(operation.position()) instanceof BrewCauldronBlockEntity cauldron &&
                GoetyPackagedJob.owns(cauldron, operation.id()) ? cauldron : null;
        GoetyCauldronJob.recover(operation, owned, Pot.load(operation));
        return true;
    }
}
