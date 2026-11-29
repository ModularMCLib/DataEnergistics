package com.fish_dan_.data_energistics.common.crafting.packaged.recipe;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorLink;
import com.fish_dan_.data_energistics.api.registry.provider.runtime.PatternProviderMatchingMetadata;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

/** Resolves the upload declarations exposed by the local and remote targets of one live provider. */
public final class PackagedProviderMatchingMetadataResolver {

    private PackagedProviderMatchingMetadataResolver() {}

    /**
     * Inspects only loaded target positions and returns declarations from adapters that recognize those positions.
     *
     * @param level            provider level
     * @param catalog          frozen integration declarations
     * @param providerPosition provider position
     * @param targetSides      adjacent sides currently reachable by the provider
     * @param recipeCategoryId current viewer category, or {@code null} when no category is selected
     * @return immutable declarations for the recognized adjacent machines
     */
    public static PatternProviderMatchingMetadata resolve(ServerLevel level,
                                                          PackagedRecipeCatalog catalog,
                                                          BlockPos providerPosition,
                                                          ObjectList<Direction> targetSides,
                                                          @Nullable ResourceLocation recipeCategoryId) {
        return resolve(level, catalog, providerPosition, targetSides, ObjectList.of(), recipeCategoryId);
    }

    /** Resolves declarations from loaded remote input bindings and adjacent targets in dispatch order. */
    public static PatternProviderMatchingMetadata resolve(ServerLevel level,
                                                          PackagedRecipeCatalog catalog,
                                                          BlockPos providerPosition,
                                                          ObjectList<Direction> targetSides,
                                                          ObjectList<ConnectorLink> remoteTargets,
                                                          @Nullable ResourceLocation recipeCategoryId) {
        var visited = new LongOpenHashSet();
        ObjectSet<ResourceLocation> recipeCategoryIds = new ObjectLinkedOpenHashSet<>();
        ObjectSet<ResourceLocation> workstationItemIds = new ObjectLinkedOpenHashSet<>();
        for (var link : remoteTargets) {
            if (link.mode().supportsInput() && visited.add(link.position().asLong())) {
                addMatches(level, catalog, link.position(), recipeCategoryId, recipeCategoryIds, workstationItemIds);
            }
        }
        for (Direction side : targetSides) {
            BlockPos machinePosition = providerPosition.relative(side);
            if (visited.add(machinePosition.asLong())) {
                addMatches(level, catalog, machinePosition, recipeCategoryId, recipeCategoryIds, workstationItemIds);
            }
        }
        return new PatternProviderMatchingMetadata(
                new ObjectArrayList<>(recipeCategoryIds),
                new ObjectArrayList<>(workstationItemIds));
    }

    private static void addMatches(ServerLevel level, PackagedRecipeCatalog catalog, BlockPos position,
                                   @Nullable ResourceLocation category, ObjectSet<ResourceLocation> categories,
                                   ObjectSet<ResourceLocation> workstations) {
        if (!level.isLoaded(position)) return;
        var adapters = category == null ? catalog.adapters() : catalog.forType(category);
        for (PackagedMachineAdapter adapter : adapters) {
            if (!adapter.recognizes(level, position)) continue;
            categories.addAll(adapter.recipeTypes());
            workstations.addAll(adapter.workstationItemIds());
        }
    }
}
