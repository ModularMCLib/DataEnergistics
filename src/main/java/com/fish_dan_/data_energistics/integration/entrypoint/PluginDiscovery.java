package com.fish_dan_.data_energistics.integration.entrypoint;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.util.Comparator;
import java.util.function.Consumer;

/** Uses NeoForge's discovered annotations for one registration pass. */
public final class PluginDiscovery {

    private PluginDiscovery() {}

    public static <P> void register(boolean clientOnly, Class<P> contract, Consumer<P> register) {
        register(DataEnergisticsEntrypoint.class, clientOnly, contract, register);
    }

    public static <P> void register(Class<? extends Annotation> annotation, Class<P> contract, Consumer<P> register) {
        register(annotation, false, contract, register);
    }

    private static <P> void register(Class<? extends Annotation> annotation, boolean clientOnly, Class<P> contract, Consumer<P> register) {
        var candidates = new ObjectArrayList<Candidate>();
        var mods = ModList.get();
        for (var scanData : mods.getAllScanData()) {
            var entries = scanData.getAnnotatedBy(annotation, ElementType.TYPE).iterator();
            if (!entries.hasNext()) continue;
            try {
                String owner = owningMod(scanData);
                while (entries.hasNext()) {
                    var entry = entries.next();
                    String type = entry.clazz().getClassName();
                    try {
                        boolean client = Boolean.TRUE.equals(entry.annotationData().get("clientOnly"));
                        if (client == clientOnly && hasRequiredMods(mods, entry.annotationData().get("requiredMods")))
                            candidates.add(new Candidate(owner, type));
                    } catch (IllegalArgumentException exception) {
                        Data_Energistics.LOGGER.error("Invalid Data Energistics plugin metadata for {} from {}", type, owner, exception);
                    }
                }
            } catch (IllegalArgumentException exception) {
                Data_Energistics.LOGGER.error("Could not resolve the owning mod for a Data Energistics plugin", exception);
            }
        }
        candidates.sort(Comparator.comparing(Candidate::owningModId).thenComparing(Candidate::className));
        for (var candidate : candidates) {
            try {
                var plugin = Class.forName(candidate.className(), false, PluginDiscovery.class.getClassLoader())
                        .asSubclass(contract).getConstructor().newInstance();
                register.accept(plugin);
            } catch (Exception | LinkageError exception) {
                throw new IllegalStateException("Could not register " + annotation.getSimpleName() + " " + candidate.className() +
                        " from " + candidate.owningModId(), exception);
            }
        }
    }

    private static String owningMod(ModFileScanData scanData) {
        var owners = new ObjectLinkedOpenHashSet<String>();
        for (var file : scanData.getIModInfoData()) {
            for (IModInfo mod : file.getMods()) owners.add(mod.getModId());
        }
        if (owners.size() != 1) throw new IllegalArgumentException("Expected one mod owner, found " + owners);
        return owners.getFirst();
    }

    private static boolean hasRequiredMods(ModList modList, Object encoded) {
        if (encoded == null) return true;
        if (!(encoded instanceof Iterable<?> mods)) throw new IllegalArgumentException("requiredMods must be a mod ID array");
        for (Object mod : mods) {
            if (!(mod instanceof String id) || id.isBlank()) throw new IllegalArgumentException("Invalid required mod ID: " + mod);
            if (!modList.isLoaded(id)) return false;
        }
        return true;
    }

    private record Candidate(String owningModId, String className) {}
}
