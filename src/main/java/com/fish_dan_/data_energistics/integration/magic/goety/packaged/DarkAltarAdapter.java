package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedRecipeAuthorization;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedDispatchState;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedEntityCapture;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply.GoetyExperienceSupply;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.DarkAltarBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.PedestalBlockEntity;
import com.Polarice3.Goety.common.crafting.RitualRecipe;
import com.Polarice3.Goety.common.research.Research;
import com.Polarice3.Goety.common.research.ResearchList;
import com.Polarice3.Goety.common.ritual.CraftItemRitual;
import com.Polarice3.Goety.common.ritual.EnchantItemRitual;
import com.Polarice3.Goety.common.ritual.LocateRitual;
import com.Polarice3.Goety.common.ritual.RitualRequirements;
import com.Polarice3.Goety.config.MainConfig;
import com.Polarice3.Goety.utils.SEHelper;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Starts a native Goety Dark Altar ritual and lets Goety charge its soul cage and timing. */
public final class DarkAltarAdapter implements PackagedMachineAdapter, PackagedRecipeAuthorization {

    public static final String COMPLETED_OPERATION = "data_energistics_goety_completed_operation";
    private static final ResourceLocation TYPE = Data_Energistics.id("goety:ritual");

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("goety_dark_altar");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof DarkAltarBlockEntity;
    }

    @Override
    public @Nullable CompoundTag authorize(ServerPlayer player, ResourceLocation recipeId) {
        var holder = player.serverLevel().getRecipeManager().byKey(recipeId).orElse(null);
        if (holder == null || !(holder.value() instanceof RitualRecipe ritual)) return null;
        var research = requiredResearch(ritual);
        if (research == null || !SEHelper.hasResearch(player, research)) return null;
        var proof = new CompoundTag();
        proof.putUUID("player", player.getUUID());
        proof.putString("goety_research", research.getId());
        return proof;
    }

    @Override
    public boolean authorized(ServerLevel level, ResourceLocation recipeId, @Nullable CompoundTag proof) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        return holder != null && holder.value() instanceof RitualRecipe ritual && authorized(ritual, proof);
    }

    private static boolean authorized(RitualRecipe recipe, @Nullable CompoundTag proof) {
        var research = requiredResearch(recipe);
        return research == null || proof != null && proof.hasUUID("player") && research.getId().equals(proof.getString("goety_research"));
    }

    private static @Nullable Research requiredResearch(RitualRecipe recipe) {
        String id = recipe.getResearch();
        if (id == null) return null;
        if (id.contains(ResearchList.FORBIDDEN.getId())) {
            return MainConfig.LichScrollRequirement.get() ? ResearchList.FORBIDDEN : null;
        }
        return ResearchList.getResearch(id);
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack encodedPattern) {
        var holder = level.getRecipeManager().byKey(recipeId);
        var processing = encodedPattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder.isEmpty() || !(holder.get().value() instanceof RitualRecipe recipe) || processing == null) return null;
        if (recipe.isSummoning() || recipe.isConversion() || !itemRitual(recipe)) return encodedPattern;
        var assigned = assign(recipe, PackagedPatternEncoding.suppliedInputs(processing));
        if (assigned == null) return null;
        var returns = PackagedPatternEncoding.returnedItems(assigned.subList(1, assigned.size()).stream()
                .map(ItemStack::getCraftingRemainingItem).toList(), 1);
        ItemStack product = recipe.getResultItem(level.registryAccess());
        long amount = product.isEmpty() ? processing.sparseOutputs().stream().filter(stack -> stack != null)
                .findFirst().map(GenericStack::amount).orElse(0L) : product.getCount();
        return PackagedPatternEncoding.withReturns(encodedPattern, processing, amount, returns);
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face,
                                         ResourceLocation recipeId, IPatternDetails pattern, KeyCounter[] inputs) {
        if (!recognizes(level, position) || !(level.getBlockEntity(position) instanceof DarkAltarBlockEntity altar) || altar.getCurrentRitualRecipe() != null || !altar.itemStackHandler.getStackInSlot(0).isEmpty()) return null;
        var holder = level.getRecipeManager().byKey(recipeId);
        if (holder.isEmpty() || !(holder.get().value() instanceof RitualRecipe recipe)) return null;
        if (recipe.isSummoning() || recipe.isConversion() || !itemRitual(recipe)) return null;
        var assigned = assign(recipe, inputs);
        if (assigned == null) return null;
        ItemStack activation = assigned.getFirst();
        var materials = assigned.subList(1, assigned.size());
        ObjectList<PedestalBlockEntity> pedestals = emptyPedestals(recipe, level, position);
        if (pedestals.size() < materials.size()) return null;
        ListTag ingredients = new ListTag();
        for (int index = 0; index < materials.size(); index++) {
            var entry = new CompoundTag();
            entry.put("stack", materials.get(index).saveOptional(level.registryAccess()));
            entry.putLong("position", pedestals.get(index).getBlockPos().asLong());
            ingredients.add(entry);
        }
        if (!(level.getBlockEntity(position.below()) instanceof CursedCageBlockEntity cage) || cage.getItem().isEmpty()) return null;
        if (!RitualRequirements.getProperStructure(recipe.getCraftType(), altar, position, level)) return null;
        ItemStack result = declaredPrimary(pattern);
        if (result.isEmpty() || !plausibleResult(level, recipe, activation, result)) return null;
        ItemStack product = recipe.getResultItem(level.registryAccess());
        if (recipe.getRitual() instanceof CraftItemRitual && !product.isEmpty()) result = result.copyWithCount(product.getCount());
        var returns = PackagedPatternEncoding.returnedItems(materials.stream().map(ItemStack::getCraftingRemainingItem).toList(), 1);
        if (!PackagedOutputMatching.matchesWithAdditionalReturns(pattern, result, result.getCount(), returns)) return null;
        var progress = new CompoundTag();
        progress.put("activation", activation.save(level.registryAccess()));
        progress.put("ingredients", ingredients);
        progress.put("result", result.save(level.registryAccess()));
        return progress;
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        var positions = new LongArrayList();
        positions.add(position.asLong());
        positions.add(position.below().asLong());
        ListTag ingredients = preparation.getList("ingredients", Tag.TAG_COMPOUND);
        for (int index = 0; index < ingredients.size(); index++) {
            positions.add(ingredients.getCompound(index).getLong("position"));
        }
        return positions;
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        if (!recognizes(operation.level(), operation.position()) || !(operation.level().getBlockEntity(operation.position()) instanceof DarkAltarBlockEntity altar)) return false;
        CompoundTag progress = operation.progress();
        if (!progress.getBoolean("started")) {
            RitualRecipe recipe = recipe(operation);
            if (!authorized(recipe, progress.getCompound(PackagedDispatchState.RECIPE_AUTHORIZATION))) return false;
            if (altar.getCurrentRitualRecipe() != null || !altar.itemStackHandler.getStackInSlot(0).isEmpty()) return false;
            ItemStack activation = read(operation, "activation");
            ServerPlayer player = ritualPlayer(operation);
            if (!validResources(operation, altar, recipe, activation, player)) return false;
            AEItemKey activationKey = AEItemKey.of(activation);
            ListTag list = progress.getList("ingredients", Tag.TAG_COMPOUND);
            int delivered = progress.getInt("ingredients_delivered");
            var required = new KeyCounter();
            required.add(activationKey, activation.getCount());
            for (int index = 0; index < list.size(); index++) {
                ItemStack ingredient = ItemStack.parseOptional(operation.level().registryAccess(), list.getCompound(index).getCompound("stack"));
                BlockPos pedestalPosition = BlockPos.of(list.getCompound(index).getLong("position"));
                if (!(operation.level().getBlockEntity(pedestalPosition) instanceof PedestalBlockEntity pedestal)) return false;
                if (index < delivered) {
                    if (!ItemStack.matches(ingredient, pedestal.itemStackHandler.getStackInSlot(0))) return false;
                } else {
                    if (!pedestal.itemStackHandler.getStackInSlot(0).isEmpty()) return false;
                    required.add(AEItemKey.of(ingredient), ingredient.getCount());
                }
            }
            for (var entry : required) if (operation.available(entry.getKey()).compareTo(BigInteger.valueOf(entry.getLongValue())) < 0) return false;
            if (recipe.getRitual() instanceof EnchantItemRitual enchant && !GoetyExperienceSupply.ensureExperience(
                    operation.level(), operation.position(), enchant, activation, player, altar.experienceTaken)) {
                return false;
            }
            for (int index = delivered; index < list.size(); index++) {
                ItemStack ingredient = ItemStack.parseOptional(operation.level().registryAccess(), list.getCompound(index).getCompound("stack"));
                PedestalBlockEntity pedestal = (PedestalBlockEntity) operation.level().getBlockEntity(
                        BlockPos.of(list.getCompound(index).getLong("position")));
                try {
                    ItemStack rejected = pedestal.itemStackHandler.insertItem(0, ingredient.copy(), false);
                    if (!rejected.isEmpty()) throw new IllegalStateException("Goety pedestal insertion changed after validation");
                } finally {
                    if (ItemStack.matches(ingredient, pedestal.itemStackHandler.getStackInSlot(0))) {
                        operation.delivered(AEItemKey.of(ingredient), ingredient.getCount());
                        progress.putInt("ingredients_delivered", index + 1);
                        operation.changed();
                    }
                }
            }
            if (!recipe.getRitual().isValid(operation.level(), operation.position(), altar, player, activation, recipe.getIngredients())) return false;
            var journal = PackagedRecoveryJournal.get(operation.level());
            var evidence = journal.read(operation.id());
            evidence.putBoolean("observed", true);
            journal.write(operation.id(), evidence);
            try {
                altar.startRitual(player, activation.copy(), recipe, operation.recipeId());
            } finally {
                if (ItemStack.matches(activation, altar.itemStackHandler.getStackInSlot(0))) {
                    operation.delivered(activationKey, activation.getCount());
                    progress.putBoolean("started", true);
                    operation.changed();
                }
            }
            if (!operation.recipeId().equals(altar.currentRitualRecipeId)) throw new IllegalStateException("Goety altar failed to retain the selected ritual");
            return true;
        }
        if (altar.getCurrentRitualRecipe() != null) {
            if (!operation.recipeId().equals(altar.currentRitualRecipeId)) throw new IllegalStateException("Another Goety ritual replaced the packaged operation");
            if (altar.castingPlayer == null && profile(operation.id()).getId().equals(altar.castingPlayerId)) {
                altar.castingPlayer = FakePlayerFactory.get(operation.level(), profile(operation.id()));
                altar.castingPlayer.setPos(operation.position().getX() + 0.5, operation.position().getY() + 1, operation.position().getZ() + 0.5);
            }
            return false;
        }
        CompoundTag nativeState = altar.getPersistentData();
        if (!nativeState.hasUUID(COMPLETED_OPERATION) || !operation.id().equals(nativeState.getUUID(COMPLETED_OPERATION))) return false;
        if (!PackagedOutputMatching.matches(operation, read(operation, "result"), altar.itemStackHandler.getStackInSlot(0))) return false;
        ItemStack slot = altar.itemStackHandler.getStackInSlot(0);
        if (!slot.isEmpty()) {
            ItemStack extracted = altar.itemStackHandler.extractItem(0, slot.getCount(), false);
            operation.returned(AEItemKey.of(extracted), extracted.getCount());
        }
        for (ItemEntity entity : ownedEntities(operation)) {
            ItemStack stack = entity.getItem().copy();
            entity.discard();
            operation.returned(AEItemKey.of(stack), stack.getCount());
        }
        nativeState.remove(COMPLETED_OPERATION);
        altar.setChanged();
        operation.complete();
        return true;
    }

    private static ServerPlayer ritualPlayer(PackagedMachineOperation operation) {
        var player = FakePlayerFactory.get(operation.level(), profile(operation.id()));
        player.setPos(operation.position().getX() + 0.5, operation.position().getY() + 1, operation.position().getZ() + 0.5);
        return player;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        for (long packedPosition : occupiedPositions(operation.level(), operation.position(), operation.progress())) {
            BlockPos position = BlockPos.of(packedPosition);
            if (!operation.level().isLoaded(position)) return false;
        }
        CompoundTag progress = operation.progress();
        var ledger = PackagedRecoveryJournal.get(operation.level());
        if (!progress.getBoolean("recovery_inspected")) {
            if (operation.level().getBlockEntity(operation.position()) instanceof DarkAltarBlockEntity altar) {
                if (altar.getPersistentData().hasUUID(COMPLETED_OPERATION) && operation.id().equals(altar.getPersistentData().getUUID(COMPLETED_OPERATION))) {
                    var evidence = ledger.read(operation.id());
                    evidence.putBoolean("observed", true);
                    evidence.putBoolean("completed", true);
                    ledger.write(operation.id(), evidence);
                }
                altar.clearRitual();
                altar.getPersistentData().remove(COMPLETED_OPERATION);
                altar.setChanged();
            }
            progress.putBoolean("recovery_inspected", true);
            operation.changed();
        }
        if (!progress.getBoolean("recovery_collected")) {
            if (progress.getBoolean("started") && operation.level().getBlockEntity(operation.position()) instanceof DarkAltarBlockEntity altar) {
                ItemStack stack = altar.itemStackHandler.extractItem(0, altar.itemStackHandler.getStackInSlot(0).getCount(), false);
                if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
            }
            ListTag ingredients = progress.getList("ingredients", Tag.TAG_COMPOUND);
            int count = progress.getBoolean("started") ? ingredients.size() : progress.getInt("ingredients_delivered");
            for (int index = 0; index < count; index++) {
                BlockPos position = BlockPos.of(ingredients.getCompound(index).getLong("position"));
                if (operation.level().getBlockEntity(position) instanceof PedestalBlockEntity pedestal) {
                    ItemStack stack = pedestal.itemStackHandler.extractItem(0, pedestal.itemStackHandler.getStackInSlot(0).getCount(), false);
                    if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
                }
            }
            progress.putBoolean("recovery_collected", true);
            operation.changed();
        }
        for (ItemEntity entity : ownedEntities(operation)) {
            ItemStack stack = entity.getItem().copy();
            entity.discard();
            operation.returned(AEItemKey.of(stack), stack.getCount());
        }
        var evidence = ledger.read(operation.id());
        if (progress.getBoolean("started") && !evidence.getBoolean("observed")) {
            throw new IllegalStateException("Started Dark Altar operation has no consumption evidence");
        }
        if (!evidence.getBoolean("completed")) {
            ListTag consumed = evidence.getList("consumed", Tag.TAG_COMPOUND);
            int cursor = evidence.getInt("refunded");
            if (cursor < 0 || cursor > consumed.size()) throw new IllegalStateException("Invalid Goety native refund cursor");
            for (int index = cursor; index < consumed.size(); index++) {
                CompoundTag receipt = consumed.getCompound(index);
                if (receipt.getBoolean("refund_input")) {
                    ItemStack stack = ItemStack.parse(operation.level().registryAccess(), receipt.getCompound("input")).orElseThrow();
                    operation.returned(AEItemKey.of(stack), stack.getCount());
                }
                evidence.putInt("refunded", index + 1);
                ledger.write(operation.id(), evidence);
            }
        }
        operation.changed();
        return true;
    }

    private static boolean validResources(PackagedMachineOperation operation, DarkAltarBlockEntity altar, RitualRecipe recipe,
                                          ItemStack activation, ServerPlayer player) {
        if (!(operation.level().getBlockEntity(operation.position().below()) instanceof CursedCageBlockEntity cage) || cage.getItem().isEmpty()) return false;
        if (cage.getSouls() <= 0 || cage.getSouls() < recipe.getSoulCost()) return false;
        if (!RitualRequirements.getProperStructure(recipe.getCraftType(), player, altar, operation.position(), operation.level())) return false;
        if (recipe.getRitual() instanceof EnchantItemRitual enchant) {
            return MainConfig.RitualEnchants.get() && enchant.compatibleEnchant(activation);
        }
        return true;
    }

    private static List<ItemEntity> ownedEntities(PackagedMachineOperation operation) {
        return operation.level().getEntitiesOfClass(ItemEntity.class, new AABB(operation.position()).inflate(16),
                entity -> PackagedEntityCapture.ownedBy(entity, operation.id()));
    }

    private static RitualRecipe recipe(PackagedMachineOperation operation) {
        var holder = operation.level().getRecipeManager().byKey(operation.recipeId());
        if (holder.isEmpty() || !(holder.get().value() instanceof RitualRecipe recipe)) {
            throw new IllegalStateException("Goety ritual recipe changed after preparation");
        }
        return recipe;
    }

    private static ObjectList<PedestalBlockEntity> emptyPedestals(RitualRecipe recipe, ServerLevel level, BlockPos position) {
        var result = new ObjectArrayList<PedestalBlockEntity>();
        for (PedestalBlockEntity pedestal : recipe.getRitual().getPedestals(level, position)) {
            if (!level.isLoaded(pedestal.getBlockPos()) || !pedestal.itemStackHandler.getStackInSlot(0).isEmpty()) return ObjectList.of();
            result.add(pedestal);
        }
        return result;
    }

    private static boolean itemRitual(RitualRecipe recipe) {
        return recipe.getRitual() instanceof CraftItemRitual || recipe.getRitual() instanceof EnchantItemRitual || recipe.getRitual() instanceof LocateRitual;
    }

    private static boolean plausibleResult(ServerLevel level, RitualRecipe recipe, ItemStack activation, ItemStack result) {
        if (recipe.getRitual() instanceof EnchantItemRitual) return result.is(activation.getItem()) || activation.getItem() instanceof BookItem;
        ItemStack declared = recipe.getResultItem(level.registryAccess());
        return declared.isEmpty() || result.is(declared.getItem());
    }

    private static ItemStack declaredPrimary(IPatternDetails pattern) {
        if (pattern.getOutputs().isEmpty()) return ItemStack.EMPTY;
        GenericStack output = pattern.getOutputs().getFirst();
        if (!(output.what() instanceof AEItemKey key) || output.amount() <= 0 || output.amount() > Integer.MAX_VALUE) return ItemStack.EMPTY;
        return key.toStack((int) output.amount());
    }

    private static @Nullable ObjectList<ItemStack> assign(RitualRecipe recipe, KeyCounter[] supplied) {
        var roles = new ObjectArrayList<Ingredient>();
        roles.add(recipe.getActivationItem());
        roles.addAll(recipe.getIngredients());
        return PackagedIngredientAssignment.match(roles, supplied);
    }

    private static GameProfile profile(UUID operation) {
        return new GameProfile(UUID.nameUUIDFromBytes(("goety:" + operation).getBytes(StandardCharsets.UTF_8)), "[DE Goety]");
    }

    private static ItemStack read(PackagedMachineOperation operation, String key) {
        return ItemStack.parse(operation.level().registryAccess(), operation.progress().getCompound(key)).orElseThrow();
    }
}
