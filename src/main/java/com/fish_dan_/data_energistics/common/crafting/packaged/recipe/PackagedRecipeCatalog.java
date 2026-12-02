package com.fish_dan_.data_energistics.common.crafting.packaged.recipe;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectCollections;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/** Machine adapter declarations indexed by adapter ID and viewer category. */
public final class PackagedRecipeCatalog {

    private static final PackagedRecipeCatalog REGISTERED = new PackagedRecipeCatalog(ObjectList.of());
    private final Object2ObjectMap<ResourceLocation, PackagedMachineAdapter> adapters = new Object2ObjectLinkedOpenHashMap<>();
    private final ObjectCollection<PackagedMachineAdapter> adapterView = ObjectCollections.unmodifiable(adapters.values());
    private final Object2ObjectMap<ResourceLocation, ObjectList<PackagedMachineAdapter>> byType = new Object2ObjectLinkedOpenHashMap<>();

    public PackagedRecipeCatalog(ObjectList<PackagedMachineAdapter> declarations) {
        declarations.forEach(this::add);
    }

    private void add(PackagedMachineAdapter adapter) {
        var types = adapter.recipeTypes();
        if (types.isEmpty()) throw new IllegalArgumentException("Packaged adapter must declare recipe categories: " + adapter.id());
        if (adapters.putIfAbsent(adapter.id(), adapter) != null)
            throw new IllegalArgumentException("Duplicate packaged machine adapter " + adapter.id());
        for (var type : types) {
            byType.computeIfAbsent(type, ignored -> new ObjectArrayList<>()).add(adapter);
        }
    }

    /** Whether the registered adapters require exact metadata for this viewer category. */
    public static boolean supportsType(ResourceLocation type) {
        return REGISTERED.byType.containsKey(type);
    }

    public static void register(PackagedMachineAdapter adapter) {
        REGISTERED.add(adapter);
    }

    public static PackagedRecipeCatalog registered() {
        return REGISTERED;
    }

    /** Returns the registered adapters for read-only access in registration order. */
    public ObjectList<PackagedMachineAdapter> forType(ResourceLocation type) {
        return this.byType.getOrDefault(type, ObjectList.of());
    }

    public @Nullable PackagedMachineAdapter adapter(ResourceLocation id) {
        return this.adapters.get(id);
    }

    public ObjectCollection<PackagedMachineAdapter> adapters() {
        return this.adapterView;
    }

    /** Returns all recipe categories declared by the registered machine adapters. */
    public ObjectList<ResourceLocation> recipeCategoryIds() {
        return canonicalIds(byType.keySet());
    }

    /** Returns all workstation item IDs declared by the registered machine adapters. */
    public ObjectList<ResourceLocation> workstationItemIds() {
        var ids = new ObjectLinkedOpenHashSet<ResourceLocation>();
        for (var adapter : adapters.values()) ids.addAll(adapter.workstationItemIds());
        return canonicalIds(ids);
    }

    private static ObjectList<ResourceLocation> canonicalIds(ObjectSet<ResourceLocation> ids) {
        var canonical = new ObjectArrayList<>(ids);
        canonical.sort(Comparator.comparing(ResourceLocation::toString));
        return FastUtilCollections.immutableList(canonical);
    }
}
