package com.fish_dan_.data_energistics.integration.magic.theurgy.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedBlockJob;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import com.klikli_dev.theurgy.content.apparatus.reformationarray.SulfuricFluxEmitterBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.salammoniactank.SalAmmoniacTankBlockEntity;
import com.klikli_dev.theurgy.content.recipe.ReformationRecipe;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Loads one counted recipe into the native apparatus and settles the actual items or fluid. */
@NullMarked
public final class TheurgyPackagedAdapter implements PackagedMachineAdapter {

    private final TheurgyMachineFamily family;
    private final ObjectSet<ResourceLocation> categories;
    private final ObjectSet<ResourceLocation> workstations;

    public TheurgyPackagedAdapter(TheurgyMachineFamily family) {
        this.family = family;
        this.categories = ObjectSet.of(family.category);
        this.workstations = ObjectSet.of(family.workstation);
    }

    @Override
    public ResourceLocation id() {
        return this.family.category;
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return this.categories;
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return this.workstations;
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return this.family.owns(TheurgyApparatus.loadedEntity(level, position));
    }

    private @Nullable Recipe<?> recipe(ServerLevel level, ResourceLocation recipeId) {
        var entry = level.getRecipeManager().byKey(recipeId).orElse(null);
        return entry != null && this.family.accepts(entry.value()) ? entry.value() : null;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack pattern) {
        var recipe = this.recipe(level, recipeId);
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (recipe == null || processing == null) return null;
        if (!(recipe instanceof ReformationRecipe reformation)) return pattern;

        var inputs = PackagedPatternEncoding.suppliedInputs(processing);
        var nativeInputs = TheurgyRecipeInputs.match(recipe, inputs, level.registryAccess());
        if (nativeInputs == null) {
            if (PackagedIngredientAssignment.matchCounted(TheurgyRecipeInputs.slots(recipe, false), inputs[0]) == null) return null;
            var choices = reformation.getTarget().getItems();
            if (choices.length == 0) return null;
            var expanded = new ObjectArrayList<@Nullable GenericStack>(processing.sparseInputs());
            if (expanded.size() >= 27) {
                int slot = expanded.indexOf(null);
                if (slot < 0) return null;
                expanded.set(slot, new GenericStack(AEItemKey.of(choices[0]), 1));
            } else {
                expanded.add(new GenericStack(AEItemKey.of(choices[0]), 1));
            }
            processing = new EncodedProcessingPattern(expanded, processing.sparseOutputs());
            nativeInputs = TheurgyRecipeInputs.match(recipe, PackagedPatternEncoding.suppliedInputs(processing), level.registryAccess());
            if (nativeInputs == null) return null;
        }

        var declared = new KeyCounter();
        var template = nativeInputs.items().getLast();
        declared.add(AEItemKey.of(template), template.getCount());
        var completed = new EncodedProcessingPattern(processing.sparseInputs(), ObjectList.of(nativeInputs.product()));
        var copy = pattern.copy();
        copy.set(AEComponents.ENCODED_PROCESSING_PATTERN, completed);
        return PackagedPatternEncoding.withReturns(copy, completed, nativeInputs.product().amount(), declared);
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        var entity = TheurgyApparatus.loadedEntity(level, position);
        var recipe = this.recipe(level, recipeId);
        if (recipe == null || entity == null || !this.family.owns(entity)) return null;

        var matched = TheurgyRecipeInputs.match(recipe, inputs, level.registryAccess());
        if (matched == null) return null;
        var apparatus = TheurgyApparatus.inspect(level, entity, matched.items().size());
        if (apparatus == null || apparatus.inputs().size() < matched.items().size()) return null;
        for (var slot : apparatus.inputs()) {
            if (!slot.stack().isEmpty()) return null;
        }

        var nativeTank = apparatus.reagentTank();
        if (nativeTank != null && (!nativeTank.isEmpty() || matched.fluid().getAmount() > nativeTank.getCapacity() || !matched.fluid().isEmpty() && !nativeTank.isFluidValid(matched.fluid()))) return null;

        var product = matched.product();
        var returns = new KeyCounter();
        returns.add(product.what(), product.amount());
        if (recipe instanceof ReformationRecipe reformation) {
            var emitter = (SulfuricFluxEmitterBlockEntity) entity;
            if (emitter.mercuryFluxStorage.getEnergyStored() < reformation.getMercuryFlux()) return null;
            var template = matched.items().getLast();
            returns.add(AEItemKey.of(template), template.getCount());
        }
        if (!PackagedOutputMatching.matches(pattern, returns)) return null;
        if (!canCollect(apparatus.output(), product)) return null;

        var plan = new CompoundTag();
        var deposits = new ListTag();
        for (int index = 0; index < matched.items().size(); index++) {
            var slot = apparatus.inputs().get(index);
            var stack = matched.items().get(index);
            if (stack.getCount() > slot.inventory().getSlotLimit(slot.slot())) return null;
            var deposit = new CompoundTag();
            deposit.putLong("position", slot.owner().getBlockPos().asLong());
            deposit.putInt("slot", slot.slot());
            deposit.put("stack", stack.save(level.registryAccess()));
            deposits.add(deposit);
        }
        plan.put("deposits", deposits);
        plan.put("reagent", matched.fluid().saveOptional(level.registryAccess()));
        plan.put("product", GenericStack.writeTag(level.registryAccess(), product));
        plan.putLongArray("positions", apparatus.positions().toLongArray());
        plan.putLong("output", apparatus.output().getBlockPos().asLong());
        return plan;
    }

    private static boolean canCollect(BlockEntity port, GenericStack product) {
        if (port instanceof SalAmmoniacTankBlockEntity tank) {
            var fluid = ((AEFluidKey) product.what()).toStack(Math.toIntExact(product.amount()));
            return tank.tank.isEmpty() && tank.tank.fill(fluid, FluidAction.SIMULATE) == fluid.getAmount();
        }
        var inventory = TheurgyApparatus.productItems(port);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        return LongArrayList.wrap(preparation.getLongArray("positions"));
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var plan = operation.progress();
        var level = operation.level();
        var controller = level.getBlockEntity(operation.position());
        if (controller == null || !this.family.owns(controller)) return false;
        if (!PackagedBlockJob.loaded(level, plan)) return false;
        if (!plan.getBoolean("started")) return start(operation, controller);

        var job = PackagedBlockJob.active(controller, level);
        if (job == null || !job.getBoolean("finished")) return false;
        if (!settle(operation, true)) return false;
        operation.complete();
        return true;
    }

    private static boolean start(PackagedMachineOperation operation, BlockEntity controller) {
        var level = operation.level();
        var plan = operation.progress();
        var deposits = plan.getList("deposits", Tag.TAG_COMPOUND);
        var apparatus = TheurgyApparatus.inspect(level, controller, deposits.size());
        if (apparatus == null || apparatus.inputs().size() < deposits.size() || !apparatus.positions().equals(LongArrayList.wrap(plan.getLongArray("positions")))) return false;
        if (!canCollect(apparatus.output(), readProduct(operation))) return false;
        var stacks = new ObjectArrayList<ItemStack>(deposits.size());
        for (int index = 0; index < deposits.size(); index++) {
            var slot = apparatus.inputs().get(index);
            var deposit = deposits.getCompound(index);
            if (slot.owner().getBlockPos().asLong() != deposit.getLong("position") || slot.slot() != deposit.getInt("slot") || !slot.stack().isEmpty()) return false;
            stacks.add(ItemStack.parse(level.registryAccess(), deposit.getCompound("stack")).orElseThrow());
        }
        var fluid = FluidStack.parseOptional(level.registryAccess(), plan.getCompound("reagent"));
        var tank = apparatus.reagentTank();
        if (tank != null && (!tank.isEmpty() || !fluid.isEmpty() && tank.fill(fluid, FluidAction.SIMULATE) != fluid.getAmount())) return false;

        for (long pos : plan.getLongArray("positions")) {
            var part = level.getBlockEntity(BlockPos.of(pos));
            if (part != null && part != controller) PackagedBlockJob.mark(part, operation);
        }
        var job = PackagedBlockJob.markController(controller, operation, apparatus.positions());
        plan.putBoolean("started", true);
        operation.changed();
        if (tank != null && !fluid.isEmpty()) {
            tank.setFluid(fluid);
            controller.setChanged();
            operation.delivered(AEFluidKey.of(fluid), fluid.getAmount());
        }
        for (int index = 0; index < stacks.size(); index++) {
            var stack = stacks.get(index);
            apparatus.inputs().get(index).place(stack);
            PackagedBlockJob.deliver(operation, stack);
        }
        job.putBoolean("ready", true);
        return true;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        if (!operation.progress().getBoolean("started")) return true;
        return PackagedBlockJob.loaded(operation.level(), operation.progress()) && settle(operation, false);
    }

    private static boolean settle(PackagedMachineOperation operation, boolean finishing) {
        var level = operation.level();
        var plan = operation.progress();
        var output = level.getBlockEntity(BlockPos.of(plan.getLong("output")));
        if (output != null && PackagedBlockJob.owns(output, operation.id())) {
            if (!collectProduct(operation, output, readProduct(operation), finishing) && finishing) return false;
        } else if (finishing) {
            return false;
        }

        var deposits = plan.getList("deposits", Tag.TAG_COMPOUND);
        for (int index = 0; index < deposits.size(); index++) {
            var deposit = deposits.getCompound(index);
            var owner = level.getBlockEntity(BlockPos.of(deposit.getLong("position")));
            if (owner == null || !PackagedBlockJob.owns(owner, operation.id())) continue;
            var inventory = TheurgyApparatus.input(owner);
            if (inventory == null) continue;
            int slot = deposit.getInt("slot");
            var supplied = ItemStack.parse(level.registryAccess(), deposit.getCompound("stack")).orElseThrow();
            if (ItemStack.isSameItemSameComponents(supplied, inventory.getStackInSlot(slot))) {
                PackagedBlockJob.collect(operation, inventory.extractItem(slot, supplied.getCount(), false));
            }
        }
        var controller = level.getBlockEntity(operation.position());
        if (controller != null && PackagedBlockJob.owns(controller, operation.id())) {
            var reagent = TheurgyApparatus.reagent(controller);
            if (reagent != null) {
                var supplied = FluidStack.parseOptional(level.registryAccess(), plan.getCompound("reagent"));
                if (!supplied.isEmpty()) {
                    var returned = reagent.drain(supplied, FluidAction.EXECUTE);
                    if (!returned.isEmpty()) operation.returned(AEFluidKey.of(returned), returned.getAmount());
                }
            }
        }
        for (long pos : plan.getLongArray("positions")) {
            var part = level.getBlockEntity(BlockPos.of(pos));
            if (part != null && PackagedBlockJob.owns(part, operation.id())) PackagedBlockJob.clear(part);
        }
        return true;
    }

    private static GenericStack readProduct(PackagedMachineOperation operation) {
        var product = GenericStack.readTag(operation.level().registryAccess(), operation.progress().getCompound("product"));
        if (product == null) throw new IllegalArgumentException("Invalid Theurgy output in saved job " + operation.id());
        return product;
    }

    private static boolean collectProduct(PackagedMachineOperation operation, BlockEntity output, GenericStack expected, boolean finishing) {
        if (output instanceof SalAmmoniacTankBlockEntity tank) {
            var product = ((AEFluidKey) expected.what()).toStack(Math.toIntExact(expected.amount()));
            if (finishing && tank.tank.drain(product, FluidAction.SIMULATE).getAmount() != product.getAmount()) return false;
            var extracted = tank.tank.drain(product, FluidAction.EXECUTE);
            if (extracted.isEmpty()) return false;
            operation.returned(AEFluidKey.of(extracted), extracted.getAmount());
            return extracted.getAmount() == product.getAmount();
        }
        var inventory = TheurgyApparatus.productItems(output);
        if (finishing) {
            long available = 0;
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                var stack = inventory.getStackInSlot(slot);
                if (!stack.isEmpty() && expected.what().equals(AEItemKey.of(stack))) available += stack.getCount();
            }
            if (available < expected.amount()) return false;
        }
        long collected = 0;
        for (int slot = 0; slot < inventory.getSlots() && collected < expected.amount(); slot++) {
            var stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || !expected.what().equals(AEItemKey.of(stack))) continue;
            var extracted = inventory.extractItem(slot, Math.toIntExact(expected.amount() - collected), false);
            PackagedBlockJob.collect(operation, extracted);
            collected += extracted.getCount();
        }
        return collected == expected.amount();
    }
}
