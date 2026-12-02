package com.fish_dan_.data_energistics.integration.magic.theurgy.packaged;

import com.fish_dan_.data_energistics.core.mixins.normal.com.klikli_dev.theurgy.SulfuricFluxEmitterAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import com.klikli_dev.theurgy.content.apparatus.calcinationoven.CalcinationOvenBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.digestionvat.DigestionVatBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.distiller.DistillerBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.fermentationvat.FermentationVatBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorMercuryVesselBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorSaltVesselBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorSulfurVesselBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.liquefactioncauldron.LiquefactionCauldronBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.ReformationResultPedestalBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.ReformationSourcePedestalBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.ReformationTargetPedestalBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.SulfuricFluxEmitterBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.salammoniacaccumulator.SalAmmoniacAccumulatorBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.salammoniactank.SalAmmoniacTankBlockEntity;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Identifies real input, tank, and output ports without changing a native multiblock. */
@NullMarked
record TheurgyApparatus(BlockEntity controller, ObjectList<InputSlot> inputs, BlockEntity output,
                        @Nullable FluidTank reagentTank) {

    static @Nullable TheurgyApparatus inspect(ServerLevel level, BlockEntity controller, int itemSlots) {
        return switch (controller) {
            case IncubatorBlockEntity incubator -> incubation(level, incubator);
            case SulfuricFluxEmitterBlockEntity emitter -> reformation(level, emitter, itemSlots - 1);
            case SalAmmoniacAccumulatorBlockEntity accumulator -> {
                var below = accumulator.getBlockPos().below();
                if (loadedEntity(level, below) instanceof SalAmmoniacTankBlockEntity tank) {
                    yield new TheurgyApparatus(accumulator, slots(accumulator, accumulator.inventory), tank, accumulator.waterTank);
                }
                yield null;
            }
            default -> {
                var inventory = input(controller);
                yield inventory == null ? null : new TheurgyApparatus(controller, slots(controller, inventory), controller, reagent(controller));
            }
        };
    }

    static @Nullable BlockEntity loadedEntity(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
    }

    private static @Nullable TheurgyApparatus incubation(ServerLevel level, IncubatorBlockEntity core) {
        var mercury = core.mercuryVessel;
        var salt = core.saltVessel;
        var sulfur = core.sulfurVessel;
        if (!core.isValidMultiblock || !live(level, mercury) || !live(level, salt) || !live(level, sulfur)) return null;
        return new TheurgyApparatus(core, ObjectList.of(new InputSlot(mercury, mercury.inputInventory, 0),
                new InputSlot(salt, salt.inputInventory, 0), new InputSlot(sulfur, sulfur.inputInventory, 0)), core, null);
    }

    private static boolean live(ServerLevel level, @Nullable BlockEntity entity) {
        return entity != null && loadedEntity(level, entity.getBlockPos()) == entity;
    }

    private static @Nullable TheurgyApparatus reformation(ServerLevel level, SulfuricFluxEmitterBlockEntity emitter, int sourceCount) {
        var access = (SulfuricFluxEmitterAccess) emitter;
        var target = access.dataEnergistics$target();
        var result = access.dataEnergistics$result();
        var sources = access.dataEnergistics$sources();
        if (!emitter.isValidMultiblock || target == null || result == null || sourceCount < 1 || sources.size() < sourceCount || !(loadedEntity(level, target.getBlockPos()) instanceof ReformationTargetPedestalBlockEntity template) || !(loadedEntity(level, result.getBlockPos()) instanceof ReformationResultPedestalBlockEntity product)) return null;

        var inputs = new ObjectArrayList<InputSlot>(sources.size() + 1);
        var unique = new LongLinkedOpenHashSet();
        for (var point : sources) {
            if (!unique.add(point.getBlockPos().asLong()) || !(loadedEntity(level, point.getBlockPos()) instanceof ReformationSourcePedestalBlockEntity source)) return null;
            inputs.add(new InputSlot(source, source.inputInventory, 0));
        }
        inputs.add(sourceCount, new InputSlot(template, template.inputInventory, 0));
        return new TheurgyApparatus(emitter, inputs, product, null);
    }

    LongList positions() {
        var positions = new LongLinkedOpenHashSet();
        positions.add(this.controller.getBlockPos().asLong());
        for (var slot : this.inputs) positions.add(slot.owner().getBlockPos().asLong());
        positions.add(this.output.getBlockPos().asLong());
        return new LongArrayList(positions);
    }

    private static ObjectList<InputSlot> slots(BlockEntity entity, IItemHandlerModifiable inventory) {
        var slots = new ObjectArrayList<InputSlot>(inventory.getSlots());
        for (int index = 0; index < inventory.getSlots(); index++) slots.add(new InputSlot(entity, inventory, index));
        return slots;
    }

    static @Nullable IItemHandlerModifiable input(BlockEntity entity) {
        return switch (entity) {
            case CalcinationOvenBlockEntity oven -> oven.storageBehaviour.inputInventory;
            case DistillerBlockEntity distiller -> distiller.storageBehaviour.inputInventory;
            case LiquefactionCauldronBlockEntity cauldron -> cauldron.storageBehaviour.inputInventory;
            case DigestionVatBlockEntity digestion -> digestion.storageBehaviour.inputInventory;
            case FermentationVatBlockEntity fermentation -> fermentation.storageBehaviour.inputInventory;
            case IncubatorMercuryVesselBlockEntity vessel -> vessel.inputInventory;
            case IncubatorSaltVesselBlockEntity vessel -> vessel.inputInventory;
            case IncubatorSulfurVesselBlockEntity vessel -> vessel.inputInventory;
            case SalAmmoniacAccumulatorBlockEntity accumulator -> accumulator.inventory;
            case ReformationSourcePedestalBlockEntity pedestal -> pedestal.inputInventory;
            case ReformationTargetPedestalBlockEntity pedestal -> pedestal.inputInventory;
            default -> null;
        };
    }

    static IItemHandlerModifiable productItems(BlockEntity entity) {
        return switch (entity) {
            case CalcinationOvenBlockEntity oven -> oven.storageBehaviour.outputInventory;
            case DistillerBlockEntity distiller -> distiller.storageBehaviour.outputInventory;
            case LiquefactionCauldronBlockEntity cauldron -> cauldron.storageBehaviour.outputInventory;
            case DigestionVatBlockEntity digestion -> digestion.storageBehaviour.outputInventory;
            case FermentationVatBlockEntity fermentation -> fermentation.storageBehaviour.outputInventory;
            case IncubatorBlockEntity incubator -> incubator.outputInventory;
            case ReformationResultPedestalBlockEntity pedestal -> pedestal.outputInventory;
            default -> throw new IllegalArgumentException("Unknown Theurgy item output " + entity.getType());
        };
    }

    static @Nullable FluidTank reagent(BlockEntity entity) {
        return switch (entity) {
            case DigestionVatBlockEntity digestion -> digestion.storageBehaviour.fluidTank;
            case FermentationVatBlockEntity fermentation -> fermentation.storageBehaviour.fluidTank;
            case LiquefactionCauldronBlockEntity cauldron -> cauldron.storageBehaviour.solventTank;
            case SalAmmoniacAccumulatorBlockEntity accumulator -> accumulator.waterTank;
            default -> null;
        };
    }

    record InputSlot(BlockEntity owner, IItemHandlerModifiable inventory, int slot) {

        ItemStack stack() {
            return this.inventory.getStackInSlot(this.slot);
        }

        void place(ItemStack stack) {
            this.inventory.setStackInSlot(this.slot, stack);
        }
    }
}
