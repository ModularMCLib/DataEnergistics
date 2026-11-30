package com.fish_dan_.data_energistics.common.capability.registration;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.common.block.sanctum.DataSanctumBlock;
import com.fish_dan_.data_energistics.common.block.tower.DataDistributionTowerBlock;
import com.fish_dan_.data_energistics.common.blockentity.ioport.DataIoPortBlockEntity;
import com.fish_dan_.data_energistics.common.blockentity.patternprovider.AdaptivePatternProviderBlockEntity;
import com.fish_dan_.data_energistics.common.blockentity.sanctum.DataSanctumBlockEntity;
import com.fish_dan_.data_energistics.common.blockentity.tower.DataDistributionTowerBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotBlockItem;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotFluidHandlerItem;
import com.fish_dan_.data_energistics.common.item.powered.PoweredItemEnergyStorage;
import com.fish_dan_.data_energistics.common.part.patternprovider.AdaptivePatternProviderPart;
import com.fish_dan_.data_energistics.common.part.sanctum.DataSanctumInterfacePart;
import com.fish_dan_.data_energistics.integration.magic.astral.AstralSorceryRegistration;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply.ThaumaturgeSupplyCapabilities;

import appeng.api.AECapabilities;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.parts.RegisterPartCapabilitiesEvent;
import appeng.blockentity.grid.AENetworkedPoweredBlockEntity;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.blockentity.powersink.AEBasePoweredBlockEntity;
import appeng.core.definitions.AEBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class CommonCapabilityRegistrar {

    private CommonCapabilityRegistrar() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.AREA_PLANE.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.ME_DIGITAL_ANVIL.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.RESEARCH_STATION.get(),
                (blockEntity, side) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.RESEARCH_STATION_PART.get(),
                (blockEntity, side) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_SOLAR_PANEL_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.ME_BEAM_FORMER.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.ME_OMNI_BEAM_FORMER.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.TUNING_FORK_BASE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_CHARGER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_CHARGER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalItemHandler());
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                DEBlockEntities.DATA_CHARGER_BLOCK_ENTITY.get(),
                AEBasePoweredBlockEntity::getEnergyStorage);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_INTEGRATED_CHARGER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, DEBlockEntities.DATA_IO_PORT.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DEBlockEntities.DATA_IO_PORT.get(),
                DataIoPortBlockEntity::getExposedItemHandler);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_ENERGY_CELL_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DIGITAL_SUPPLY_INTERFACE.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DIGITAL_SUPPLY_INTERFACE.get(),
                (blockEntity, context) -> blockEntity.getExternalItemHandler());
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.DIGITAL_SUPPLY_INTERFACE.get(),
                (blockEntity, context) -> blockEntity.getExternalFluidHandler());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_INTEGRATED_CHARGER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalInventory().toItemHandler());
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.DATA_INTEGRATED_CHARGER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalFluidHandler());
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                AEBasePoweredBlockEntity::getEnergyStorage);
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                AEBasePoweredBlockEntity::getEnergyStorage);
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                DEBlockEntities.DATA_MIMETIC_FIELD_BLOCK_ENTITY.get(),
                AEBasePoweredBlockEntity::getEnergyStorage);
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                DEBlockEntities.DATA_SANCTUM_BLOCK_ENTITY.get(),
                AEBasePoweredBlockEntity::getEnergyStorage);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DIGITAL_STORAGE_DEPOT_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DIGITAL_STORAGE_DEPOT_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalKeyInventory());
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_EXTRACTOR_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.ME_STORAGE,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalPatternInputStorage());
        event.registerBlockEntity(
                AECapabilities.ME_STORAGE,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalPatternInputStorage());
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalKeyInventory());
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalKeyInventory());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DIGITAL_STORAGE_DEPOT_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalItemHandler());
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.DIGITAL_STORAGE_DEPOT_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalFluidHandler());
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, context) -> DigitalStorageDepotBlockItem.isBucketMode(stack) && !DigitalStorageDepotBlockItem.isKeySlotMarked(stack) ? new DigitalStorageDepotFluidHandlerItem(stack) : null,
                DEItems.DIGITAL_STORAGE_DEPOT.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_SWORD.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_AXE.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_PICKAXE.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_HOE.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_SHOVEL.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_CRYSTAL_CUTTING_KNIFE.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_LIGHT_SABER.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_SANCTIFIER.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_TRIDENT.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_1K.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_4K.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_16K.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_64K.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_256K.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_1M.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_4M.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_16M.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_64M.get());
        registerPoweredItemEnergyStorage(event, DEItems.PORTABLE_DIGITAL_STORAGE_CELL_256M.get());
        registerPoweredItemEnergyStorage(event, DEItems.DATA_ENERGY_CELL.get());
        registerPoweredItemEnergyStorage(event, DEItems.ME_VACUUM.get());
        registerPoweredItemEnergyStorage(event, DEItems.RADIX_CONTAINMENT_SPHERE.get());
        registerPoweredItemEnergyStorage(event, DEItems.MATTER_CONVERGING_CROSSBOW.get());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_EXTRACTOR_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalItemHandler());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalInventory().toItemHandler());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalInventory().toItemHandler());
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.DATA_RIPPER_REASSEMBLER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalFluidHandler());
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.DATA_ASYNCHRONOUS_PROCESSING_FACTORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalFluidHandler());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.DATA_MIMETIC_FIELD_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getInternalInventory().toItemHandler());
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DATA_MIMETIC_FIELD_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalKeyInventory());
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_MIMETIC_FIELD_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_DISTRIBUTION_TOWER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_TELEPORT_ANCHOR_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ORBITAL_CONTROL_CONSOLE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ORBITAL_UPLINK_BEACON_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ASTRONOMICAL_OBSERVATORY_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.INTERFERENCE_ARRAY_CORE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlock(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                (level, pos, state, blockEntity, context) -> {
                    if (!(state.getBlock() instanceof DataSanctumBlock)) {
                        return null;
                    }

                    if (!DataSanctumBlockEntity.isNetworkPortPart(state)) {
                        return null;
                    }

                    DataSanctumBlockEntity sanctum = DataSanctumBlock.getMainBlockEntity(level, pos, state);
                    return sanctum != null ? sanctum.createNetworkPortHost() : null;
                },
                DEBlocks.DATA_SANCTUM.get());
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DATA_SANCTUM_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getReturnInventory());
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DATA_SANCTUM_INTERFACE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DATA_SANCTUM_INTERFACE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.getExternalInventory());
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.ADAPTIVE_PATTERN_PROVIDER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> {
                    if (context != null && !blockEntity.getTargets().contains(context)) {
                        return null;
                    }
                    return blockEntity.getLogic().getReturnInv();
                });
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ADAPTIVE_PATTERN_PROVIDER_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.DIGITAL_PACKAGED_PATTERN_PROVIDER.get(), (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(AECapabilities.GENERIC_INTERNAL_INV,
                DEBlockEntities.DIGITAL_PACKAGED_PATTERN_PROVIDER.get(), (blockEntity, context) -> {
                    if (context != null && !blockEntity.getTargets().contains(context)) {
                        return null;
                    }
                    return blockEntity.getLogic().getReturnInv();
                });
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ME_COMPOSITE_INPUT_WAREHOUSE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.ME_COMPOSITE_OUTPUT_WAREHOUSE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                DEBlockEntities.TRINITY_INFORMATION_EXCHANGE_DEPOT_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.ME_STORAGE,
                DEBlockEntities.ME_COMPOSITE_OUTPUT_WAREHOUSE_BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity.outputStorage());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                DEBlockEntities.ADAPTIVE_PATTERN_PROVIDER_BLOCK_ENTITY.get(),
                AdaptivePatternProviderBlockEntity::getExternalReturnItemHandler);
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                DEBlockEntities.ADAPTIVE_PATTERN_PROVIDER_BLOCK_ENTITY.get(),
                AdaptivePatternProviderBlockEntity::getExternalReturnFluidHandler);
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                AEBlockEntities.CABLE_BUS.get(),
                (CableBusBlockEntity blockEntity, Direction context) -> {

                    var part = blockEntity.getPart(context);
                    if (part instanceof AdaptivePatternProviderPart adaptivePart) {
                        return adaptivePart.getExternalReturnItemHandler();
                    }

                    return null;
                });
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                AEBlockEntities.CABLE_BUS.get(),
                (CableBusBlockEntity blockEntity, Direction context) -> {

                    var part = blockEntity.getPart(context);
                    if (part instanceof AdaptivePatternProviderPart adaptivePart) {
                        return adaptivePart.getExternalReturnFluidHandler();
                    }

                    return null;
                });
        event.registerBlockEntity(
                AECapabilities.CRANKABLE,
                AEBlockEntities.CONTROLLER.get(),
                (ControllerBlockEntity blockEntity, Direction context) -> ((AENetworkedPoweredBlockEntity) blockEntity).new Crankable());
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, context) -> {
                    if (!(state.getBlock() instanceof DataDistributionTowerBlock)) {
                        return null;
                    }

                    BlockPos basePos = DataDistributionTowerBlock.getBasePos(pos, state);
                    BlockState baseState = level.getBlockState(basePos);
                    if (!(baseState.getBlock() instanceof DataDistributionTowerBlock) || !(level.getBlockEntity(basePos) instanceof DataDistributionTowerBlockEntity tower)) {
                        return null;
                    }

                    return tower.getEnergyStorageForQuery(pos, context);
                },
                DEBlocks.DATA_DISTRIBUTION_TOWER.get());
        if (MOD.ASTRAL_SORCERY.isLoaded()) {
            AstralSorceryRegistration.registerCapabilities(event);
        }
        if (MOD.THAUMATURGE.isLoaded()) {
            ThaumaturgeSupplyCapabilities.register(event);
        }
    }

    @SubscribeEvent
    public static void registerPartCapabilities(RegisterPartCapabilitiesEvent event) {
        event.register(
                AECapabilities.GENERIC_INTERNAL_INV,
                (part, context) -> part.getExternalInventory(),
                DataSanctumInterfacePart.class);
        event.register(
                AECapabilities.GENERIC_INTERNAL_INV,
                (part, context) -> part.getLogic().getReturnInv(),
                AdaptivePatternProviderPart.class);
    }

    private static void registerPoweredItemEnergyStorage(RegisterCapabilitiesEvent event, Item item) {
        event.registerItem(
                Capabilities.EnergyStorage.ITEM,
                (stack, context) -> item instanceof IAEItemPowerStorage powerStorage ? new PoweredItemEnergyStorage(stack, powerStorage) : null,
                item);
    }
}
