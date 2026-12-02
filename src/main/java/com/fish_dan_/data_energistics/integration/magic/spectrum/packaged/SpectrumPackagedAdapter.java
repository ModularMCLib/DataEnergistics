package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedRecipeAuthorization;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedBlockJob;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedDispatchState;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedEntityCapture;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.blocks.item_bowl.ItemBowlBlockEntity;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.dynamic.HardcorePlayerRevivalRecipe;
import de.dafuqs.spectrum.registries.SpectrumDataComponentTypes;
import de.dafuqs.spectrum.registries.SpectrumMultiblocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Packages physical inventories, while Spectrum owns the recipe tick, unlocked effects, and result. */
@NullMarked
public final class SpectrumPackagedAdapter implements PackagedMachineAdapter, PackagedRecipeAuthorization {

    private static final Rotation[] ROTATIONS = Rotation.values();
    private final SpectrumWorkshop workshop;

    public SpectrumPackagedAdapter(SpectrumWorkshop workshop) {
        this.workshop = workshop;
    }

    @Override
    public ResourceLocation id() {
        return this.workshop.id;
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return this.workshop.categories;
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return this.workshop.workstations;
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && this.workshop.owns(level.getBlockEntity(position));
    }

    @Override
    public @Nullable CompoundTag authorize(ServerPlayer player, ResourceLocation recipeId) {
        return SpectrumRecipeAuthorization.authorize(player, recipeId);
    }

    @Override
    public boolean authorized(ServerLevel level, ResourceLocation recipeId, @Nullable CompoundTag proof) {
        return SpectrumRecipeAuthorization.authorized(level, recipeId, proof);
    }

    private @Nullable Recipe<?> recipe(ServerLevel level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        if (holder == null) return null;
        var recipe = holder.value();
        if (!this.workshop.accepts(recipe) || recipe instanceof HardcorePlayerRevivalRecipe) return null;
        // Pedestal upgrades replace the workstation in-world and produce no item.
        if (recipe instanceof PedestalRecipe && PedestalRecipe.getUpgradedPedestalVariantForOutput(
                recipe.getResultItem(level.registryAccess())) != null)
            return null;
        return recipe;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation id, ItemStack pattern) {
        var encoded = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (encoded == null) return null;
        var recipe = this.recipe(level, id);
        if (recipe == null) return null;

        var inputs = new ObjectArrayList<@Nullable GenericStack>(encoded.sparseInputs().size());
        for (var input : encoded.sparseInputs()) {
            if (input != null && this.workshop == SpectrumWorkshop.ENCHANTER && input.what() instanceof AEItemKey key && key.toStack().has(SpectrumDataComponentTypes.HIDE_USAGE_TOOLTIP)) continue;
            if (input != null && input.what() instanceof AEFluidKey && recipe instanceof FusionShrineRecipe) {
                input = new GenericStack(input.what(), FluidType.BUCKET_VOLUME);
            }
            inputs.add(input);
        }
        if (recipe instanceof EnchantmentUpgradeRecipe upgrade) return encodeUpgrade(level, pattern, encoded, upgrade, inputs);

        var counts = PackagedPatternEncoding.suppliedInputs(new EncodedProcessingPattern(inputs, encoded.sparseOutputs()))[0];
        if (recipe instanceof FusionShrineRecipe fusion && fusionFluid(fusion, counts) == null) return null;
        var materials = SpectrumRecipeMaterials.match(recipe, counts, level.registryAccess());
        if (materials == null) return null;
        return withNativeReturns(pattern, inputs, recipe, materials);
    }

    private static @Nullable ItemStack encodeUpgrade(ServerLevel level, ItemStack pattern, EncodedProcessingPattern original,
                                                     EnchantmentUpgradeRecipe recipe, ObjectList<@Nullable GenericStack> inputs) {
        var encoded = new EncodedProcessingPattern(inputs, original.sparseOutputs());
        var matched = SpectrumRecipeMaterials.match(recipe, PackagedPatternEncoding.suppliedInputs(encoded)[0], level.registryAccess());
        if (matched == null) {
            // The Spectrum viewer exposes all source levels simultaneously.
            GenericStack selected = null;
            int selectedLevel = 0;
            for (var input : inputs) {
                if (input != null && input.what() instanceof AEItemKey item) {
                    int sourceLevel = SpectrumRecipeMaterials.sourceLevel(recipe, item.toStack());
                    if (sourceLevel > 0 && sourceLevel < recipe.getLevelCap()) {
                        selected = input;
                        selectedLevel = sourceLevel;
                        break;
                    }
                }
            }
            if (selected == null) return null;
            var levelData = recipe.getForSourceLevel(selectedLevel);
            var ingredient = levelData.ingredient();
            AEItemKey chosen = null;
            for (var input : inputs) {
                if (input != null && input.what() instanceof AEItemKey key && ingredient.test(key.toStack())) {
                    chosen = key;
                    break;
                }
            }
            if (chosen == null) return null;
            inputs.clear();
            inputs.add(new GenericStack(selected.what(), 1));
            inputs.add(new GenericStack(chosen, recipe.getRequiredItemCountForSourceLevel(selectedLevel)));
            encoded = new EncodedProcessingPattern(inputs, original.sparseOutputs());
            matched = SpectrumRecipeMaterials.match(recipe, PackagedPatternEncoding.suppliedInputs(encoded)[0], level.registryAccess());
            if (matched == null) return null;
        }
        return withNativeReturns(pattern, encoded.sparseInputs(), recipe, matched);
    }

    private static @Nullable ItemStack withNativeReturns(ItemStack pattern, List<@Nullable GenericStack> inputs,
                                                         Recipe<?> recipe, SpectrumRecipeMaterials materials) {
        var product = materials.product();
        var encoded = new EncodedProcessingPattern(inputs, ObjectList.of(new GenericStack(AEItemKey.of(product), product.getCount())));
        var result = pattern.copy();
        result.set(AEComponents.ENCODED_PROCESSING_PATTERN, encoded);
        return PackagedPatternEncoding.withReturns(result, encoded, product.getCount(), remainders(recipe, materials.items()));
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] supplied) {
        var entity = level.getBlockEntity(position);
        if (!(entity instanceof Container inventory) || !this.workshop.owns(entity) || !validationAreaLoaded(level, position)) return null;
        var recipe = this.recipe(level, recipeId);
        if (recipe == null) return null;
        var counts = new KeyCounter();
        for (var group : supplied) counts.addAll(group);

        Rotation rotation = Rotation.NONE;
        if (entity instanceof SpiritInstillerBlockEntity spirit) {
            var current = validInstillerRotation(level, spirit);
            if (current == null) return null;
            rotation = current;
        }
        if (entity instanceof EnchanterBlockEntity && !SpectrumMultiblocks.get(SpectrumMultiblocks.ENCHANTER)
                .validate(level, position.below(3), Rotation.NONE))
            return null;
        var parts = inventories(level, entity, inventory, rotation);
        if (parts == null) return null;
        int localSlots = parts.size() == 1 ? inventory.getContainerSize() : 1;
        for (int slot = 0; slot < localSlots; slot++) {
            if (!inventory.getItem(slot).isEmpty()) return null;
        }
        for (int index = 1; index < parts.size(); index++) {
            if (!parts.get(index).inventory().getItem(0).isEmpty()) return null;
        }

        var fluid = FluidStack.EMPTY;
        if (recipe instanceof FusionShrineRecipe fusion) {
            var suppliedFluid = fusionFluid(fusion, counts);
            if (suppliedFluid == null || !readyShrine((FusionShrineBlockEntity) entity, fusion, level, suppliedFluid)) return null;
            fluid = suppliedFluid;
        }

        var materials = SpectrumRecipeMaterials.match(recipe, counts, level.registryAccess());
        if (materials == null) return null;
        var returns = remainders(recipe, materials.items());
        if (!PackagedOutputMatching.matchesWithAdditionalReturns(pattern, materials.product(), materials.product().getCount(), returns)) return null;
        if (materials.experience() > 0 && !hasExperience(inventory, materials.experience())) return null;

        var result = new CompoundTag();
        result.putInt("rotation", rotation.ordinal());
        if (!fluid.isEmpty()) result.put("fluid", fluid.save(level.registryAccess()));
        var deposits = new ListTag();
        for (int index = 0; index < materials.items().size(); index++) {
            int positionIndex = materials.slots().getInt(index);
            int slot = parts.size() == 1 ? positionIndex : 0;
            if (parts.size() != 1 && positionIndex >= parts.size()) return null;
            var part = parts.get(parts.size() == 1 ? 0 : positionIndex);
            var stack = materials.items().get(index);
            if (slot >= part.inventory().getContainerSize() || stack.getCount() > part.inventory().getMaxStackSize(stack)) return null;
            var deposit = new CompoundTag();
            deposit.putLong("position", part.entity().getBlockPos().asLong());
            deposit.putInt("slot", slot);
            deposit.put("stack", stack.save(level.registryAccess()));
            deposits.add(deposit);
        }
        result.put("deposits", deposits);
        result.putInt("experience", materials.experience());
        result.putBoolean("requires_overenchant", materials.overenchant());
        var reserved = new LongLinkedOpenHashSet();
        for (var part : parts) reserved.add(part.entity().getBlockPos().asLong());
        result.putLongArray("positions", reserved.toLongArray());
        return result;
    }

    private static boolean hasExperience(Container inventory, int needed) {
        var carrier = inventory.getItem(1);
        return carrier.getItem() instanceof ExperienceStorageItem && ExperienceStorageItem.getStoredExperience(carrier) >= needed;
    }

    private static @Nullable FluidStack fusionFluid(FusionShrineRecipe recipe, KeyCounter counts) {
        AEFluidKey key = null;
        for (var entry : counts) {
            if (!(entry.getKey() instanceof AEFluidKey fluid)) continue;
            if (key != null || entry.getLongValue() != FluidType.BUCKET_VOLUME || recipe.getFluid().isEmpty()) return null;
            key = fluid;
        }
        if (key == null) return FluidStack.EMPTY;
        var fluid = key.toStack(FluidType.BUCKET_VOLUME);
        if (!recipe.getFluid().test(fluid)) return null;
        counts.remove(key, FluidType.BUCKET_VOLUME);
        counts.removeZeros();
        return fluid;
    }

    private static boolean readyShrine(FusionShrineBlockEntity shrine, FusionShrineRecipe recipe, ServerLevel level, FluidStack supplied) {
        var tank = shrine.getTank();
        boolean fluidReady = supplied.isEmpty() ? recipe.getFluid().test(tank.getFluid()) && (recipe.getFluid().isEmpty() || tank.getFluidAmount() == tank.getCapacity()) : tank.isEmpty() && tank.fill(supplied, FluidAction.SIMULATE) == supplied.getAmount();
        var pos = shrine.getBlockPos();
        return fluidReady && recipe.areConditionMetCurrently(level, pos) && shrineHasSkyAccess(level, pos) && SpectrumMultiblocks.get(SpectrumMultiblocks.FUSION_SHRINE).validate(level, pos.below(), Rotation.NONE);
    }

    private static boolean shrineHasSkyAccess(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos.above()).isAir()) return false;
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        var cursor = pos.mutable();
        for (int y = pos.getY() + 2; y <= surface; y++) {
            cursor.setY(y);
            if (!level.getBlockState(cursor).propagatesSkylightDown(level, cursor)) return false;
        }
        return true;
    }

    private static KeyCounter remainders(Recipe<?> recipe, ObjectList<ItemStack> items) {
        var returns = new KeyCounter();
        if (recipe instanceof PedestalRecipe pedestal && pedestal.skipRecipeRemainders()) return returns;
        int first = recipe instanceof SpiritInstillerRecipe || recipe instanceof EnchanterRecipe || recipe instanceof EnchantmentUpgradeRecipe ? 1 : 0;
        for (int i = first; i < items.size(); i++) {
            var stack = items.get(i);
            var remainder = stack.getCraftingRemainingItem();
            if (!remainder.isEmpty()) returns.add(AEItemKey.of(remainder), (long) remainder.getCount() * stack.getCount());
        }
        return returns;
    }

    private static @Nullable Rotation validInstillerRotation(ServerLevel level, SpiritInstillerBlockEntity spirit) {
        var rotation = spirit.getMultiblockRotation();
        for (int i = 0; i < ROTATIONS.length; i++) {
            if (SpectrumNativeCrafting.validInstiller(level, spirit.getBlockPos(), rotation)) return rotation;
            rotation = ROTATIONS[(rotation.ordinal() + 1) % ROTATIONS.length];
        }
        return null;
    }

    private static @Nullable ObjectList<Part> inventories(ServerLevel level, BlockEntity entity, Container inventory, Rotation rotation) {
        var parts = new ObjectArrayList<Part>();
        parts.add(new Part(entity, inventory));
        var position = entity.getBlockPos();
        switch (entity) {
            case SpiritInstillerBlockEntity ignored -> {
                var left = rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180 ? Direction.WEST : Direction.SOUTH;
                var bowls = position.above();
                if (!addBowl(parts, level, bowls.relative(left, 2)) || !addBowl(parts, level, bowls.relative(left.getOpposite(), 2))) return null;
            }
            case EnchanterBlockEntity ignored -> {
                for (int index = 0; index < 8; index++) {
                    if (!addBowl(parts, level, position.offset(EnchanterBlockEntity.getItemBowlPositionOffset(index, 0, false)))) return null;
                }
            }
            default -> {}
        }
        return parts;
    }

    private static boolean addBowl(ObjectList<Part> parts, ServerLevel level, BlockPos position) {
        if (!(level.getBlockEntity(position) instanceof ItemBowlBlockEntity bowl)) return false;
        parts.add(new Part(bowl, bowl));
        return true;
    }

    static boolean validationAreaLoaded(ServerLevel level, BlockPos position) {
        int minX = SectionPos.blockToSectionCoord(position.getX() - 8);
        int minZ = SectionPos.blockToSectionCoord(position.getZ() - 8);
        var chunks = level.getChunkSource();
        return chunks.hasChunk(minX, minZ) && chunks.hasChunk(minX + 1, minZ) && chunks.hasChunk(minX, minZ + 1) && chunks.hasChunk(minX + 1, minZ + 1);
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        return LongArrayList.wrap(preparation.getLongArray("positions"));
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        var plan = operation.progress();
        var entity = level.getBlockEntity(operation.position());
        if (!(entity instanceof Container inventory) || !this.workshop.owns(entity) || !PackagedBlockJob.loaded(level, plan)) return false;
        if (!plan.getBoolean("started")) return this.start(operation, entity, inventory);

        var job = PackagedBlockJob.active(entity, level);
        if (job == null || !job.getBoolean("finished")) return false;
        settle(operation);
        operation.complete();
        return true;
    }

    private boolean start(PackagedMachineOperation operation, BlockEntity entity, Container inventory) {
        var level = operation.level();
        var plan = operation.progress();
        var proof = plan.getCompound(PackagedDispatchState.RECIPE_AUTHORIZATION);
        if (!this.authorized(level, operation.recipeId(), proof) || plan.getBoolean("requires_overenchant") && !proof.getBoolean("overenchant")) return false;
        int experience = plan.getInt("experience");
        if (experience > 0 && !hasExperience(inventory, experience)) return false;
        var positions = plan.getLongArray("positions");
        var parts = new Long2ObjectOpenHashMap<BlockEntity>(positions.length);
        for (long position : positions) {
            if (!(level.getBlockEntity(BlockPos.of(position)) instanceof Container part)) return false;
            parts.put(position, (BlockEntity) part);
        }
        var deposits = plan.getList("deposits", Tag.TAG_COMPOUND);
        var placed = new ObjectArrayList<Placement>(deposits.size());
        for (int index = 0; index < deposits.size(); index++) {
            var deposit = deposits.getCompound(index);
            int slot = deposit.getInt("slot");
            if (!(parts.get(deposit.getLong("position")) instanceof Container container) || slot < 0 || slot >= container.getContainerSize() || !container.getItem(slot).isEmpty()) return false;
            placed.add(new Placement(container, slot, ItemStack.parse(level.registryAccess(), deposit.getCompound("stack")).orElseThrow()));
        }

        var fluid = FluidStack.parseOptional(level.registryAccess(), plan.getCompound("fluid"));
        if (entity instanceof FusionShrineBlockEntity shrine) {
            if (!(this.recipe(level, operation.recipeId()) instanceof FusionShrineRecipe recipe) || !readyShrine(shrine, recipe, level, fluid)) return false;
        }
        if (entity instanceof SpiritInstillerBlockEntity spirit) {
            int index = plan.getInt("rotation");
            if (index < 0 || index >= ROTATIONS.length) throw new IllegalArgumentException("Invalid Spirit Instiller rotation in saved job " + operation.id());
            var rotation = ROTATIONS[index];
            if (!SpectrumNativeCrafting.validInstiller(level, entity.getBlockPos(), rotation)) return false;
            spirit.setMultiblockRotation(rotation);
        }
        for (var part : parts.values()) {
            if (part != entity) PackagedBlockJob.mark(part, operation);
        }
        var job = PackagedBlockJob.markController(entity, operation, LongArrayList.wrap(positions));
        job.putBoolean("overenchant", proof.getBoolean("overenchant"));
        job.putInt("experience", experience);

        plan.putBoolean("started", true);
        operation.changed();
        if (!fluid.isEmpty()) {
            var shrine = (FusionShrineBlockEntity) entity;
            shrine.getTank().setFluid(fluid);
            operation.delivered(AEFluidKey.of(fluid), fluid.getAmount());
        }
        for (var placement : placed) {
            placement.inventory().setItem(placement.slot(), placement.stack());
            placement.inventory().setChanged();
            PackagedBlockJob.deliver(operation, placement.stack());
        }
        inventoryChanged(entity);
        job.putBoolean("ready", true);
        return true;
    }

    private static void inventoryChanged(BlockEntity entity) {
        switch (entity) {
            case PedestalBlockEntity pedestal -> pedestal.inventoryChanged();
            case FusionShrineBlockEntity shrine -> shrine.inventoryChanged();
            case SpiritInstillerBlockEntity instiller -> instiller.inventoryChanged();
            case EnchanterBlockEntity enchanter -> enchanter.inventoryChanged();
            case ItemBowlBlockEntity bowl -> bowl.inventoryChanged();
            default -> throw new IllegalArgumentException("Unknown Spectrum workshop part " + entity.getType());
        }
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        var plan = operation.progress();
        if (plan.getBoolean("started")) {
            if (!PackagedBlockJob.loaded(operation.level(), plan)) return false;
            settle(operation);
        }
        return true;
    }

    private static void settle(PackagedMachineOperation operation) {
        var level = operation.level();
        var controller = operation.position();
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(8),
                item -> PackagedEntityCapture.ownedBy(item, operation.id()))) {
            PackagedBlockJob.collect(operation, drop.getItem());
            drop.discard();
        }

        var plan = operation.progress();
        for (long position : plan.getLongArray("positions")) {
            var part = level.getBlockEntity(BlockPos.of(position));
            if (!(part instanceof Container container) || !PackagedBlockJob.owns(part, operation.id())) continue;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (part instanceof EnchanterBlockEntity && slot == 1) continue;
                var stack = container.removeItemNoUpdate(slot);
                // The Instiller mirrors its two bowls into these slots for native matching.
                if (!(part instanceof SpiritInstillerBlockEntity) || slot == 0) PackagedBlockJob.collect(operation, stack);
            }
            if (part instanceof FusionShrineBlockEntity shrine) {
                var supplied = FluidStack.parseOptional(level.registryAccess(), plan.getCompound("fluid"));
                if (!supplied.isEmpty()) {
                    var returned = shrine.getTank().drain(supplied, FluidAction.EXECUTE);
                    if (!returned.isEmpty()) operation.returned(AEFluidKey.of(returned), returned.getAmount());
                }
            }
            inventoryChanged(part);
            PackagedBlockJob.clear(part);
        }
    }

    private record Part(BlockEntity entity, Container inventory) {}

    private record Placement(Container inventory, int slot, ItemStack stack) {}
}
